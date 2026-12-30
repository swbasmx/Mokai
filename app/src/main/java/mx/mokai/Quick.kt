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
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs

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
    val today = remember(account.date) { LocalDate.now().coerceAtLeast(account.date) }
    val yesterday = today.minusDays(1)
    val askSection = account.kind == Kind.PROJECT && section.isBlank()

    var amountText by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf(repeatEntry?.let { plainCents(abs(it.amount)) } ?: "")
    }
    var date by remember(account.id, negative, section, repeatEntry?.id) {
        mutableStateOf(today)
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
        val cents = parseMoney(raw)
        val amountError = when {
            raw.isEmpty() -> "Ingresa el importe del movimiento."
            cents == null || cents <= 0L -> "Ingresa un importe válido mayor a 0 (máx. 2 decimales)."
            else -> null
        }
        val dateError = if (date.isBefore(account.date)) {
            "La fecha no puede ser anterior al inicio de la cuenta (${account.date.display()})."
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
            error = "El movimiento dejaría la cuenta con saldo negativo."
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
        save(account.copy(entries = entries, sections = sections))
    }

    fun openFull() {
        if (sent) return
        val amount = parseMoney(amountText.trim())?.let { if (negative) -it else it } ?: 0L
        more(
            Entry(
                amount = amount,
                title = titleText.trim().ifBlank { heading },
                date = date,
                section = if (account.kind == Kind.PROJECT) selectedSection else "",
                id = freshId()
            )
        )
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
                        text = "${account.name} · ${money(account.balance, LocalBook.current.hidden)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = cancel) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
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
                        text = "0.00",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.End
                    )
                },
                prefix = { Text("$", style = MaterialTheme.typography.headlineMedium) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Fecha · ${date.display()}",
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
                        onClick = { date = today; error = null },
                        label = { Text("Hoy") }
                    )
                    FilterChip(
                        selected = date == yesterday,
                        enabled = !yesterday.isBefore(account.date),
                        onClick = { date = yesterday; error = null },
                        label = { Text("Ayer") }
                    )
                    AssistChip(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, day -> date = LocalDate.of(year, month + 1, day); error = null },
                                date.year,
                                date.monthValue - 1,
                                date.dayOfMonth
                            ).apply {
                                datePicker.minDate =
                                    account.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            }.show()
                        },
                        label = { Text("Calendario") },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) }
                    )
                }
            }

            if (askSection) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sección del proyecto",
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
                        label = { Text("Sección (opcional)") },
                        placeholder = { Text("Ej. Local, Equipo") },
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
                    Text("Más detalles")
                }
                Button(
                    onClick = ::submit,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Guardar")
                }
            }
        }
    }
}

private fun plainCents(cents: Long): String =
    if (cents <= 0L) "" else BigDecimal.valueOf(cents, 2).toPlainString()
