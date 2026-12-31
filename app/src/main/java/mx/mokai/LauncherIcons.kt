package mx.mokai

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
    var expanded by remember { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(16.dp)
    val headerState = if (expanded) t("Expandido", "Expanded") else t("Contraído", "Collapsed")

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

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .semantics { stateDescription = headerState }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = selected.previewBg),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                        Image(
                            painter = painterResource(id = selected.previewFg),
                            contentDescription = selected.label(),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = t("Icono del lanzador", "Launcher icon"),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = selected.label(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) t("Contraer", "Collapse") else t("Expandir", "Expand"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                        applyError?.let { message ->
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        LauncherIconOption.entries.forEach { option ->
                            val isSelected = option == selected
                            val optionShape = RoundedCornerShape(12.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(optionShape)
                                    .clickable(role = Role.RadioButton) {
                                        if (option == selected) {
                                            expanded = false
                                            applyError = null
                                            return@clickable
                                        }
                                        runCatching { applyLauncherIcon(context, option) }
                                            .onSuccess {
                                                selected = option
                                                applyError = null
                                                expanded = false
                                            }
                                            .onFailure {
                                                applyError = t(
                                                    "No se pudo cambiar el icono. Intenta de nuevo.",
                                                    "Couldn't change the icon. Try again."
                                                )
                                            }
                                    }
                                    .semantics { stateDescription = if (isSelected) t("Seleccionado", "Selected") else t("No seleccionado", "Not selected") }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = option.previewBg),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Image(
                                        painter = painterResource(id = option.previewFg),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = option.label(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
