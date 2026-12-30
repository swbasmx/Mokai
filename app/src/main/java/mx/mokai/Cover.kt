package mx.mokai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_PHOTO = 840
private const val READ_ERROR = "No se pudo leer la imagen. Prueba con otra foto."
private const val SAVE_ERROR = "No se pudo guardar la foto. Inténtalo de nuevo."
private const val PICK_ERROR = "No se pudo abrir el selector de fotos."

private val CoverColors = listOf(
    Color(0xFF3F6FD8),
    Color(0xFF1F9D7A),
    Color(0xFFD9822B),
    Color(0xFFD6456B),
    Color(0xFF7C5CDB),
    Color(0xFF1F8FA3)
)

private val CoverColorNames = listOf("Azul", "Verde", "Ámbar", "Rosa", "Violeta", "Turquesa")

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

private val CoverIconNames = listOf(
    "Tarjeta", "Crecimiento", "Ahorro", "Cartera", "Banco", "Pagos",
    "Compras", "Hogar", "Auto", "Viajes", "Escuela", "Favorito",
    "Agricultura", "Cultivo", "Animales", "Herramientas", "Reparación",
    "Construcción", "Camión", "Comida", "Panadería"
)

private class CoverException(message: String, cause: Throwable? = null) : Exception(message, cause)

private fun coverColor(index: Int): Color = CoverColors.getOrElse(index) { CoverColors[0] }

@Composable
private fun tonalCover(base: Color): Pair<Color, Color> {
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val container = lerp(surface, base, if (dark) 0.30f else 0.16f)
    val tint = if (dark) lerp(base, Color.White, 0.35f) else lerp(base, Color.Black, 0.20f)
    return container to tint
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
    val base = coverColor(account.color)
    val (container, tint) = tonalCover(base)
    val shape = coverShape()
    val file = remember(account.photo) { account.photo.takeIf { it.isNotBlank() }?.let { File(it) } }
    var photoOk by remember(account.photo) { mutableStateOf(file?.exists() == true) }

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
            val request = remember(file) {
                ImageRequest.Builder(context).data(file).crossfade(true).build()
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
fun DetailCover(account: Account) {
    val size = when (LocalBook.current.coverSize) {
        0 -> 130.dp
        2 -> 222.dp
        else -> 184.dp
    }
    var open by remember { mutableStateOf(false) }
    val shapeModifier = if (LocalBook.current.coverShape == 2) {
        Modifier.width(size * 1.45f).aspectRatio(1.45f)
    } else {
        Modifier.size(size)
    }
    Cover(
        account = account,
        modifier = shapeModifier
            .semantics { contentDescription = "Ampliar foto de ${account.name}" }
            .clickable { open = true }
    )
    if (open) {
        Dialog(onDismissRequest = { open = false }) {
            val dialogModifier = if (LocalBook.current.coverShape == 2) {
                Modifier.fillMaxWidth().aspectRatio(1.45f)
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
    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val latestAccount by rememberUpdatedState(account)
    val latestChange by rememberUpdatedState(change)
    var busy by remember(account.id) { mutableStateOf(false) }
    var error by remember(account.id) { mutableStateOf<String?>(null) }
    var showOptions by remember(account.id) { mutableStateOf(false) }

    fun pickPhoto(uri: Uri) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val targetId = latestAccount.id
                val saved = persistCover(appContext, uri)
                if (latestAccount.id != targetId) {
                    withContext(Dispatchers.IO) { deleteManagedPhoto(appContext, saved) }
                    return@launch
                }
                latestChange(latestAccount.copy(photo = saved))
            } catch (e: CancellationException) {
                throw e
            } catch (e: CoverException) {
                error = e.message ?: READ_ERROR
            } catch (e: Exception) {
                error = SAVE_ERROR
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pickPhoto(uri)
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Cover(account, Modifier.size(96.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        error = null
                        try {
                            picker.launch("image/*")
                        } catch (_: Exception) {
                            error = PICK_ERROR
                        }
                    },
                    enabled = !busy
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Guardando…")
                    } else {
                        Text(if (account.photo.isBlank()) "Elegir foto" else "Cambiar foto")
                    }
                }
                if (account.photo.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val current = latestAccount
                            if (!busy && current.photo.isNotBlank()) {
                                error = null
                                latestChange(current.copy(photo = ""))
                            }
                        },
                        enabled = !busy
                    ) { Text("Quitar foto") }
                }
                Text(
                    text = if (account.photo.isBlank()) "O elige un icono" else "Foto privada de la app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        error?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        TextButton(
            onClick = { showOptions = !showOptions },
            modifier = Modifier.semantics { contentDescription = if (showOptions) "Ocultar iconos y colores" else "Mostrar iconos y colores" }
        ) {
            Icon(
                imageVector = if (showOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null
            )
            Spacer(Modifier.width(4.dp))
            Text(if (showOptions) "Ocultar iconos y colores" else "Iconos y colores")
        }

        AnimatedVisibility(visible = showOptions) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Icono", style = MaterialTheme.typography.titleSmall)
                CoverIcons.chunked(6).forEachIndexed { rowIndex, rowIcons ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        rowIcons.forEachIndexed { column, icon ->
                            val index = rowIndex * 6 + column
                            val selected = account.icon == index
                            val (background, foreground) = if (selected) {
                                tonalCover(coverColor(account.color))
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) to
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(background)
                                    .semantics { contentDescription = CoverIconNames[index] }
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { latestChange(latestAccount.copy(icon = index)) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = icon, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }

                Text("Color", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    CoverColors.forEachIndexed { index, swatch ->
                        val selected = account.color == index
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = CoverColorNames[index] }
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { latestChange(latestAccount.copy(color = index)) }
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
        }
    }
}

@Composable
fun coverAccent(account: Account): Color {
    val fallback = remember(account.color) { coverColor(account.color) }
    val photoPath = remember(account.photo) { account.photo.takeIf { it.isNotBlank() } }
    val appContext = LocalContext.current.applicationContext
    var accent by remember(photoPath) { mutableStateOf<Color?>(null) }
    LaunchedEffect(photoPath) {
        if (photoPath == null) return@LaunchedEffect
        accent = withContext<Color?>(Dispatchers.IO) {
            try {
                val file = File(photoPath)
                if (!file.exists()) return@withContext null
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
                val swatch = palette.dominantSwatch
                    ?: palette.vibrantSwatch
                    ?: palette.mutedSwatch
                    ?: palette.lightVibrantSwatch
                    ?: palette.darkVibrantSwatch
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

private suspend fun persistCover(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val request = ImageRequest.Builder(context)
        .data(uri)
        .size(MAX_PHOTO, MAX_PHOTO)
        .scale(Scale.FIT)
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .diskCachePolicy(CachePolicy.DISABLED)
        .build()
    val decoded: Bitmap = try {
        val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
            ?: throw CoverException(READ_ERROR)
        drawable.toSoftwareBitmap()
    } catch (e: CancellationException) {
        throw e
    } catch (e: CoverException) {
        throw e
    } catch (e: Exception) {
        throw CoverException(READ_ERROR, e)
    } catch (e: OutOfMemoryError) {
        throw CoverException(READ_ERROR, e)
    }

    val out: Bitmap = try {
        if (maxOf(decoded.width, decoded.height) > MAX_PHOTO) decoded.scaledToFit(MAX_PHOTO) else decoded
    } catch (e: OutOfMemoryError) {
        throw CoverException(READ_ERROR, e)
    }

    val target = File(context.filesDir, "cover_${UUID.randomUUID()}.jpg")
    try {
        val ok = FileOutputStream(target).use { stream ->
            out.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        }
        if (!ok) throw IOException("JPEG encode failed")
        target.absolutePath
    } catch (e: CancellationException) {
        target.delete()
        throw e
    } catch (e: Exception) {
        target.delete()
        throw CoverException(SAVE_ERROR, e)
    } catch (e: OutOfMemoryError) {
        target.delete()
        throw CoverException(SAVE_ERROR, e)
    } finally {
        if (out !== decoded) out.recycle()
    }
}

private fun Bitmap.scaledToFit(maxSide: Int): Bitmap {
    val longest = maxOf(width, height)
    if (longest <= maxSide) return this
    val ratio = maxSide.toFloat() / longest
    val w = (width * ratio).roundToInt().coerceAtLeast(1)
    val h = (height * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(this, w, h, true)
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

private fun deleteManagedPhoto(context: Context, path: String) {
    if (path.isBlank()) return
    try {
        val root = context.filesDir.canonicalFile
        val file = File(path).canonicalFile
        if (file.parentFile == root &&
            file.name.startsWith("cover_") &&
            file.extension.equals("jpg", ignoreCase = true)
        ) {
            file.delete()
        }
    } catch (_: Exception) {
    }
}
