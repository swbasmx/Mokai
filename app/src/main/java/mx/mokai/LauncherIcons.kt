package mx.mokai

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class LauncherIconOption(
    val key: String,
    val labelEs: String,
    val labelEn: String,
    val previewBg: Int,
    val previewFg: Int,
    val componentClass: String,
) {
    CLASSIC(
        key = "classic",
        labelEs = "Clásico",
        labelEn = "Classic",
        previewBg = R.drawable.mokai_classic_bg,
        previewFg = R.drawable.mokai_classic_fg,
        componentClass = "mx.mokai.LauncherClassic",
    ),
    FLOW(
        key = "flow",
        labelEs = "Flujo",
        labelEn = "Flow",
        previewBg = R.drawable.mokai_bg,
        previewFg = R.drawable.mokai_fg,
        componentClass = "mx.mokai.LauncherFlow",
    ),
    BALANCE(
        key = "balance",
        labelEs = "Balance",
        labelEn = "Balance",
        previewBg = R.drawable.mokai_balance_bg,
        previewFg = R.drawable.mokai_balance_fg,
        componentClass = "mx.mokai.LauncherBalance",
    ),
    GROWTH(
        key = "growth",
        labelEs = "Crecimiento",
        labelEn = "Growth",
        previewBg = R.drawable.mokai_growth_bg,
        previewFg = R.drawable.mokai_growth_fg,
        componentClass = "mx.mokai.LauncherGrowth",
    ),
    WALLET(
        key = "wallet",
        labelEs = "Cartera",
        labelEn = "Wallet",
        previewBg = R.drawable.mokai_wallet_bg,
        previewFg = R.drawable.mokai_wallet_fg,
        componentClass = "mx.mokai.LauncherWallet",
    ),
    SEED(
        key = "seed",
        labelEs = "Semilla",
        labelEn = "Seed",
        previewBg = R.drawable.mokai_seed_bg,
        previewFg = R.drawable.mokai_seed_fg,
        componentClass = "mx.mokai.LauncherSeed",
    );

    fun label(): String = t(labelEs, labelEn)

    companion object {
        val Default = FLOW
        fun fromKey(key: String?): LauncherIconOption = entries.firstOrNull { it.key == key } ?: Default
    }
}

private const val PREFS = "launcher_prefs"
private const val KEY_LAUNCHER_ICON = "launcher_icon"

fun currentLauncherIcon(context: Context): LauncherIconOption {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val stored = prefs.getString(KEY_LAUNCHER_ICON, null)
    if (stored != null) return LauncherIconOption.fromKey(stored)
    // For upgrades/default: detect enabled component; MainActivity default is Flow.
    val pm = context.packageManager
    val pkg = context.packageName
    for (option in LauncherIconOption.entries) {
        val state = pm.getComponentEnabledSetting(ComponentName(pkg, option.componentClass))
        if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return option
    }
    return LauncherIconOption.Default
}

fun applyLauncherIcon(context: Context, selected: LauncherIconOption) {
    val pm = context.packageManager
    val pkg = context.packageName
    val selectedComponent = ComponentName(pkg, selected.componentClass)
    // Enable new before disabling previous to avoid having no launcher.
    pm.setComponentEnabledSetting(
        selectedComponent,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP
    )
    for (option in LauncherIconOption.entries) {
        if (option == selected) continue
        val component = ComponentName(pkg, option.componentClass)
        val state = pm.getComponentEnabledSetting(component)
        // Disable only if enabled or default-enabled (LauncherFlow is enabled by default in manifest).
        val isDefaultFlow = option.componentClass == "mx.mokai.LauncherFlow"
        if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (isDefaultFlow && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        ) {
            pm.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_LAUNCHER_ICON, selected.key)
        .apply()
}

@Composable
fun LauncherIconSettings() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(currentLauncherIcon(context)) }
    val shape = RoundedCornerShape(16.dp)

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            text = t("Icono de la app", "App icon"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = t(
                "Elige el icono del lanzador. El cambio puede tardar unos segundos en aparecer.",
                "Choose the launcher icon. The change may take a few seconds to appear."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        val options = LauncherIconOption.entries.toList()
        // Show as rows of 3 for a compact preview.
        options.chunked(3).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { option ->
                    val isSelected = option == selected
                    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .border(if (isSelected) 2.dp else 1.dp, borderColor, shape)
                            .clickable(role = Role.RadioButton) {
                                selected = option
                                applyLauncherIcon(context, option)
                            },
                        shape = shape,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = option.previewBg),
                                    contentDescription = null,
                                    modifier = Modifier.matchParentSize()
                                )
                                Image(
                                    painter = painterResource(id = option.previewFg),
                                    contentDescription = option.label(),
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = option.label(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            RadioButton(selected = isSelected, onClick = null)
                        }
                    }
                }
                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
