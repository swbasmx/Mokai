package mx.mokai

import androidx.compose.animation.core.animateFloatAsState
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
import kotlin.math.roundToInt

@Composable
fun SavingsPanel(account: Account, hidden: Boolean) {
    val today = LocalDate.now()
    fun formatted(value:Long) = money(value, hidden, account.currency)
    val goal = account.goal
    val saved = account.balance
    val hasGoal = goal > 0L
    var showMonth by remember(account.id) { mutableStateOf(false) }
    val monthEntries = remember(account.entries, today) {
        account.entries.filter { !it.date.isAfter(today) && it.date.year == today.year && it.date.month == today.month }
            .sortedByDescending { it.date }
    }
    val monthNet = monthEntries.sumOf { it.amount }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasGoal) {
            val remaining = (goal - saved).coerceAtLeast(0L)
            val done = remaining == 0L
            val raw = (saved.toDouble() / goal).coerceIn(0.0, 1.0)
            val pct = if (done) 100 else (raw * 100).toInt().coerceIn(0, 99)
            val anim by animateFloatAsState(targetValue = raw.toFloat(), label = "goal")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t("Meta ","Goal ") + formatted(goal), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (done) t("Meta cumplida", "Goal reached") else "$pct%", style = MaterialTheme.typography.labelMedium,
                    color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal)
            }
            LinearProgressIndicator(
                progress = { anim },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
            )
            if (!done) {
                Text(t("Faltan ","Remaining: ") + formatted(remaining), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            account.target?.let { t ->
                val days = ChronoUnit.DAYS.between(today, t)
                val note = when {
                    done -> t("Objetivo: ","Goal: ") + t.display()
                    days == 0L -> t("La meta vence hoy","Target date is today")
                    days < 0 -> t("Fecha objetivo superada · ","Target date passed · ") + t.display()
                    else -> {
                        val daily = (remaining + days - 1) / days // redondeo arriba en centavos
                        "${t.display()} · ${formatted(daily)}" + t("/día", "/day")
                    }
                }
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { showMonth = !showMonth }.padding(vertical = 4.dp),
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
