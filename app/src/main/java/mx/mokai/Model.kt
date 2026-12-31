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
    val id: String = UUID.randomUUID().toString()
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
    val customCover: Int? = null
) {
    val balance = entries.sumOf { it.amount }
    val total = entries.filter { it.amount > 0 }.sumOf { it.amount }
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
    val trash: List<Removed> = emptyList()
)

fun Account.progressFraction(): Float? = when (kind) {
    Kind.DEBT -> {
        val paid = entries.filter { it.amount < 0 }.sumOf { -it.amount }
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
