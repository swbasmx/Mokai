package mx.mokai

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

enum class Kind(val label: String) { DEBT("Deuda"), PROJECT("Inversión"), SAVING("Ahorro") }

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
    val target: LocalDate? = null
) {
    val balance = entries.sumOf { it.amount }
    val total = entries.filter { it.amount > 0 }.sumOf { it.amount }
    val label get() = when {
        kind != Kind.DEBT -> kind.label
        owedToMe -> "Me deben"
        else -> "Debo"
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
    val compactMoney: Boolean = false
)

fun movementTitle(account: Account, negative: Boolean, section: String): String = when(account.kind) {
    Kind.PROJECT -> section.trim().ifEmpty { "Gasto" }
    Kind.DEBT -> if (!negative) "Cargo" else if (account.owedToMe) "Cobro" else "Abono"
    Kind.SAVING -> if (negative) "Retiro" else "Depósito"
}

internal val compactAmounts = androidx.compose.runtime.mutableStateOf(false)

fun money(value: Long, hidden: Boolean = false): String = when {
    hidden -> "$••••"
    compactAmounts.value && value % 100L == 0L -> String.format(Locale.US, "$%,d", value / 100)
    else -> String.format(Locale.US, "$%,.2f", value.toBigDecimal().movePointLeft(2))
}

fun parseMoney(text: String): Long? = text.trim().replace(',', '.').let {
    if (it.matches(Regex("[0-9]{1,10}(\\.[0-9]{1,2})?"))) it.toBigDecimal().movePointRight(2).toLong() else null
}

fun LocalDate.display(): String = format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
