package mx.mokai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun CurrencyPicker(code: String, change: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ show = true }) { Text(t("Moneda: ", "Currency: ") + code + " ▾") }
        DropdownMenu(expanded = show, onDismissRequest = { show = false }, modifier = Modifier.heightIn(max = 340.dp)) {
            currencies.forEach { c ->
                val locale = if (english.value) Locale.US else Locale("es", "MX")
                val label = runCatching { java.util.Currency.getInstance(c).getDisplayName(locale) }.getOrDefault(c)
                DropdownMenuItem(text = { Text("$c · $label") }, onClick = { show = false; change(c) })
            }
        }
    }
}

@Composable
fun LanguageSettings(book: Book, change: (Book) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val choices = mapOf("auto" to t("Sistema", "System"), "es" to "Español", "en" to "English")
    Box {
        ListItem(headlineContent = { Text(t("Idioma", "Language")) }, trailingContent = { Text(choices.getValue(book.language) + " ▾") },
            modifier = Modifier.clickable { show = true })
        DropdownMenu(show, { show = false }) {
            choices.forEach { (key,label) -> DropdownMenuItem(text = { Text(label) }, onClick = {
                show = false; change(book.copy(language = key))
            }) }
        }
    }
    Column(Modifier.padding(16.dp)) {
        CurrencyPicker(book.defaultCurrency) { change(book.copy(defaultCurrency = it)) }
        Text(t("Solo para cuentas nuevas. Los totales se muestran por moneda.", "New accounts only. Totals are shown by currency."), style = MaterialTheme.typography.bodySmall)
    }
}
