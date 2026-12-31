package mx.mokai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun pickError() = t("No se pudo abrir el selector de fotos.", "Couldn't open the photo picker.")

// Conservar los 6 primeros índices; los nuevos colores se agregan al final.
private val CoverColors = listOf(
    Color(0xFF3876F0), Color(0xFF11A579), Color(0xFFEA8B1E), Color(0xFFE84371),
    Color(0xFF8459EE), Color(0xFF12A3BA), Color(0xFFE53935), Color(0xFFFDD835),
    Color(0xFFFB8C00), Color(0xFF8E24AA), Color(0xFF00ACC1), Color(0xFF7CB342),
    Color(0xFF5C6BC0), Color(0xFFD81B60), Color(0xFF00897B), Color(0xFF6D4C41),
    Color(0xFF546E7A), Color(0xFF212121)
)

private fun coverColorNames() = listOf(
    t("Azul", "Blue"), t("Verde", "Green"), t("Ámbar", "Amber"), t("Rosa", "Pink"),
    t("Violeta", "Violet"), t("Turquesa", "Turquoise"), t("Rojo", "Red"), t("Amarillo", "Yellow"),
    t("Naranja", "Orange"), t("Magenta", "Magenta"), t("Cian", "Cyan"), t("Lima", "Lime"),
    t("Índigo", "Indigo"), t("Fucsia", "Fuchsia"), t("Jade", "Jade"), t("Café", "Coffee"),
    t("Acero", "Slate"), t("Grafito", "Graphite")
)

// Mantener orden/índices existentes; nuevos iconos se agregan al final.
private val CoverIcons = listOf(
    Icons.Rounded.CreditCard,
    Icons.Rounded.TrendingUp,
    Icons.Rounded.Savings,
    Icons.Rounded.AccountBalanceWallet,
    Icons.Rounded.AccountBalance,
    Icons.Rounded.Payments,
    Icons.Rounded.ShoppingCart,
    Icons.Rounded.Home,
    Icons.Rounded.DirectionsCar,
    Icons.Rounded.Flight,
    Icons.Rounded.School,
    Icons.Rounded.Favorite,
    Icons.Rounded.Agriculture,
    Icons.Rounded.Yard,
    Icons.Rounded.Pets,
    Icons.Rounded.Handyman,
    Icons.Rounded.Build,
    Icons.Rounded.Construction,
    Icons.Rounded.LocalShipping,
    Icons.Rounded.Restaurant,
    Icons.Rounded.BakeryDining
)

private fun coverIconNames() = listOf(
    t("Tarjeta", "Card"), t("Crecimiento", "Growth"), t("Ahorro", "Savings"), t("Cartera", "Wallet"),
    t("Banco", "Bank"), t("Pagos", "Payments"), t("Compras", "Shopping"), t("Hogar", "Home"),
    t("Auto", "Car"), t("Viajes", "Travel"), t("Escuela", "School"), t("Favorito", "Favorite"),
    t("Agricultura", "Agriculture"), t("Cultivo", "Crops"), t("Animales", "Pets"), t("Herramientas", "Tools"),
    t("Reparación", "Repair"), t("Construcción", "Construction"), t("Camión", "Truck"), t("Comida", "Food"),
    t("Panadería", "Bakery")
)

private const val WIDE_RATIO = 1.45f

private fun coverColor(index: Int): Color = CoverColors.getOrElse(index) { CoverColors[0] }

private fun coverColor(account: Account): Color =
    account.customCover?.let { Color(it) } ?: coverColor(account.color)

@Composable
private fun tonalCover(base: Color): Pair<Color, Color> {
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val intensity = LocalBook.current.intensity.coerceIn(0, 3)
    val mix = when (intensity) {
        0 -> if (dark) 0.20f else 0.12f
        1 -> if (dark) 0.42f else 0.30f
        2 -> if (dark) 0.62f else 0.50f
        else -> 1f
    }
    val container = lerp(surface, base, mix)
    val tint = when (intensity) {
        0 -> if (dark) lerp(base, Color.White, 0.40f) else lerp(base, Color.Black, 0.25f)
        1 -> if (dark) lerp(base, Color.White, 0.25f) else lerp(base, Color.Black, 0.12f)
        2 -> if (dark) lerp(base, Color.White, 0.12f) else lerp(base, Color.Black, 0.05f)
        else -> if (contrast(Color.White, container) >= contrast(Color.Black, container)) Color.White else Color.Black
    }
    return container to readable(tint, container)
}

@Composable
private fun coverShape(): RoundedCornerShape = when (LocalBook.current.coverShape) {
    1 -> RoundedCornerShape(percent = 50)
    2 -> RoundedCornerShape(percent = 18)
    else -> RoundedCornerShape(percent = 24)
}

@Composable
fun Cover(account: Account, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val base = coverColor(account)
    val (container, tint) = tonalCover(base)
    val shape = coverShape()
    val file = remember(account.photo) { account.photo.takeIf { it.isNotBlank() }?.let { File(it) } }
    var photoOk by remember(account.photo) { mutableStateOf(file != null) }

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        val side = minOf(maxWidth, maxHeight)
        Icon(
            imageVector = CoverIcons.getOrElse(account.icon) { CoverIcons[account.kind.ordinal] },
            contentDescription = if (photoOk) null else account.name,
            tint = tint,
            modifier = Modifier.size(side * 0.52f)
        )
        if (photoOk && file != null) {
            val pixels = maxOf(constraints.maxWidth, constraints.maxHeight).coerceIn(1, 840)
            val request = remember(context, file, pixels) {
                ImageRequest.Builder(context).data(file).size(pixels, pixels)
                    .scale(Scale.FIT).crossfade(true).build()
            }
            AsyncImage(
                model = request,
                contentDescription = account.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { photoOk = false }
            )
        }
    }
}

@Composable
fun DetailCover(account: Account, progress: Float? = null, progressLabel: String? = null) {
    val book = LocalBook.current
    val motion = LocalCoverMotion.current
    val origin = remember(account.id) { motion.origin?.takeIf { it.first == account.id }?.second }
    val arrival = remember(account.id) { Animatable(if (origin == null) 1f else 0f) }
    var center by remember(account.id) { mutableStateOf<Offset?>(null) }
    LaunchedEffect(account.id) {
        motion.origin = null
        if (origin != null) arrival.animateTo(1f, tween(230))
    }
    val side = when (book.coverSize) {
        0 -> 118.dp
        2 -> 186.dp
        else -> when (book.density) {
            0 -> 118.dp
            2 -> 170.dp
            else -> 150.dp
        }
    }
    val outerModifier = if (book.coverShape == 2) {
        Modifier.width(side * WIDE_RATIO).height(side)
    } else {
        Modifier.size(side)
    }
    var open by remember { mutableStateOf(false) }
    val description = if (progressLabel != null) {
        t(
            "Ampliar foto de ${account.name} · $progressLabel",
            "Enlarge photo of ${account.name} · $progressLabel"
        )
    } else {
        t("Ampliar foto de ${account.name}", "Enlarge photo of ${account.name}")
    }

    Box(
        modifier = outerModifier
            .onGloballyPositioned { coordinates ->
                if (origin != null && center == null) center = coordinates.positionInRoot() +
                    Offset(coordinates.size.width / 2f, coordinates.size.height / 2f)
            }
            .graphicsLayer {
                val target = center
                val distance = 1f - arrival.value
                if (target != null && origin != null && size.width > 0f && size.height > 0f) {
                    translationX = (origin.center.x - target.x) * distance
                    translationY = (origin.center.y - target.y) * distance
                    scaleX = 1f + (origin.width / size.width - 1f) * distance
                    scaleY = 1f + (origin.height / size.height - 1f) * distance
                }
            }
            .semantics { contentDescription = description }
            .clickable { open = true },
        contentAlignment = Alignment.Center
    ) {
        if (progress == null) {
            Cover(account = account, modifier = Modifier.fillMaxSize())
        } else {
            val animated by animateFloatAsState(
                progress.coerceIn(0f, 1f),
                tween(350),
                label = "coverProgress"
            )
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            val activeColor = MaterialTheme.colorScheme.primary
            ComposeCanvas(modifier = Modifier.matchParentSize()) {
                val stroke = 5.dp.toPx()
                val inset = stroke / 2f
                val left = inset
                val top = inset
                val right = size.width - inset
                val bottom = size.height - inset
                val rectWidth = right - left
                val rectHeight = bottom - top
                val minSide = minOf(size.width, size.height)
                val radius = when (book.coverShape) {
                    1 -> minOf(rectWidth, rectHeight) / 2f
                    0 -> minSide * 0.28f
                    else -> minSide * 0.23f
                }.coerceAtMost(minOf(rectWidth, rectHeight) / 2f)
                val corner = CornerRadius(radius)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, top),
                    size = Size(rectWidth, rectHeight),
                    cornerRadius = corner,
                    style = Stroke(width = stroke)
                )
                if (animated > 0f) {
                    val path = Path().apply {
                        addRoundRect(RoundRect(Rect(left, top, right, bottom), corner))
                    }
                    val measure = PathMeasure()
                    measure.setPath(path, false)
                    val partial = Path()
                    measure.getSegment(0f, measure.length * animated, partial, true)
                    drawPath(
                        path = partial,
                        color = activeColor,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Cover(
                account = account,
                modifier = Modifier.fillMaxSize().padding(9.dp)
            )
            if (progressLabel != null) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
    if (open) {
        Dialog(onDismissRequest = { open = false }) {
            val dialogModifier = if (LocalBook.current.coverShape == 2) {
                Modifier.fillMaxWidth().aspectRatio(WIDE_RATIO)
            } else {
                Modifier.fillMaxWidth().aspectRatio(1f)
            }
            Cover(
                account = account,
                modifier = dialogModifier.clickable { open = false }
            )
        }
    }
}

@Composable
fun CoverEditor(account: Account, change: (Account) -> Unit) {
    val ratio = if (LocalBook.current.coverShape == 2) WIDE_RATIO else 1f
    var source by remember(account.id, account.photo) { mutableStateOf<Uri?>(null) }
    var error by remember(account.id) { mutableStateOf<String?>(null) }
    var showOptions by remember(account.id) { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) source = uri
    }
    source?.let { uri ->
        key(account.id, account.photo, uri, ratio) {
            CropDialog(uri, ratio, coverShape(), onCancel = { source = null }) { path ->
                change(account.copy(photo = path))
                source = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Cover(account, Modifier.width(96.dp).aspectRatio(ratio))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        error = null
                        try {
                            picker.launch("image/*")
                        } catch (_: Exception) {
                            error = pickError()
                        }
                    }
                ) {
                    Text(if (account.photo.isBlank()) t("Elegir foto", "Choose photo") else t("Cambiar foto", "Change photo"))
                }
                if (account.photo.isNotBlank()) {
                    OutlinedButton(onClick = {
                        error = null
                        source = Uri.fromFile(File(account.photo))
                    }) { Text(t("Reencuadrar", "Reframe")) }
                    TextButton(onClick = { change(account.copy(photo = "")) }) {
                        Text(t("Quitar foto", "Remove photo"))
                    }
                }
                Text(
                    text = if (account.photo.isBlank()) t("O elige un icono", "Or pick an icon")
                    else t("Foto privada de la app", "Private app photo"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        error?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        val hide = t("Ocultar iconos y colores", "Hide icons & colors")
        val show = t("Mostrar iconos y colores", "Show icons & colors")
        TextButton(
            onClick = { showOptions = !showOptions },
            modifier = Modifier.semantics { contentDescription = if (showOptions) hide else show }
        ) {
            Icon(
                imageVector = if (showOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null
            )
            Spacer(Modifier.width(4.dp))
            Text(if (showOptions) hide else t("Iconos y colores", "Icons & colors"))
        }

        AnimatedVisibility(visible = showOptions) {
            val iconNames = coverIconNames()
            val colorNames = coverColorNames()
            val tintFactor = when (LocalBook.current.intensity.coerceIn(0, 3)) {
                0 -> .04f; 1 -> .10f; 2 -> .18f; else -> .26f
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("Icono", "Icon"), style = MaterialTheme.typography.titleSmall)
                CoverIcons.chunked(6).forEachIndexed { rowIndex, rowIcons ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        rowIcons.forEachIndexed { column, icon ->
                            val index = rowIndex * 6 + column
                            val selected = account.icon == index
                            val selectedCover = if (selected) tonalCover(coverColor(account)) else null
                            val background = selectedCover?.first
                                ?: lerp(MaterialTheme.colorScheme.surfaceVariant, coverColor(account), tintFactor)
                            val foreground = selectedCover?.second
                                ?: readable(MaterialTheme.colorScheme.onSurfaceVariant, background)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(background)
                                    .semantics { contentDescription = iconNames[index] }
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { change(account.copy(icon = index)) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = icon, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }

                Text(t("Color", "Color"), style = MaterialTheme.typography.titleSmall)
                CoverColors.chunked(6).forEachIndexed { rowIndex, row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEachIndexed { column, swatch ->
                            val index = rowIndex * 6 + column
                            val selected = account.customCover == null && account.color == index
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = colorNames[index] }
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { change(account.copy(color = index, customCover = null)) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .then(
                                            if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        )
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            }
                        }
                    }
                }
                val custom = account.customCover
                val customLabel = t("Personalizado", "Custom")
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .semantics { contentDescription = customLabel }
                            .selectable(
                                selected = custom != null,
                                role = Role.RadioButton,
                                onClick = {
                                    change(account.copy(
                                        customCover = custom ?: coverColor(account).toArgb()
                                    ))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .then(if (custom != null) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clip(CircleShape)
                                .background(if (custom != null) Color(custom) else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (custom == null) Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(customLabel, style = MaterialTheme.typography.labelMedium)
                }
                if (custom != null) {
                    RgbPicker(t("Color personalizado", "Custom color"), custom) {
                        change(account.copy(customCover = it))
                    }
                }
            }
        }
    }
}

@Composable
fun coverAccent(account: Account): Color {
    val fallback = remember(account.color, account.customCover) { coverColor(account) }
    val photoPath = remember(account.photo) { account.photo.takeIf { it.isNotBlank() } }
    val appContext = LocalContext.current.applicationContext
    var accent by remember(photoPath) { mutableStateOf<Color?>(null) }
    LaunchedEffect(photoPath) {
        if (photoPath == null) return@LaunchedEffect
        accent = withContext<Color?>(Dispatchers.IO) {
            try {
                val file = File(photoPath)
                val request = ImageRequest.Builder(appContext)
                    .data(file)
                    .size(64, 64)
                    .scale(Scale.FIT)
                    .allowHardware(false)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build()
                val drawable = (appContext.imageLoader.execute(request) as? SuccessResult)?.drawable
                    ?: return@withContext null
                val bitmap = drawable.toSoftwareBitmap()
                val palette = Palette.from(bitmap).generate()
                val swatch = palette.vibrantSwatch
                    ?: palette.lightVibrantSwatch
                    ?: palette.darkVibrantSwatch
                    ?: palette.dominantSwatch
                    ?: palette.mutedSwatch
                    ?: palette.lightMutedSwatch
                    ?: palette.darkMutedSwatch
                swatch?.let { Color(it.rgb) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                null
            }
        }
    }
    return accent ?: fallback
}

private fun Drawable.toSoftwareBitmap(): Bitmap {
    if (this is BitmapDrawable) {
        val current = bitmap
        if (current != null && !current.isRecycled) return current
    }
    val w = intrinsicWidth.coerceAtLeast(1)
    val h = intrinsicHeight.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, w, h)
    draw(canvas)
    return bitmap
}
