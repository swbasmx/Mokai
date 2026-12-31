package mx.mokai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun QuickActions(
    account: Account,
    section: String,
    onMovement: (Boolean, String) -> Unit,
    onSettle: () -> Unit,
    onStats: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (account.kind) {
            Kind.DEBT -> {
                ActionItem(
                    label = if (account.owedToMe) t("Cobro", "Collection") else t("Abono", "Payment"),
                    icon = Icons.Rounded.ArrowDownward,
                    primary = true,
                    onClick = { onMovement(true, "") }
                )
                ActionItem(
                    label = t("Cargo", "Charge"),
                    icon = Icons.Rounded.Add,
                    onClick = { onMovement(false, "") }
                )
                if (account.balance > 0L) {
                    ActionItem(
                        label = t("Liquidar", "Settle"),
                        icon = Icons.Rounded.CheckCircle,
                        onClick = onSettle
                    )
                }
            }

            Kind.SAVING -> {
                ActionItem(
                    label = t("Depositar", "Deposit"),
                    icon = Icons.Rounded.Add,
                    primary = true,
                    onClick = { onMovement(false, "") }
                )
                ActionItem(
                    label = t("Retirar", "Withdrawal"),
                    icon = Icons.Rounded.Remove,
                    enabled = account.balance > 0L,
                    onClick = { onMovement(true, "") }
                )
            }

            Kind.PROJECT -> {
                ActionItem(
                    label = t("Gasto", "Expense"),
                    icon = Icons.Rounded.Add,
                    primary = true,
                    onClick = { onMovement(false, section) }
                )
                ActionItem(
                    label = t("Estadísticas", "Statistics"),
                    icon = Icons.Rounded.BarChart,
                    onClick = onStats
                )
            }
        }
    }
}

@Composable
private fun ActionItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    primary: Boolean = false
) {
    val container = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val content = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    val labelColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    Column(
        modifier = Modifier
            .widthIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(container, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = labelColor
        )
    }
}
