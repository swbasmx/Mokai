package mx.mokai

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

enum class Kind(private val es: String, private val en: String) {
    DEBT("Deuda", "Debt"), PROJECT("Inversión", "Investment"), SAVING("Ahorro", "Savings");
    val label get() = t(es, en)
}

internal val english = androidx.compose.runtime.mutableStateOf(false)
fun t(es: String, en: String) = if (english.value) en else es

data class Entry(
    val amount: Long, // positive: charge, expense or deposit; negative: payment or withdrawal
    val title: String,
    val date: LocalDate = LocalDate.now(),
    val section: String = "",
    val id: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis()
)

data class Account(
    val kind: Kind,
    val name: String,
    val id: String = UUID.randomUUID().toString(),
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    val photo: String = "",
    val icon: Int = kind.ordinal,
    val color: Int = kind.ordinal,
    val owedToMe: Boolean = false,
    val goal: Long = 0,
    val sections: List<String> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val target: LocalDate? = null,
    val currency: String = "MXN",
    val customCover: Int? = null,
    val historyOrder: Int = 0
) {
    val balance = entries.sumOf { it.amount }
    val total = entries.sumOf { it.amount.coerceAtLeast(0L) }
    val label get() = when {
        kind != Kind.DEBT -> kind.label
        owedToMe -> t("Me deben", "Owed to me")
        else -> t("Debo", "I owe")
    }
}

data class Book(
    val accounts: List<Account> = emptyList(),
    val grid: Boolean = false,
    val summary: Boolean = true,
    val photoColors: Boolean = true,
    val hidden: Boolean = false,
    val theme: Int = 0, // system, light, dark
    val palette: Int = 0,
    val customColor: Int = 0xFF00745D.toInt(),
    val amoled: Boolean = false,
    val coverSize: Int = 1,
    val coverShape: Int = 0,
    val sort: Int = 0,
    val reverse: Boolean = false,
    val haptics: Boolean = true,
    val compactMoney: Boolean = false,
    val language: String = "auto",
    val defaultCurrency: String = "MXN",
    val intensity: Int = 1,
    val density: Int = 1,
    val trash: List<Removed> = emptyList(),
    val gestures: Boolean = true
)

// Stable sorting preserves insertion order on ties; reverse for newest-first views.
fun List<Entry>.orderedHistory(order: Int): List<Entry> {
    val chronological = compareBy<Entry> { it.date }.thenBy { it.createdAt }
    val amount = compareBy<Entry> { kotlin.math.abs(it.amount) }
    return when (order) {
        1 -> sortedWith(chronological)
        2 -> asReversed().sortedWith(amount.reversed().then(chronological.reversed()))
        3 -> asReversed().sortedWith(amount.then(chronological.reversed()))
        else -> asReversed().sortedWith(chronological.reversed())
    }
}

fun Account.progressPercent(): Int? {
    val ratio = progressFraction() ?: return null
    val complete = if (kind == Kind.DEBT) balance <= 0L else balance >= goal
    return if (complete) 100 else (ratio * 100).toInt().coerceIn(0,99)
}

internal fun Account.reviewReasons(previous: Account?, today: LocalDate = LocalDate.now()): List<String> {
    if (previous != null && previous.entries === entries && previous.date == date && previous.goal == goal) return emptyList()
    val prior = previous?.entries.orEmpty()
    val changes = when {
        previous == null -> entries
        entries.size == prior.size + 1 -> listOf(entries.last())
        entries.size != prior.size -> emptyList()
        else -> entries.filterIndexed { index, e -> e.amount != prior[index].amount || e.date != prior[index].date || e.title != prior[index].title }
    }
    val limit = 1_000_000L * when (currencyDigits(currency)) { 0 -> 1; 3 -> 1000; else -> 100 }
    return buildList {
        if ((previous?.date != date && date > today) || changes.any { it.date > today }) {
            add(t("La fecha es futura. El saldo cambiará desde ahora.", "The date is in the future. Your balance will change now."))
        }
        if ((previous?.goal != goal && goal >= limit) || changes.any { kotlin.math.abs(it.amount) >= limit }) {
            add(t("El importe es de un millón o más ($currency).", "The amount is one million or more ($currency)."))
        }
        if (changes.any { e -> prior.any { other ->
            other.id != e.id && other.amount == e.amount && other.date == e.date &&
                other.title.trim().equals(e.title.trim(), true) && other.section == e.section
        } }) add(t("Ya existe un movimiento con el mismo concepto, fecha e importe.", "A transaction with the same title, date and amount already exists."))
    }
}

fun Account.progressFraction(): Float? = when (kind) {
    Kind.DEBT -> {
        val paid = total - balance
        if (total > 0L) (paid.toDouble() / total).coerceIn(0.0, 1.0).toFloat() else null
    }
    Kind.SAVING -> if (goal > 0L) (balance.coerceAtLeast(0L).toDouble() / goal).coerceIn(0.0, 1.0).toFloat() else null
    Kind.PROJECT -> null
}

fun movementTitle(account: Account, negative: Boolean, section: String): String = when(account.kind) {
    Kind.PROJECT -> section.trim().ifEmpty { t("Gasto", "Expense") }
    Kind.DEBT -> if (!negative) t("Cargo", "Charge") else if (account.owedToMe) t("Cobro", "Collection") else t("Abono", "Payment")
    Kind.SAVING -> if (negative) t("Retiro", "Withdrawal") else t("Depósito", "Deposit")
}

internal val compactAmounts = androidx.compose.runtime.mutableStateOf(false)

val currencies = listOf("MXN", "USD", "EUR", "COP", "ARS", "CLP", "PEN", "BRL", "CAD", "GBP", "GTQ", "JPY", "UYU", "BOB", "CRC", "DOP", "HNL", "NIO", "PYG", "VES", "CHF", "AUD", "CNY", "INR", "KRW", "KWD", "BHD", "OMR")
fun currencyDigits(currency: String) = when (currency) {
    "JPY", "CLP", "PYG", "KRW" -> 0
    "KWD", "BHD", "OMR" -> 3
    else -> 2
}

fun plainMoney(value: Long, currency: String): String = value.toBigDecimal().movePointLeft(currencyDigits(currency)).toPlainString()

fun money(value: Long, hidden: Boolean = false, currency: String = "MXN"): String {
    val prefix = if (currency == "MXN") "$" else "$currency "
    if (hidden) return prefix + "••••"
    val digits = currencyDigits(currency)
    val amount = value.toBigDecimal().movePointLeft(digits)
    val decimals = if (compactAmounts.value && amount.stripTrailingZeros().scale() <= 0) 0 else digits
    return prefix + String.format(Locale.US, "%,.${decimals}f", amount)
}

fun parseMoney(text: String, currency: String = "MXN"): Long? {
    val clean = text.trim().replace(',', '.')
    val digits = currencyDigits(currency)
    val decimal = if (digits == 0) "" else "(\\.[0-9]{1,$digits})?"
    if (!clean.matches(Regex("[0-9]{1,10}$decimal"))) return null
    return clean.toBigDecimal().movePointRight(digits).toLong()
}

fun LocalDate.display(): String = format(DateTimeFormatter.ofPattern(t("dd/MM/uuuu", "MM/dd/uuuu")))
