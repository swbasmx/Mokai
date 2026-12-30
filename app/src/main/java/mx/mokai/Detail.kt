@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package mx.mokai

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private val MONTHS_ES = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)
private val MONTHS_EN = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> t("Hoy", "Today")
        today.minusDays(1) -> t("Ayer", "Yesterday")
        else -> date.display()
    }
}

@Composable
fun Detail(
    account: Account,
    hidden: Boolean,
    save: (Account) -> Unit,
    back: () -> Unit,
    edit: () -> Unit,
    delete: () -> Unit,
    movement: (Entry?, Boolean, String) -> Unit
) {
    val listState = rememberLazyListState()
    val repeat = LocalRepeat.current

    val collapse by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val cover = info.visibleItemsInfo.firstOrNull { it.index == 0 }
            when {
                cover != null -> {
                    val span = (cover.size * 0.72f).coerceAtLeast(1f)
                    ((-cover.offset).toFloat() / span).coerceIn(0f, 1f)
                }
                info.visibleItemsInfo.isEmpty() -> 0f
                else -> 1f
            }
        }
    }

    var section by rememberSaveable(account.id) { mutableStateOf("") }
    var query by rememberSaveable(account.id) { mutableStateOf("") }

    val activeSection = if (account.kind == Kind.PROJECT && section in account.sections) section else ""
    val moveSection = if (account.kind == Kind.PROJECT) activeSection else ""
    val q = query.trim()

    val filtered = remember(account.entries, activeSection, q, hidden) {
        val bySection = if (activeSection.isEmpty()) {
            account.entries
        } else {
            account.entries.filter { it.section == activeSection }
        }
        val searched = if (q.isEmpty()) {
            bySection
        } else {
            bySection.filter { entry ->
                val unsigned = money(abs(entry.amount), false, account.currency)
                entry.title.contains(q, ignoreCase = true) ||
                    entry.section.contains(q, ignoreCase = true) ||
                    entry.date.display().contains(q, ignoreCase = true) ||
                    dayLabel(entry.date).contains(q, ignoreCase = true) ||
                    (!hidden && (unsigned.contains(q, ignoreCase = true) ||
                    money(entry.amount, false, account.currency).contains(q, ignoreCase = true)))
            }
        }
        searched.sortedWith(compareByDescending<Entry> { it.date })
    }
    val grouped = remember(filtered) { filtered.groupBy { it.date.withDayOfMonth(1) } }

    val subtotal = remember(account.entries, activeSection) {
        val scoped = if (activeSection.isEmpty()) {
            account.entries
        } else {
            account.entries.filter { it.section == activeSection }
        }
        scoped.sumOf { it.amount }
    }
    val sectionCount = remember(account.entries, activeSection) {
        if (activeSection.isEmpty()) account.entries.size else account.entries.count { it.section == activeSection }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        DetailTopBar(
            account = account,
            collapse = collapse,
            onBack = back,
            onEdit = edit,
            onSave = save,
            onDelete = delete
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item(key = "cover") {
                Box(Modifier.fillMaxWidth().padding(16.dp).graphicsLayer {
                    scaleX = 1f - collapse * .18f
                    scaleY = scaleX
                    alpha = 1f - collapse
                }, contentAlignment = Alignment.Center) { DetailCover(account) }
            }

            item(key = "info") {
                AccountHeader(account, hidden)
            }

            when (account.kind) {
                Kind.DEBT -> item(key = "progress") {
                    DebtProgress(account, hidden, onSettle = save)
                }
                Kind.SAVING -> item(key = "progress") {
                    SavingProgress(account, hidden)
                }
                Kind.PROJECT -> Unit
            }

            item(key = "actions") {
                AccountActions(account, moveSection, movement)
            }

            if (account.kind == Kind.PROJECT) {
                stickyHeader(key = "sections") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        ProjectChips(
                            account = account,
                            selected = activeSection,
                            select = { section = it },
                            save = save
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (activeSection.isEmpty()) t("Todas", "All") else activeSection} · $sectionCount ${if (sectionCount == 1) t("movimiento", "movement") else t("movimientos", "movements")}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = money(subtotal, hidden, account.currency),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item(key = "historyHeader") {
                HistoryHeader(
                    query = query,
                    onQuery = { query = it },
                    showSearch = account.entries.isNotEmpty(),
                    count = if (account.entries.isEmpty()) null else filtered.size
                )
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    HistoryEmpty(
                        noEntries = account.entries.isEmpty(),
                        section = activeSection,
                        query = q,
                        onClearSection = { section = "" },
                        onClearSearch = { query = "" }
                    )
                }
            } else {
                grouped.forEach { (month, entries) ->
                    item(key = "month-${month.year}-${month.monthValue}") {
                        MonthHeader(month.year, month.monthValue)
                    }
                    items(items = entries, key = { it.id }) { entry ->
                        EntryCard(
                            entry = entry,
                            hidden = hidden,
                            account = account,
                            save = save,
                            onClick = { movement(entry, entry.amount < 0, entry.section) },
                            onRepeat = { repeat(entry) }
                        )
                    }
                }
            }
        }
    }

}

@Composable
private fun DetailTopBar(
    account: Account,
    collapse: Float,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onSave: (Account) -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = t("Volver", "Back")
            )
        }
        Text(
            text = account.name,
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    alpha = collapse
                    translationY = (1f - collapse) * 10.dp.toPx()
                },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = t("Más opciones", "More options")
                )
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(t("Editar", "Edit")) },
                    onClick = {
                        menu = false
                        onEdit()
                    },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = { Text(if (account.pinned) t("Desfijar", "Unpin") else t("Fijar", "Pin")) },
                    onClick = {
                        menu = false
                        onSave(account.copy(pinned = !account.pinned))
                    },
                    leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = { Text(if (account.archived) t("Reactivar", "Restore") else t("Archivar", "Archive")) },
                    onClick = {
                        menu = false
                        onSave(account.copy(archived = !account.archived))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (account.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                            contentDescription = null
                        )
                    }
                )
                ExtraActions(account = account, close = { menu = false })
                DropdownMenuItem(
                    text = { Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menu = false
                        confirmDelete = true
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("¿Eliminar cuenta?", "Delete account?")) },
            text = {
                Text(
                    t(
                        "«${account.name}» y sus ${account.entries.size} movimientos se conservarán 30 días en la papelera.",
                        "“${account.name}” and its ${account.entries.size} transactions will stay in Trash for 30 days."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    }
                ) {
                    Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(t("Cancelar", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun AccountHeader(account: Account, hidden: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = account.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (account.note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = account.note,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = account.label,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = t("Creada el ${account.date.display()}", "Created on ${account.date.display()}"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (account.archived) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = t("Archivada", "Archived"),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = t("Saldo", "Balance"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = money(account.balance, hidden, account.currency),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DebtProgress(account: Account, hidden: Boolean, onSettle: (Account) -> Unit) {
    val total = account.total
    val paid = account.entries.filter { it.amount < 0 }.sumOf { -it.amount }
    val pending = (total - paid).coerceAtLeast(0L)
    val ratio = if (total > 0L) (paid.toDouble() / total).coerceIn(0.0, 1.0).toFloat() else 0f
    val settled = total > 0L && pending == 0L
    val status = when {
        total == 0L -> t("Sin movimientos", "No movements")
        settled -> t("Liquidada", "Settled")
        else -> t("${(ratio * 100).roundToInt()}% abonado", "${(ratio * 100).roundToInt()}% paid")
    }
    var confirmSettle by remember { mutableStateOf(false) }
    val lastPayment = remember(account.entries) {
        account.entries.filter { it.amount < 0 }.maxByOrNull { it.date }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = account.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = if (settled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (settled) FontWeight.SemiBold else FontWeight.Normal
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                ProgressStat(t("Total", "Total"), money(total, hidden, account.currency), Modifier.weight(1f))
                ProgressStat(t("Abonado", "Paid"), money(paid, hidden, account.currency), Modifier.weight(1f))
                ProgressStat(t("Pendiente", "Pending"), money(pending, hidden, account.currency), Modifier.weight(1f), alignEnd = true)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = t("Último abono", "Last payment"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = lastPayment?.let { payment ->
                    t(
                        "${payment.title.ifBlank { "Abono" }} · ${money(abs(payment.amount), hidden, account.currency)} · ${dayLabel(payment.date)}",
                        "${payment.title.ifBlank { "Payment" }} · ${money(abs(payment.amount), hidden, account.currency)} · ${dayLabel(payment.date)}"
                    )
                } ?: t("Sin abonos registrados", "No payments recorded"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (account.balance > 0L) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { confirmSettle = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape
                ) {
                    Text(t("Liquidar", "Settle"))
                }
            }
        }
    }

    if (confirmSettle && account.balance > 0L) {
        val amount = account.balance
        AlertDialog(
            onDismissRequest = { confirmSettle = false },
            title = { Text(t("¿Liquidar cuenta?", "Settle account?")) },
            text = {
                Text(
                    t(
                        "Se registrará un movimiento de ${money(amount, hidden, account.currency)} para saldar «${account.name}».",
                        "A payment of ${money(amount, hidden, account.currency)} will settle “${account.name}”."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSettle = false
                        if (account.balance > 0L) {
                            val today = LocalDate.now()
                            val date = if (today.isBefore(account.date)) account.date else today
                            val entry = Entry(
                                amount = -account.balance,
                                title = t("Liquidación", "Settlement"),
                                date = date
                            )
                            onSettle(account.copy(entries = account.entries + entry))
                        }
                    }
                ) {
                    Text(t("Liquidar", "Settle"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSettle = false }) {
                    Text(t("Cancelar", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun SavingProgress(account: Account, hidden: Boolean) {
    SavingsPanel(account, hidden)
}

@Composable
private fun ProgressStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AccountActions(
    account: Account,
    section: String,
    movement: (Entry?, Boolean, String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (account.kind) {
            Kind.DEBT -> {
                ActionButton(
                    label = if (account.owedToMe) t("Cobro", "Collection") else t("Abono", "Payment"),
                    icon = Icons.Rounded.ArrowDownward,
                    primary = true,
                    modifier = Modifier.weight(1f),
                    onClick = { movement(null, true, section) }
                )
                ActionButton(
                    label = t("Cargo", "Charge"),
                    icon = Icons.Rounded.Add,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    onClick = { movement(null, false, section) }
                )
            }
            Kind.SAVING -> {
                ActionButton(
                    label = t("Depósito", "Deposit"),
                    icon = Icons.Rounded.Add,
                    primary = true,
                    modifier = Modifier.weight(1f),
                    onClick = { movement(null, false, section) }
                )
                ActionButton(
                    label = t("Retiro", "Withdrawal"),
                    icon = Icons.Rounded.ArrowUpward,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    onClick = { movement(null, true, section) }
                )
            }
            Kind.PROJECT -> {
                ActionButton(
                    label = t("Gasto", "Expense"),
                    icon = Icons.Rounded.ReceiptLong,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { movement(null, false, section) }
                )
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val content: @Composable RowScope.() -> Unit = {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            content = content
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            content = content
        )
    }
}

@Composable
private fun HistoryHeader(
    query: String,
    onQuery: (String) -> Unit,
    showSearch: Boolean,
    count: Int?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("Movimientos", "Movements"),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (count != null) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showSearch) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text(t("Buscar movimiento", "Search movements")) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = t("Limpiar búsqueda", "Clear search")
                            )
                        }
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun HistoryEmpty(
    noEntries: Boolean,
    section: String,
    query: String,
    onClearSection: () -> Unit,
    onClearSearch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (noEntries) Icons.Rounded.ReceiptLong else Icons.Rounded.SearchOff,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = when {
                noEntries -> t("Sin movimientos", "No movements")
                query.isNotBlank() && section.isNotEmpty() -> t("Sin resultados en «$section»", "No results in «$section»")
                query.isNotBlank() -> t("Sin resultados para «$query»", "No results for «$query»")
                section.isNotEmpty() -> t("Sin movimientos en «$section»", "No movements in «$section»")
                else -> t("Sin resultados", "No results")
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (noEntries) {
                t("Usa los botones de arriba para registrar tu primer movimiento.", "Use the buttons above to record your first movement.")
            } else {
                t("Prueba con otra búsqueda o cambia de sección.", "Try another search or switch sections.")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (section.isNotEmpty() || query.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (section.isNotEmpty()) {
                    TextButton(onClick = onClearSection) {
                        Text(t("Ver todas", "View all"))
                    }
                }
                if (query.isNotBlank()) {
                    TextButton(onClick = onClearSearch) {
                        Text(t("Limpiar búsqueda", "Clear search"))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthHeader(year: Int, month: Int) {
    val index = (month - 1).coerceIn(0, 11)
    Text(
        text = "${t(MONTHS_ES[index], MONTHS_EN[index])} $year",
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun EntryCard(
    entry: Entry,
    hidden: Boolean,
    account: Account,
    save: (Account) -> Unit,
    onClick: () -> Unit,
    onRepeat: () -> Unit
) {
    var menu by remember(entry.id) { mutableStateOf(false) }
    var confirmDelete by remember(entry.id) { mutableStateOf(false) }
    var moveSection by remember(entry.id) { mutableStateOf(false) }
    var deleteError by remember(entry.id) { mutableStateOf(false) }
    val negative = entry.amount < 0
    val title = entry.title.ifBlank { t("Sin título", "Untitled") }
    val section = entry.section.trim()
    val meta = buildList {
        add(dayLabel(entry.date))
        if (section.isNotEmpty() && !section.equals(title, ignoreCase = true)) add(section)
    }.joinToString(" · ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onRepeat
                )
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = if (negative) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (negative) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (negative) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${if (negative) "-" else "+"}${money(abs(entry.amount), hidden, account.currency)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (negative) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = t("Opciones del movimiento", "Movement options")
                    )
                }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(t("Editar", "Edit")) },
                        onClick = {
                            menu = false
                            onClick()
                        },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text(t("Repetir", "Repeat")) },
                        onClick = {
                            menu = false
                            onRepeat()
                        }
                    )
                    if (account.kind == Kind.PROJECT) {
                        DropdownMenuItem(
                            text = { Text(t("Mover de sección", "Move to section")) },
                            onClick = {
                                menu = false
                                moveSection = true
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menu = false
                            confirmDelete = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("¿Eliminar movimiento?", "Delete movement?")) },
            text = {
                Text(
                    t(
                        "Podrás recuperar «$title» desde la papelera durante 30 días.",
                        "You can restore “$title” from Trash for 30 days."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        val remaining = account.entries.filterNot { it.id == entry.id }
                        if (remaining.sumOf { it.amount } < 0L) {
                            deleteError = true
                        } else {
                            save(account.copy(entries = remaining))
                        }
                    }
                ) {
                    Text(t("Eliminar", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(t("Cancelar", "Cancel"))
                }
            }
        )
    }

    if (deleteError) {
        AlertDialog(
            onDismissRequest = { deleteError = false },
            title = { Text(t("No se puede eliminar", "Cannot delete")) },
            text = {
                Text(t("El saldo de la cuenta quedaría negativo.", "The account balance would become negative."))
            },
            confirmButton = {
                TextButton(onClick = { deleteError = false }) {
                    Text(t("Entendido", "OK"))
                }
            }
        )
    }

    if (moveSection) {
        val targets = (listOf("") + account.sections).distinct()
        AlertDialog(
            onDismissRequest = { moveSection = false },
            title = { Text(t("Mover de sección", "Move to section")) },
            text = {
                Column {
                    Text(
                        text = t("Elige la sección de destino:", "Choose the destination section:"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    targets.forEach { target ->
                        TextButton(
                            onClick = {
                                moveSection = false
                                if (target != entry.section) {
                                    save(
                                        account.copy(
                                            entries = account.entries.map {
                                                if (it.id == entry.id) it.copy(section = target) else it
                                            }
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (target.isEmpty()) t("Sin sección", "No section") else target,
                                color = if (target == entry.section) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveSection = false }) {
                    Text(t("Cancelar", "Cancel"))
                }
            }
        )
    }
}
