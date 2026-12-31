package mx.mokai

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs
import org.json.JSONObject

@Composable
fun AccountForm(
    kind: Kind,
    original: Account?,
    save: (Account) -> Unit,
    cancel: () -> Unit
) {
    val context = LocalContext.current
    val creating = original == null
    val stateKey = original?.id
    val initialCurrency = original?.currency ?: LocalBook.current.defaultCurrency

    // Account no es serializable: se conserva solo para identidad y portada.
    var draft by remember(kind, stateKey) {
        mutableStateOf(original?.copy() ?: Account(kind = kind, name = "", date = LocalDate.now()))
    }
    var currency by rememberSaveable(kind, stateKey) { mutableStateOf(initialCurrency) }
    var nameText by rememberSaveable(kind, stateKey) { mutableStateOf(original?.name ?: "") }
    var noteText by rememberSaveable(kind, stateKey) { mutableStateOf(original?.note ?: "") }
    var date by rememberSaveable(kind, stateKey) { mutableStateOf(original?.date ?: LocalDate.now()) }
    var owedToMe by rememberSaveable(kind, stateKey) { mutableStateOf(original?.owedToMe ?: false) }
    var nameError by rememberSaveable(kind, stateKey) { mutableStateOf<String?>(null) }
    var initialText by rememberSaveable(kind, stateKey) { mutableStateOf("") }
    var initialError by rememberSaveable(kind, stateKey) { mutableStateOf<String?>(null) }
    var interestEnabled by rememberSaveable(kind, stateKey) { mutableStateOf(false) }
    var interestText by rememberSaveable(kind, stateKey) { mutableStateOf("") }
    var interestError by rememberSaveable(kind, stateKey) { mutableStateOf<String?>(null) }
    var prepaidText by rememberSaveable(kind, stateKey) { mutableStateOf("") }
    var prepaidError by rememberSaveable(kind, stateKey) { mutableStateOf<String?>(null) }
    var goalText by rememberSaveable(kind, stateKey) {
        mutableStateOf(original?.goal?.takeIf { it > 0L }?.let { plainMoney(it, initialCurrency) } ?: "")
    }
    var goalError by rememberSaveable(kind, stateKey) { mutableStateOf<String?>(null) }
    var target by rememberSaveable(kind, stateKey) { mutableStateOf(original?.target) }
    var targetError by rememberSaveable(kind, stateKey) { mutableStateOf<String?>(null) }
    var projectSection by rememberSaveable(kind, stateKey) { mutableStateOf("") }
    var attemptedSubmit by rememberSaveable(kind, stateKey) { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    val firstEntry = remember(original) { original?.entries?.minOfOrNull { it.date } }
    val startError = if (firstEntry != null && date > firstEntry)
        t("El inicio no puede ser posterior al primer movimiento (${firstEntry.display()}).",
            "The start date cannot follow the first transaction (${firstEntry.display()}).") else null
    val session = rememberDraft(stateKey, "account:$kind:${original?.currency}", cancel, snapshot = {
        JSONObject().put("currency", currency).put("name", nameText).put("note", noteText)
            .put("date", date.toString()).put("owed", owedToMe).put("initial", initialText)
            .put("interestOn", interestEnabled).put("interest", interestText).put("prepaid", prepaidText)
            .put("goal", goalText).put("target", target?.toString()).put("section", projectSection)
            .put("photo", draft.photo).put("icon", draft.icon).put("color", draft.color).put("cover", draft.customCover)
    }) { data ->
        currency = original?.currency ?: data.optString("currency", initialCurrency)
        nameText = data.optString("name")
        noteText = data.optString("note")
        date = data.draftDate(date)
        owedToMe = data.optBoolean("owed")
        initialText = data.optString("initial")
        interestEnabled = data.optBoolean("interestOn")
        interestText = data.optString("interest")
        prepaidText = data.optString("prepaid")
        goalText = data.optString("goal")
        target = runCatching { LocalDate.parse(data.optString("target")) }.getOrNull()
        projectSection = data.optString("section")
        draft = draft.copy(photo = data.optString("photo"), icon = data.optInt("icon", draft.icon),
            color = data.optInt("color", draft.color), customCover = data.optString("cover").toIntOrNull())
    }
    if (!session.ready) return
    LaunchedEffect(submitted) { if (submitted) { kotlinx.coroutines.delay(600); submitted = false } }

    fun submit() {
        if (submitted) return
        val cleanName = nameText.trim()
        var nameErr: String? = null
        var initialErr: String? = null
        var interestErr: String? = null
        var prepaidErr: String? = null
        var goalErr: String? = null
        var targetErr: String? = null

        if (cleanName.isEmpty()) {
            nameErr = when (kind) {
                Kind.DEBT -> t("Ingresa el nombre de la persona o tienda.", "Enter the person or store name.")
                Kind.SAVING -> t("Ingresa el nombre del ahorro.", "Enter the savings name.")
                Kind.PROJECT -> t("Ingresa el nombre de la inversión.", "Enter the investment name.")
            }
        }

        val parserDigits = currencyDigits(currency)
        val parsedGoal: Long = if (kind == Kind.SAVING) {
            val rawGoal = goalText.trim()
            if (rawGoal.isEmpty()) {
                0L
            } else {
                val value = parseMoney(rawGoal, currency)
                if (value == null) {
                    goalErr = t(
                        "Ingresa una meta válida (máx. $parserDigits decimales).",
                        "Enter a valid goal (max $parserDigits decimals)."
                    )
                    0L
                } else {
                    value
                }
            }
        } else {
            draft.goal
        }

        val savingTarget: LocalDate? = if (kind == Kind.SAVING && parsedGoal > 0L) {
            val picked = target
            if (picked != null && picked.isBefore(date)) {
                targetErr = t(
                    "La fecha objetivo no puede ser anterior al inicio de la cuenta (${date.display()}).",
                    "The target date cannot be before the account start date (${date.display()})."
                )
                null
            } else {
                picked
            }
        } else {
            null
        }

        var debtInitial = 0L
        var debtInterest = 0L
        var debtPrepaid = 0L
        var savingInitial = 0L
        var projectInitial = 0L

        if (creating) {
            when (kind) {
                Kind.DEBT -> {
                    val rawInitial = initialText.trim()
                    val parsedInitial = parseMoney(rawInitial, currency)
                    when {
                        rawInitial.isEmpty() -> initialErr = t("El monto inicial es obligatorio.", "The initial amount is required.")
                        parsedInitial == null || parsedInitial <= 0L ->
                            initialErr = t("Ingresa un monto inicial válido mayor a 0.", "Enter a valid initial amount greater than 0.")
                        else -> debtInitial = parsedInitial
                    }

                    if (interestEnabled) {
                        val parsedInterest = parseMoney(interestText.trim(), currency)
                        if (parsedInterest == null || parsedInterest <= 0L) {
                            interestErr = t("Ingresa un interés fijo válido mayor a 0.", "Enter a valid fixed interest greater than 0.")
                        } else {
                            debtInterest = parsedInterest
                        }
                    }

                    if (prepaidText.isNotBlank()) {
                        val parsedPrepaid = parseMoney(prepaidText.trim(), currency)
                        when {
                            parsedPrepaid == null || parsedPrepaid <= 0L ->
                                prepaidErr = t("Ingresa un abono previo válido mayor a 0.", "Enter a valid previous payment greater than 0.")
                            initialErr == null && interestErr == null &&
                                parsedPrepaid > debtInitial + debtInterest ->
                                prepaidErr = t("El abono previo no puede exceder la deuda inicial.", "The previous payment cannot exceed the initial debt.")
                            else -> debtPrepaid = parsedPrepaid
                        }
                    }
                }

                Kind.SAVING -> {
                    if (initialText.isNotBlank()) {
                        val parsed = parseMoney(initialText.trim(), currency)
                        if (parsed == null) {
                            initialErr = t(
                                "Ingresa un saldo inicial válido (máx. $parserDigits decimales).",
                                "Enter a valid initial balance (max $parserDigits decimals)."
                            )
                        } else {
                            savingInitial = parsed
                        }
                    }
                }

                Kind.PROJECT -> {
                    if (initialText.isNotBlank()) {
                        val parsed = parseMoney(initialText.trim(), currency)
                        if (parsed == null) {
                            initialErr = t(
                                "Ingresa una inversión inicial válida (máx. $parserDigits decimales).",
                                "Enter a valid initial investment (max $parserDigits decimals)."
                            )
                        } else {
                            projectInitial = parsed
                        }
                    }
                }
            }
        }

        nameError = nameErr
        initialError = initialErr
        interestError = interestErr
        prepaidError = prepaidErr
        goalError = goalErr
        targetError = targetErr
        attemptedSubmit = true
        if (listOfNotNull(nameErr, initialErr, interestErr, prepaidErr, goalErr, targetErr, startError).isNotEmpty()) return

        val base = draft.copy(
            kind = kind,
            name = cleanName,
            note = noteText.trim(),
            date = date,
            owedToMe = owedToMe,
            currency = currency
        )
        val result = if (original != null) {
            // Al editar se conservan los movimientos y las secciones originales.
            if (kind == Kind.SAVING) {
                base.copy(goal = parsedGoal, target = savingTarget)
            } else {
                base.copy(target = original.target)
            }
        } else {
            when (kind) {
                Kind.DEBT -> {
                    val entries = buildList {
                        add(Entry(amount = debtInitial, title = t("Deuda inicial", "Initial debt"), date = date))
                        if (interestEnabled && debtInterest > 0L) {
                            add(
                                Entry(
                                    amount = debtInterest,
                                    title = t("Interés fijo ($currency)", "Fixed interest ($currency)"),
                                    date = date
                                )
                            )
                        }
                        if (debtPrepaid > 0L) {
                            add(Entry(amount = -debtPrepaid, title = t("Abono previo", "Previous payment"), date = date))
                        }
                    }
                    base.copy(
                        owedToMe = owedToMe,
                        goal = 0L,
                        entries = entries,
                        sections = emptyList()
                    )
                }

                Kind.SAVING -> {
                    val entries = if (savingInitial > 0L) {
                        listOf(Entry(amount = savingInitial, title = t("Saldo inicial", "Initial balance"), date = date))
                    } else {
                        emptyList()
                    }
                    base.copy(goal = parsedGoal, target = savingTarget, entries = entries, sections = emptyList())
                }

                Kind.PROJECT -> {
                    val cleanSection = projectSection.trim()
                    val entries = if (projectInitial > 0L) {
                        listOf(
                            Entry(
                                amount = projectInitial,
                                title = t("Inversión inicial", "Initial investment"),
                                date = date,
                                section = cleanSection
                            )
                        )
                    } else {
                        emptyList()
                    }
                    val sections = if (cleanSection.isNotEmpty()) {
                        listOf(cleanSection)
                    } else {
                        emptyList()
                    }
                    base.copy(goal = 0L, entries = entries, sections = sections)
                }
            }
        }
        submitted = true
        session.submit(result, save)
    }

    val hasVisibleErrors = attemptedSubmit &&
        listOfNotNull(nameError, initialError, interestError, prepaidError, goalError, targetError).isNotEmpty()

    val formTitle = when {
        original == null && kind == Kind.DEBT -> t("Nueva deuda", "New debt")
        original != null && kind == Kind.DEBT -> t("Editar deuda", "Edit debt")
        original == null && kind == Kind.SAVING -> t("Nuevo ahorro", "New savings")
        original != null && kind == Kind.SAVING -> t("Editar ahorro", "Edit savings")
        original == null -> t("Nueva inversión", "New investment")
        else -> t("Editar inversión", "Edit investment")
    }
    val introIcon = when (kind) {
        Kind.DEBT -> Icons.Rounded.Payments
        Kind.SAVING -> Icons.Rounded.Savings
        Kind.PROJECT -> Icons.Rounded.TrendingUp
    }
    val introText = when (kind) {
        Kind.DEBT -> t(
            "Registra lo que debes o lo que te deben. Todos los importes se manejan en la moneda de la cuenta.",
            "Record what you owe or what you're owed. All amounts are handled in the account currency."
        )
        Kind.SAVING -> t(
            "Define tu ahorro, su saldo inicial y la meta que quieres alcanzar.",
            "Set up your savings, its initial balance and the goal you want to reach."
        )
        Kind.PROJECT -> t(
            "Organiza tu inversión por secciones y lleva el control de sus gastos.",
            "Organize your investment by sections and keep track of its expenses."
        )
    }
    val nameLabel = when (kind) {
        Kind.DEBT -> t("Persona o tienda", "Person or store")
        Kind.SAVING -> t("Nombre del ahorro", "Savings name")
        Kind.PROJECT -> t("Nombre de la inversión", "Investment name")
    }
    val namePlaceholder = when (kind) {
        Kind.DEBT -> if (owedToMe) t("Ej. Luis, Abarrotes Central", "e.g. Luis, Central Grocery") else t("Ej. Ana, Ferretería del Norte", "e.g. Ana, North Hardware")
        Kind.SAVING -> t("Ej. Viaje a Oaxaca", "e.g. Trip to Oaxaca")
        Kind.PROJECT -> t("Ej. Local para café", "e.g. Coffee shop space")
    }
    val notePlaceholder = when (kind) {
        Kind.DEBT -> t("Ej. Acordado en persona, referencia o plazo", "e.g. Agreed in person, reference or due date")
        Kind.SAVING -> t("Ej. Para el enganche de la casa", "e.g. For the house down payment")
        Kind.PROJECT -> t("Ej. Sociedad con dos personas", "e.g. Partnership with two people")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        FormTopBar(title = formTitle, onCancel = cancel, onSave = { submit() })

        if (hasVisibleErrors) {
            ErrorBanner(
                message = t("Revisa los campos marcados antes de guardar.", "Check the highlighted fields before saving."),
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IntroBanner(icon = introIcon, text = introText)

            FormCard(title = t("Datos de la cuenta", "Account details")) {
                if (kind == Kind.DEBT) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = t("Tipo de deuda", "Debt type"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChoiceButton(
                                label = t("Debo", "I owe"),
                                selected = !owedToMe,
                                modifier = Modifier.weight(1f),
                                onClick = { owedToMe = false }
                            )
                            ChoiceButton(
                                label = t("Me deben", "Owed to me"),
                                selected = owedToMe,
                                modifier = Modifier.weight(1f),
                                onClick = { owedToMe = true }
                            )
                        }
                        Text(
                            text = if (owedToMe) t("Te deben dinero a ti.", "They owe you money.") else t("Tú debes el dinero.", "You owe the money."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = {
                        nameText = it
                        nameError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("$nameLabel *") },
                    placeholder = { Text(namePlaceholder) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = {
                        val error = nameError
                        if (error != null) Text(error) else Text(t("Obligatorio.", "Required."))
                    },
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(t("Nota (opcional)", "Note (optional)")) },
                    placeholder = { Text(notePlaceholder) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp)
                )

                DateField(
                    label = t("Fecha de inicio", "Start date"),
                    date = date,
                    error = startError,
                    onClick = {
                        openDatePicker(context, date) { picked ->
                            date = picked
                            targetError = null
                        }
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = t("Moneda", "Currency"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (creating) {
                        CurrencyPicker(code = currency, change = { picked ->
                            currency = picked
                            initialError = null
                            interestError = null
                            prepaidError = null
                            goalError = null
                        })
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = currency,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }

            if (creating && kind == Kind.DEBT) {
                FormCard(
                    title = t("Deuda inicial", "Initial debt"),
                    subtitle = t("El monto inicial se guarda como un movimiento positivo.", "The initial amount is saved as a positive transaction.")
                ) {
                    MoneyField(
                        value = initialText,
                        onValueChange = {
                            initialText = it
                            initialError = null
                            prepaidError = null
                        },
                        label = t("Monto inicial *", "Initial amount *"),
                        currency = currency,
                        error = initialError,
                        hint = t("Monto original de la deuda, antes de abonos.", "Original debt amount, before payments.")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                interestEnabled = !interestEnabled
                                interestError = null
                                prepaidError = null
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t("Interés fijo ($currency)", "Fixed interest ($currency)"),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = t("Opcional. Se registra como un movimiento aparte.", "Optional. It is recorded as a separate transaction."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = interestEnabled,
                            onCheckedChange = {
                                interestEnabled = it
                                interestError = null
                                prepaidError = null
                            }
                        )
                    }

                    if (interestEnabled) {
                        MoneyField(
                            value = interestText,
                            onValueChange = {
                                interestText = it
                                interestError = null
                                prepaidError = null
                            },
                            label = t("Interés fijo ($currency)", "Fixed interest ($currency)"),
                            currency = currency,
                            error = interestError,
                            hint = t("Se sumará a la deuda como cargo independiente.", "It will be added to the debt as a separate charge.")
                        )
                    }

                    MoneyField(
                        value = prepaidText,
                        onValueChange = {
                            prepaidText = it
                            prepaidError = null
                        },
                        label = t("Abono previo (opcional)", "Previous payment (optional)"),
                        currency = currency,
                        error = prepaidError,
                        hint = t("No puede superar el total de la deuda inicial.", "It cannot exceed the total initial debt.")
                    )
                }
            }

            if (kind == Kind.SAVING) {
                FormCard(
                    title = if (creating) t("Ahorro inicial", "Initial savings") else t("Meta de ahorro", "Savings goal"),
                    subtitle = if (creating) {
                        t("Define con cuánto empiezas y la meta que quieres alcanzar.", "Set how much you start with and the goal you want to reach.")
                    } else {
                        t("Puedes ajustar tu meta cuando quieras.", "You can adjust your goal whenever you like.")
                    }
                ) {
                    if (creating) {
                        MoneyField(
                            value = initialText,
                            onValueChange = {
                                initialText = it
                                initialError = null
                            },
                            label = t("Saldo inicial (opcional)", "Initial balance (optional)"),
                            currency = currency,
                            error = initialError,
                            hint = t("Si lo dejas vacío, el ahorro inicia en cero.", "If left empty, the savings starts at zero.")
                        )
                    }
                    MoneyField(
                        value = goalText,
                        onValueChange = {
                            goalText = it
                            goalError = null
                            targetError = null
                        },
                        label = t("Meta de ahorro (opcional)", "Savings goal (optional)"),
                        currency = currency,
                        error = goalError,
                        hint = if (creating) {
                            t("Déjala vacía si aún no defines una meta.", "Leave it empty if you haven't set a goal yet.")
                        } else {
                            t("Déjala vacía para quitar la meta.", "Leave it empty to remove the goal.")
                        }
                    )
                    if ((parseMoney(goalText.trim(), currency) ?: 0L) > 0L) {
                        DateField(
                            label = t("Fecha objetivo (opcional)", "Target date (optional)"),
                            date = target ?: date,
                            error = targetError,
                            dateLabel = target?.display() ?: t("Sin fecha objetivo", "No target date"),
                            actionLabel = if (target == null) t("Elegir", "Choose") else t("Cambiar", "Change"),
                            onClick = {
                                openDatePicker(context, target ?: date, min = date) { picked ->
                                    target = picked
                                    targetError = null
                                }
                            }
                        )
                        if (target != null) {
                            TextButton(onClick = {
                                target = null
                                targetError = null
                            }) {
                                Text(t("Quitar fecha objetivo", "Remove target date"))
                            }
                        }
                    }
                }
            }

            if (creating && kind == Kind.PROJECT) {
                FormCard(
                    title = t("Inversión inicial", "Initial investment"),
                    subtitle = t("Registra el gasto con el que abre la cuenta y asígnalo a una sección.", "Record the expense the account opens with and assign it to a section.")
                ) {
                    MoneyField(
                        value = initialText,
                        onValueChange = {
                            initialText = it
                            initialError = null
                        },
                        label = t("Inversión inicial (opcional)", "Initial investment (optional)"),
                        currency = currency,
                        error = initialError,
                        hint = t("Si lo dejas vacío, la inversión inicia sin movimientos.", "If left empty, the investment starts with no transactions.")
                    )
                    OutlinedTextField(
                        value = projectSection,
                        onValueChange = { projectSection = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(t("Sección (opcional)", "Section (optional)")) },
                        placeholder = { Text(t("Ej. Local, Equipo", "e.g. Premises, Equipment")) },
                        singleLine = true,
                        supportingText = {
                            Text(t("Se agregará a las secciones del proyecto.", "It will be added to the project's sections."))
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            FormCard(
                title = t("Portada", "Cover"),
                subtitle = t("Personaliza la foto, el ícono y el color de la cuenta.", "Customize the account photo, icon and color.")
            ) {
                CoverEditor(
                    account = draft,
                    change = { updated ->
                        // CoverEditor solo modifica los datos de portada.
                        draft = draft.copy(
                            photo = updated.photo,
                            icon = updated.icon,
                            color = updated.color,
                            customCover = updated.customCover
                        )
                    }
                )
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
fun MovementForm(
    account: Account,
    original: Entry?,
    negative: Boolean,
    section: String,
    save: (Account) -> Unit,
    cancel: () -> Unit,
    seed: Entry? = null
) {
    val context = LocalContext.current
    val hidden = LocalBook.current.hidden
    val newSeed = if (original == null) seed else null
    val initialSection = (original?.section ?: newSeed?.section ?: section).trim()
    val initialTitle = movementTitle(account, negative, initialSection)
    val seedTitle = newSeed?.title?.takeIf { it.isNotBlank() }
    val seedTitleEdited = seedTitle != null && seedTitle != initialTitle
    val keyAccount = account.id
    val keyOriginal = original?.id
    val keySeed = newSeed?.id

    var amountText by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) {
        mutableStateOf(
            when {
                original != null && abs(original.amount) > 0L -> plainMoney(abs(original.amount), account.currency)
                original != null -> ""
                newSeed != null && abs(newSeed.amount) > 0L -> plainMoney(abs(newSeed.amount), account.currency)
                else -> ""
            }
        )
    }
    var amountError by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) { mutableStateOf<String?>(null) }
    var titleText by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) {
        mutableStateOf(
            original?.title?.takeIf { it.isNotBlank() }
                ?: seedTitle
                ?: initialTitle
        )
    }
    var titleEdited by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) {
        mutableStateOf(original?.title?.isNotBlank() == true || seedTitleEdited)
    }
    var date by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) {
        mutableStateOf(original?.date ?: newSeed?.date ?: LocalDate.now().coerceAtLeast(account.date))
    }
    var dateError by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) { mutableStateOf<String?>(null) }
    var sectionText by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) {
        mutableStateOf(initialSection)
    }
    var banner by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) { mutableStateOf<String?>(null) }
    var showDeleteDialog by rememberSaveable(keyAccount, keyOriginal, negative, keySeed) { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    val transfer = newSeed?.id?.takeIf { it.startsWith("draft:") }?.removePrefix("draft:")
    val slot = transfer ?: movementKey(account, negative, section, original, null)
    val session = rememberDraft(account.id, slot, cancel, handoff = transfer != null, snapshot = {
        JSONObject().put("full", true).put("amount", amountText).put("title", titleText)
            .put("edited", titleEdited).put("date", date.toString()).put("section", sectionText)
    }) { data ->
        amountText = data.optString("amount")
        titleText = data.optString("title", initialTitle)
        titleEdited = data.optBoolean("edited")
        sectionText = data.optString("section")
        date = data.draftDate(date)
    }
    if (!session.ready) return
    LaunchedEffect(submitted) { if (submitted) { kotlinx.coroutines.delay(600); submitted = false } }

    val fallbackTitle = movementTitle(account, negative, sectionText.trim())

    fun updateSection(next: String) {
        sectionText = next
        banner = null
        if (account.kind == Kind.PROJECT && !titleEdited) {
            titleText = movementTitle(account, negative, next.trim())
        }
    }

    val previousAmount = original?.let { entry ->
        account.entries.firstOrNull { it.id == entry.id }?.amount ?: 0L
    } ?: 0L
    val baseBalance = account.balance - previousAmount
    val parsedCents = parseMoney(amountText, account.currency)?.takeIf { it > 0L }
    val delta = parsedCents?.let { if (negative) -it else it }
    val projectedBalance = delta?.let { baseBalance + it }

    fun submit() {
        if (submitted) return
        val rawAmount = amountText.trim()
        val cents = parseMoney(rawAmount, account.currency)
        val digits = currencyDigits(account.currency)
        val amountErr = when {
            rawAmount.isEmpty() -> t("Ingresa el importe del movimiento.", "Enter the transaction amount.")
            cents == null || cents <= 0L -> t(
                "Ingresa un importe válido mayor a 0 (máx. $digits decimales).",
                "Enter a valid amount greater than 0 (max $digits decimals)."
            )
            else -> null
        }
        val dateErr = if (date.isBefore(account.date)) {
            t(
                "La fecha no puede ser anterior al inicio de la cuenta (${account.date.display()}).",
                "The date cannot be before the account start date (${account.date.display()})."
            )
        } else {
            null
        }

        amountError = amountErr
        dateError = dateErr

        if (amountErr != null || dateErr != null || cents == null) {
            banner = t("Revisa los campos marcados antes de guardar.", "Check the highlighted fields before saving.")
            return
        }

        val signedAmount = if (negative) -cents else cents
        val cleanSection = if (account.kind == Kind.PROJECT) {
            sectionText.trim()
        } else {
            original?.section ?: newSeed?.section ?: ""
        }
        val cleanTitle = titleText.trim().ifBlank { movementTitle(account, negative, cleanSection) }
        val entryId = original?.id
        val entry = Entry(
            amount = signedAmount,
            title = cleanTitle,
            date = date,
            section = cleanSection,
            id = entryId ?: UUID.randomUUID().toString(),
            createdAt = original?.createdAt ?: System.currentTimeMillis()
        )
        val exists = entryId != null && account.entries.any { it.id == entryId }
        val updatedEntries = if (exists) {
            account.entries.map { if (it.id == entryId) entry else it }
        } else {
            account.entries + entry
        }
        val updatedSections = if (
            account.kind == Kind.PROJECT &&
            cleanSection.isNotEmpty() &&
            !account.sections.contains(cleanSection)
        ) {
            account.sections + cleanSection
        } else {
            account.sections
        }
        val updatedAccount = account.copy(entries = updatedEntries, sections = updatedSections)

        if (updatedAccount.balance < 0L) {
            banner = if (negative) {
                t(
                    "El movimiento dejaría la cuenta con saldo negativo. Reduce el importe o registra una entrada.",
                    "This transaction would leave the account with a negative balance. Reduce the amount or record a deposit."
                )
            } else {
                t(
                    "El movimiento dejaría la cuenta con saldo negativo. Revisa los movimientos de la cuenta.",
                    "This transaction would leave the account with a negative balance. Review the account transactions."
                )
            }
        } else {
            banner = null
            submitted = true
            session.submit(updatedAccount, save)
        }
    }

    fun deleteOriginal() {
        if (submitted) return
        val target = original ?: return
        val remaining = account.entries.filterNot { it.id == target.id }
        val updatedAccount = account.copy(entries = remaining)
        if (updatedAccount.balance < 0L) {
            banner = t(
                "No se puede eliminar «${target.title}»: la cuenta quedaría con saldo negativo.",
                "Cannot delete \"${target.title}\": the account would be left with a negative balance."
            )
        } else {
            banner = null
            submitted = true
            session.submit(updatedAccount, save)
        }
    }

    val formTitle = if (original != null) {
        t("Editar ${fallbackTitle.lowercase()}", "Edit ${fallbackTitle.lowercase()}")
    } else {
        t("Nuevo ${fallbackTitle.lowercase()}", "New ${fallbackTitle.lowercase()}")
    }
    val introIcon = if (negative) Icons.Rounded.Remove else Icons.Rounded.Add
    val introText = if (negative) {
        t(
            "Este movimiento restará del saldo de «${account.name}».",
            "This transaction will subtract from the balance of \"${account.name}\"."
        )
    } else {
        t(
            "Este movimiento sumará al saldo de «${account.name}».",
            "This transaction will add to the balance of \"${account.name}\"."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        FormTopBar(title = formTitle, onCancel = cancel, onSave = { submit() })

        if (banner != null) {
            ErrorBanner(
                message = banner.orEmpty(),
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IntroBanner(icon = introIcon, text = introText)

            FormCard(title = t("Movimiento", "Transaction")) {
                MoneyField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        amountError = null
                        banner = null
                    },
                    label = t("Importe *", "Amount *"),
                    currency = account.currency,
                    error = amountError,
                    hint = if (negative) {
                        t("Escribe solo el monto; se restará del saldo.", "Enter only the amount; it will be subtracted from the balance.")
                    } else {
                        t("Escribe solo el monto; se sumará al saldo.", "Enter only the amount; it will be added to the balance.")
                    }
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t("Saldo actual", "Current balance"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = money(account.balance, hidden, account.currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = t("Saldo resultante", "Resulting balance"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            val resultColor = if (projectedBalance != null && projectedBalance < 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                            Text(
                                text = projectedBalance?.let { money(it, hidden, account.currency) } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = resultColor
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = {
                        titleText = it
                        titleEdited = it.isNotBlank()
                        banner = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(t("Título", "Title")) },
                    placeholder = { Text(fallbackTitle) },
                    singleLine = true,
                    supportingText = {
                        Text(t("Si lo dejas vacío se usará «$fallbackTitle».", "If left empty, \"$fallbackTitle\" will be used."))
                    },
                    shape = RoundedCornerShape(14.dp)
                )

                DateField(
                    label = t("Fecha del movimiento", "Transaction date"),
                    date = date,
                    error = dateError,
                    onClick = {
                        openDatePicker(context, date, min = account.date) { picked ->
                            date = picked
                            dateError = null
                            banner = null
                        }
                    }
                )
            }

            if (account.kind == Kind.PROJECT) {
                FormCard(
                    title = t("Sección del proyecto", "Project section"),
                    subtitle = t("Elige una sección existente o escribe una nueva.", "Choose an existing section or write a new one.")
                ) {
                    if (account.sections.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            account.sections.forEach { name ->
                                ChoiceButton(
                                    label = name,
                                    selected = sectionText.trim() == name.trim(),
                                    onClick = {
                                        updateSection(name)
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = sectionText,
                        onValueChange = { updateSection(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(t("Sección (opcional)", "Section (optional)")) },
                        placeholder = { Text(t("Ej. Local, Equipo", "e.g. Premises, Equipment")) },
                        singleLine = true,
                        supportingText = {
                            val clean = sectionText.trim()
                            when {
                                clean.isEmpty() -> Text(t("El movimiento quedará sin sección.", "The transaction will have no section."))
                                account.sections.contains(clean) ->
                                    Text(t("Se guardará en esta sección del proyecto.", "It will be saved in this project section."))
                                else -> Text(t("Se agregará «$clean» a las secciones del proyecto.", "\"$clean\" will be added to the project sections."))
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            if (original != null) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(t("Eliminar movimiento", "Delete transaction"), fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(2.dp))
        }
    }

    if (showDeleteDialog && original != null) {
        val target = original
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(t("¿Eliminar movimiento?", "Delete transaction?")) },
            text = {
                Text(
                    t(
                        "Se eliminará «${target.title}» por ${money(abs(target.amount), hidden, account.currency)}.",
                        "\"${target.title}\" will be deleted for ${money(abs(target.amount), hidden, account.currency)}."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        deleteOriginal()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(t("Eliminar", "Delete"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(t("Cancelar", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun FormTopBar(
    title: String,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(t("Cancelar", "Cancel"), fontWeight = FontWeight.Medium)
                }
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(t("Guardar", "Save"), fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun FormCard(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun IntroBanner(icon: ImageVector, text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    currency: String,
    error: String?,
    hint: String
) {
    val digits = currencyDigits(currency)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(if (digits > 0) "0." + "0".repeat(digits) else "0") },
        prefix = { Text(currency) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = error != null,
        supportingText = {
            if (error != null) {
                Text(error)
            } else {
                Text(hint)
            }
        },
        shape = RoundedCornerShape(14.dp)
    )
}

@Composable
private fun DateField(
    label: String,
    date: LocalDate,
    error: String?,
    onClick: () -> Unit,
    dateLabel: String = date.display(),
    actionLabel: String = t("Cambiar", "Change")
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            border = BorderStroke(
                1.dp,
                if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DateRange,
                    contentDescription = null,
                    tint = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 6.dp)
            )
        }
    }
}

@Composable
private fun ChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun openDatePicker(
    context: Context,
    initial: LocalDate,
    min: LocalDate? = null,
    onPick: (LocalDate) -> Unit
) {
    val start = if (min != null && initial.isBefore(min)) min else initial
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            onPick(LocalDate.of(year, month + 1, dayOfMonth))
        },
        start.year,
        start.monthValue - 1,
        start.dayOfMonth
    ).apply {
        if (min != null) {
            datePicker.minDate = min.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
    }.show()
}
