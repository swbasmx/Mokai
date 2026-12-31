@file:OptIn(ExperimentalMaterial3Api::class)

package mx.mokai

import android.app.DatePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs
import org.json.JSONObject

@Composable
fun Quick(
    account: Account,
    negative: Boolean,
    section: String,
    repeatEntry: Entry?,
    save: (Account) -> Unit,
    more: (Entry) -> Unit,
    cancel: () -> Unit
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val amountFocus = remember { FocusRequester() }
    val heading = remember(account.kind, account.owedToMe, negative, section) {
        movementTitle(account, negative, section)
    }
    val today = currentDay()
    val yesterday = today.minusDays(1)
    val askSection = account.kind == Kind.PROJECT && section.isBlank()
    val digits = currencyDigits(account.currency)
    val hidden = LocalBook.current.hidden

    var amountText by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf(
            repeatEntry?.takeIf { abs(it.amount) > 0L }
                ?.let { plainMoney(abs(it.amount), account.currency) }
                ?: ""
        )
    }
    var date by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf(today.coerceAtLeast(account.date))
    }
    var datePicked by remember(account.id, negative, section, repeatEntry?.id) { mutableStateOf(false) }
    LaunchedEffect(today) {
        if (!datePicked) date = today.coerceAtLeast(account.date)
    }
    var sectionText by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf(if (section.isNotBlank()) section else (repeatEntry?.section ?: "").trim())
    }
    val selectedSection = account.sections.firstOrNull { it.equals(sectionText.trim(), true) } ?: sectionText.trim()
    val titleText = repeatEntry?.title?.takeIf { it.isNotBlank() } ?: movementTitle(account, negative, selectedSection)
    var error by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf<String?>(null)
    }
    var sent by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf(false)
    }

    val slot = remember(account.id, account.currency, negative, section, repeatEntry?.id) {
        movementKey(account, negative, section, null, repeatEntry)
    }
    fun fields() = JSONObject().put("amount", amountText).put("date", date.toString())
        .put("section", sectionText).put("title", titleText).put("edited", !repeatEntry?.title.isNullOrBlank())
    fun details(data: JSONObject) {
        sent = true
        val value = parseMoney(data.optString("amount").trim(), account.currency) ?: 0L
        more(Entry(
            amount = if (negative) -value else value,
            title = data.optString("title", heading), date = data.draftDate(date),
            section = if (account.kind == Kind.PROJECT) data.optString("section") else "",
            id = "draft:$slot"
        ))
    }
    val session = rememberDraft(account.id, slot, cancel, snapshot = { fields() }) { data ->
        if (data.optBoolean("full")) {
            finish(data.toString())
            details(data)
        } else {
            amountText = data.optString("amount")
            date = data.draftDate(date)
            sectionText = data.optString("section")
        }
    }
    if (!session.ready) return
    LaunchedEffect(sent) { if (sent) { kotlinx.coroutines.delay(600); sent = false } }
    LaunchedEffect(Unit) {
        runCatching { amountFocus.requestFocus() }
        keyboard?.show()
    }

    fun freshId(): String {
        var id = UUID.randomUUID().toString()
        while (account.entries.any { it.id == id } || id == repeatEntry?.id) {
            id = UUID.randomUUID().toString()
        }
        return id
    }

    fun submit() {
        if (sent) return
        val raw = amountText.trim()
        val cents = parseMoney(raw, account.currency)
        val amountError = when {
            raw.isEmpty() -> t("Ingresa el importe del movimiento.", "Enter the transaction amount.")
            cents == null || cents <= 0L -> t(
                "Ingresa un importe válido mayor a 0 (máx. $digits decimales).",
                "Enter a valid amount greater than 0 (max $digits decimals)."
            )
            else -> null
        }
        val dateError = if (date.isBefore(account.date)) {
            t(
                "La fecha no puede ser anterior al inicio de la cuenta (${account.date.display()}).",
                "The date cannot be before the account start date (${account.date.display()})."
            )
        } else {
            null
        }
        error = amountError ?: dateError
        if (cents == null || cents <= 0L || dateError != null) return

        val cleanTitle = titleText.trim().ifBlank { heading }
        val cleanSection = if (account.kind == Kind.PROJECT) selectedSection else ""
        val entry = Entry(
            amount = if (negative) -cents else cents,
            title = cleanTitle,
            date = date,
            section = cleanSection,
            id = freshId()
        )
        val entries = account.entries + entry
        if (account.copy(entries = entries).balance < 0L) {
            error = t("El movimiento dejaría la cuenta con saldo negativo.", "This transaction would leave the account with a negative balance.")
            return
        }
        val sections = if (
            account.kind == Kind.PROJECT &&
            cleanSection.isNotEmpty() &&
            !account.sections.contains(cleanSection)
        ) {
            account.sections + cleanSection
        } else {
            account.sections
        }
        sent = true
        session.submit(account.copy(entries = entries, sections = sections), save)
    }

    fun openFull() {
        if (sent) return
        val data = fields().put("full", true).put("section", if (account.kind == Kind.PROJECT) selectedSection else "")
        session.finish(data.toString())
        details(data)
    }

    ModalBottomSheet(
        onDismissRequest = cancel,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${account.name} · ${money(account.balance, hidden, account.currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = cancel) {
                    Icon(Icons.Rounded.Close, contentDescription = t("Cerrar", "Close"))
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    error = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocus),
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                placeholder = {
                    Text(
                        text = if (digits > 0) "0." + "0".repeat(digits) else "0",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.End
                    )
                },
                prefix = { Text(account.currency, style = MaterialTheme.typography.headlineMedium) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = t("Fecha · ${date.display()}", "Date · ${date.display()}"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = date == today,
                        enabled = !today.isBefore(account.date),
                        onClick = { date = today; datePicked = true; error = null },
                        label = { Text(t("Hoy", "Today")) }
                    )
                    FilterChip(
                        selected = date == yesterday,
                        enabled = !yesterday.isBefore(account.date),
                        onClick = { date = yesterday; datePicked = true; error = null },
                        label = { Text(t("Ayer", "Yesterday")) }
                    )
                    AssistChip(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, day -> date = LocalDate.of(year, month + 1, day); datePicked = true; error = null },
                                date.year,
                                date.monthValue - 1,
                                date.dayOfMonth
                            ).apply {
                                datePicker.minDate =
                                    account.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            }.show()
                        },
                        label = { Text(t("Calendario", "Calendar")) },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) }
                    )
                }
            }

            if (askSection) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = t("Sección del proyecto", "Project section"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (account.sections.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            account.sections.forEach { name ->
                                FilterChip(
                                    selected = sectionText.trim() == name.trim(),
                                    onClick = { sectionText = name; error = null },
                                    label = { Text(name, maxLines = 1) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = sectionText,
                        onValueChange = { sectionText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(t("Sección (opcional)", "Section (optional)")) },
                        placeholder = { Text(t("Ej. Local, Equipo", "e.g. Premises, Equipment")) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = ::openFull,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(t("Más detalles", "More details"))
                }
                Button(
                    onClick = ::submit,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(t("Guardar", "Save"))
                }
            }
        }
    }
}
