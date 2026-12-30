@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package mx.mokai

import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.*

private const val CUSTOM = 12
private const val YOU = 13
private const val MIN_CONTRAST = 4.5f
private val NAMES = listOf(
    "Esmeralda", "Océano", "Medianoche", "Lavanda", "Bosque", "Terracota",
    "Café", "Grafito", "Monocromo", "Rosa antiguo", "Turquesa", "Ámbar",
    "Personalizado", "Material You"
)
private val PALETTES = listOf(
    Color(0xFF00745D), Color(0xFF0B6E99), Color(0xFF283593), Color(0xFF7E57C2),
    Color(0xFF2E7D32), Color(0xFFB5562A), Color(0xFF6D4C41), Color(0xFF455A64),
    Color(0xFF212121), Color(0xFFB76E79), Color(0xFF00838F), Color(0xFFB26A00)
)
private val SIZES = listOf("Pequeña", "Normal", "Grande")
private val SHAPES = listOf("Redondeada", "Circular", "Rectangular")

private fun contrast(a: Color, b: Color): Float =
    (max(a.luminance(), b.luminance()) + .05f) / (min(a.luminance(), b.luminance()) + .05f)

private fun readable(color: Color, against: Color, min: Float = MIN_CONTRAST): Color {
    if (contrast(color, against) >= min) return color
    val target = if (contrast(Color.Black, against) > contrast(Color.White, against)) Color.Black else Color.White
    var low = 0f; var high = 1f
    repeat(14) {
        val mid = (low + high) / 2f
        if (contrast(lerp(color, target, mid), against) >= min) high = mid else low = mid
    }
    return lerp(color, target, high)
}

private fun tinted(base: ColorScheme, seed: Color, dark: Boolean, amoled: Boolean): ColorScheme {
    val pure = dark && amoled
    val ink = if (dark) Color.White else Color(0xFF070909)
    val onPrimary = if (dark) Color.Black else Color.White
    val primary = readable(seed.copy(alpha = 1f), onPrimary)
    val paper = if (dark) Color(0xFF111413) else Color(0xFFFBFDFA)
    val bg = if (pure) Color.Black else lerp(paper, primary, .035f)
    val container = if (pure) lerp(Color.Black, primary, .2f) else lerp(bg, primary, if (dark) .2f else .16f)
    val variant = if (pure) lerp(Color.Black, primary, .14f) else lerp(bg, primary, .12f)
    fun level(value: Float) = if (pure) Color.Black else lerp(bg, primary, value)
    return base.copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = container, onPrimaryContainer = ink,
        secondary = primary, onSecondary = onPrimary, secondaryContainer = container, onSecondaryContainer = ink,
        tertiary = primary, onTertiary = onPrimary, tertiaryContainer = container, onTertiaryContainer = ink,
        background = bg, onBackground = ink, surface = bg, onSurface = ink, surfaceDim = bg,
        onSurfaceVariant = readable(base.onSurfaceVariant, bg), surfaceTint = primary, surfaceVariant = variant,
        surfaceContainerLowest = level(.02f), surfaceContainerLow = level(.05f), surfaceContainer = level(.08f),
        surfaceContainerHigh = level(.11f), surfaceContainerHighest = level(.14f),
        outline = readable(base.outline, bg, 3f)
    )
}

@Composable
fun mokaiColors(book: Book, dark: Boolean, accent: Color?): ColorScheme {
    val context = LocalContext.current
    val palette = book.palette.coerceIn(0, YOU)
    val dynamic = accent == null && palette == YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dynamic) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) darkColorScheme() else lightColorScheme()
    val seed = accent ?: when {
        palette == CUSTOM -> Color(book.customColor)
        palette == YOU -> if (dynamic) base.primary else PALETTES[0]
        else -> PALETTES[palette]
    }
    return tinted(base, seed, dark, book.amoled)
}

@Composable
fun AppearanceSettings(book: Book, change: (Book) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val dark = when (book.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val canYou = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val stored = book.palette.coerceIn(0, YOU)
    val index = if (stored == YOU && !canYou) 0 else stored
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = true }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Color y portada", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text("${NAMES[index]} · ${SIZES[book.coverSize.coerceIn(0, 2)]} · ${SHAPES[book.coverShape.coerceIn(0, 2)]}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) AppearanceSheet(book, dark, canYou, change) { open = false }
}

@Composable
private fun AppearanceSheet(book: Book, dark: Boolean, canYou: Boolean, change: (Book) -> Unit, dismiss: () -> Unit) {
    val context = LocalContext.current
    val dynamic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
    val previews = remember(dark, book.amoled, book.customColor, dynamic?.primary) {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        val you = dynamic?.let { tinted(it, it.primary, dark, book.amoled) }
        List(NAMES.size) { i ->
            when {
                i == YOU -> you ?: tinted(base, PALETTES[0], dark, book.amoled)
                i == CUSTOM -> tinted(base, Color(book.customColor), dark, book.amoled)
                else -> tinted(base, PALETTES[i], dark, book.amoled)
            }
        }
    }
    val stored = book.palette.coerceIn(0, YOU)
    val index = if (stored == YOU && !canYou) 0 else stored
    val defaults = remember { Book() }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Apariencia", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = {
                    change(book.copy(palette = defaults.palette, customColor = defaults.customColor,
                        amoled = defaults.amoled, coverSize = defaults.coverSize, coverShape = defaults.coverShape))
                }) { Text("Restablecer") }
            }
            ThemePreview(previews[index])
            SectionLabel("Paleta de color")
            (0..(if (canYou) YOU else CUSTOM)).toList().chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { i ->
                        PaletteTile(NAMES[i], previews[i], index == i, Modifier.weight(1f)) { change(book.copy(palette = i)) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
            }
            if (index == CUSTOM) RgbPicker(book, change)
            ToggleRow("Negro puro", "Usa fondo negro puro en el modo oscuro.", book.amoled) { change(book.copy(amoled = it)) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SectionLabel("Tamaño y forma de portada")
            ChoiceRow(SIZES, book.coverSize.coerceIn(0, 2)) { change(book.copy(coverSize = it)) }
            Spacer(Modifier.height(6.dp))
            ChoiceRow(SHAPES, book.coverShape.coerceIn(0, 2)) { change(book.copy(coverShape = it)) }
        }
    }
}
@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
}

@Composable
private fun ThemePreview(scheme: ColorScheme) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = scheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Vista previa", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Text("Así se verá Mokai", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(30.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(scheme.onPrimaryContainer))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.clip(RoundedCornerShape(50)).background(scheme.primary).padding(horizontal = 10.dp, vertical = 7.dp)) {
                Text("Botón", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.onPrimary)
            }
        }
    }
}

@Composable
private fun Swatch(scheme: ColorScheme) {
    val shape = RoundedCornerShape(4.dp)
    Row(Modifier.size(width = 22.dp, height = 16.dp).clip(shape).border(.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
        Box(Modifier.weight(1f).fillMaxHeight().background(scheme.background))
        Box(Modifier.weight(1f).fillMaxHeight().background(scheme.primary))
        Box(Modifier.weight(1f).fillMaxHeight().background(scheme.primaryContainer))
    }
}

@Composable
private fun PaletteTile(label: String, scheme: ColorScheme, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.clip(shape).background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
        .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 7.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Swatch(scheme)
        Spacer(Modifier.width(5.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) {
            Spacer(Modifier.width(3.dp))
            Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun RgbPicker(book: Book, change: (Book) -> Unit) {
    val opaque = book.customColor or (0xFF shl 24)
    val r = (opaque shr 16) and 0xFF
    val g = (opaque shr 8) and 0xFF
    val b = opaque and 0xFF
    val update: (Int, Int, Int) -> Unit = { nr, ng, nb ->
        change(book.copy(customColor = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(opaque)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text("Personalizado · ${String.format(Locale.ROOT, "#%06X", opaque and 0xFFFFFF)}", style = MaterialTheme.typography.labelMedium)
    }
    ChannelRow("R", r) { update(it, g, b) }
    ChannelRow("G", g) { update(r, it, b) }
    ChannelRow("B", b) { update(r, g, it) }
}

@Composable
private fun ChannelRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(14.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Slider(value = value.toFloat(), onValueChange = { onChange(it.roundToInt()) }, valueRange = 0f..255f,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        Text(value.toString(), Modifier.width(26.dp), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
    }
}

@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, label ->
            FilterChip(selected = selected == i, onClick = { onSelect(i) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) })
        }
    }
}

@Composable
private fun ToggleRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
