package mx.mokai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.UUID

data class Removed(val data: Account, val whole: Boolean, val removed: LocalDate = LocalDate.now(), val key: String = UUID.randomUUID().toString())

fun Book.purge(today: LocalDate = LocalDate.now()) = copy(trash = trash.filter { it.removed > today.minusDays(30) })

fun Book.removeAccount(account: Account): Book {
    val current = accounts.firstOrNull { it.id == account.id } ?: return this
    return copy(accounts = accounts.filterNot { it.id == current.id }, trash = listOf(Removed(current, true)) + trash)
}

fun Book.withAccount(a: Account): Book {
    val old = accounts.find { it.id == a.id }
    val updated = copy(accounts = listOf(a) + accounts.filterNot { it.id == a.id })
    if (old == null) return updated
    val sections = if (old.sections.size > a.sections.size) old.sections - a.sections.toSet() else emptyList()
    val entries = if (old.entries.size > a.entries.size) {
        val keep = a.entries.map { it.id }.toSet()
        old.entries.filterNot { it.id in keep }
    } else emptyList()
    if (entries.isEmpty() && sections.isEmpty()) return updated
    val delta = old.copy(entries = entries, sections = sections, photo = "", note = "")
    return updated.copy(trash = listOf(Removed(delta, false)) + trash)
}

fun Book.restore(item: Removed): Book? {
    if (item !in trash || item.removed <= LocalDate.now().minusDays(30)) return null
    val a = item.data
    val current = accounts.find { it.id == a.id }
    val restored = if (item.whole) {
        if (current != null) return null
        a
    } else {
        if (current == null || a.currency != current.currency || current.kind != a.kind) return null
        val existing = current.entries.map { it.id }.toSet()
        if (a.entries.any { it.id in existing }) return null
        val names = current.sections + a.sections + a.entries.map { it.section }.filter { it.isNotBlank() }
        current.copy(entries = current.entries + a.entries, sections = names.distinct())
    }
    if (restored.balance < 0) return null
    return copy(accounts = listOf(restored) + accounts.filterNot { it.id == restored.id }, trash = trash - item)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashSettings(book: Book, change: (Book) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf(false) }
    val items = book.purge().trash
    ListItem(headlineContent = { Text(t("Papelera", "Trash")) }, trailingContent = { Text("${items.size}  ›") },
        modifier = Modifier.clickable { open = true })
    if (!open) return
    ModalBottomSheet(onDismissRequest = { open = false }) {
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                Text(t("Papelera", "Trash"), style = MaterialTheme.typography.headlineSmall)
                Text(t("Se conservan 30 días. Restaura primero la cuenta si también la eliminaste.", "Kept for 30 days. Restore the account first if it was also deleted."))
                if (items.isEmpty()) Text(t("Papelera vacía", "Trash is empty"), Modifier.padding(vertical = 20.dp))
                else TextButton({ delete = "" }) { Text(t("Vaciar papelera", "Empty trash")) }
            }
            items(items, key = { it.key }) { item ->
                val a = item.data
                val title = when {
                    item.whole -> a.name
                    a.sections.isNotEmpty() -> "${a.name} · ${a.sections.first()}"
                    else -> "${a.name} · ${a.entries.firstOrNull()?.title.orEmpty()}"
                }
                HorizontalDivider()
                Text(title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                Text("${item.removed.display()} · ${money(a.balance, book.hidden, a.currency)}")
                Row {
                    TextButton({ book.restore(item)?.let(change) ?: run { error = true } }) { Text(t("Restaurar", "Restore")) }
                    TextButton({ delete = item.key }) { Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    if (error) AlertDialog(onDismissRequest = { error = false }, text = { Text(t("Verifica que la cuenta exista y tenga saldo suficiente.", "Check that the account exists and has sufficient funds.")) }, confirmButton = { TextButton({ error = false }) { Text("OK") } })
    delete?.let { key ->
        AlertDialog(onDismissRequest = { delete = null }, title = { Text(t("¿Eliminar definitivamente?", "Delete permanently?")) },
            text = { Text(t("No se puede deshacer.", "This cannot be undone.")) },
            dismissButton = { TextButton({ delete = null }) { Text(t("Cancelar", "Cancel")) } },
            confirmButton = { TextButton({
                change(book.copy(trash = items.filterNot { key.isEmpty() || it.key == key }))
                delete = null
            }) { Text(t("Eliminar", "Delete")) } })
    }
}
