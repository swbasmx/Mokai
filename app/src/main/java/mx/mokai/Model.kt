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
    val archived: Boolean = false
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
    val theme: Int = 0 // system, light, dark
)

fun money(value: Long, hidden: Boolean = false): String = if (hidden) "$••••" else
    String.format(Locale.US, "$%,.2f", value.toBigDecimal().movePointLeft(2))

fun parseMoney(text: String): Long? = text.trim().replace(',', '.').let {
    if (it.matches(Regex("[0-9]{1,10}(\\.[0-9]{1,2})?"))) it.toBigDecimal().movePointRight(2).toLong() else null
}

fun LocalDate.display(): String = format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
