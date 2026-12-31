package mx.mokai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun SavingsPanel(account: Account, hidden: Boolean) {
    val today = LocalDate.now()
    fun formatted(value: Long) = money(value, hidden, account.currency)
    val goal = account.goal
    val saved = account.balance
    val horizontal = when (LocalBook.current.density) {
        0 -> 12.dp
        2 -> 20.dp
        else -> 16.dp
    }
    var showMonth by remember(account.id) { mutableStateOf(false) }
    val monthEntries = remember(account.entries, today) {
        account.entries.filter { !it.date.isAfter(today) && it.date.year == today.year && it.date.month == today.month }
            .sortedByDescending { it.date }
    }
    val monthNet = monthEntries.sumOf { it.amount }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = horizontal, end = horizontal, top = 2.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (goal > 0L) {
            val remaining = (goal - saved).coerceAtLeast(0L)
            val done = remaining == 0L
            if (done) {
                Text(
                    text = t("Meta cumplida", "Goal reached"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = t("Te faltan ", "Still needed ") + formatted(remaining),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            account.target?.let { targetDate ->
                val days = ChronoUnit.DAYS.between(today, targetDate)
                val note = when {
                    done -> t("Objetivo: ", "Goal: ") + targetDate.display()
                    days == 0L -> t("La meta vence hoy", "Target date is today")
                    days < 0 -> t("Fecha objetivo superada · ", "Target date passed · ") + targetDate.display()
                    else -> {
                        val daily = (remaining + days - 1) / days // redondeo arriba en centavos
                        "${targetDate.display()} · ${formatted(daily)}" + t("/día", "/day")
                    }
                }
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { showMonth = !showMonth }.padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Text(t("Este mes", "This month"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val netLabel = (if (monthNet > 0) "+" else "") + formatted(monthNet)
            Text(
                if (monthEntries.isEmpty()) t("Sin movimientos", "No transactions") else "$netLabel ${if (showMonth) "▲" else "▼"}",
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    monthEntries.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                    monthNet >= 0 -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.error
                },
                fontWeight = FontWeight.Medium
            )
        }
        if (showMonth && monthEntries.isNotEmpty()) {
            val deposits = monthEntries.filter { it.amount > 0 }.sumOf { it.amount }
            listOf(t("Depósitos", "Deposits") to deposits, t("Retiros", "Withdrawals") to deposits - monthNet).forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(formatted(value), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
