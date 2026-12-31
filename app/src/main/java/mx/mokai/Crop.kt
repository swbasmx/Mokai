package mx.mokai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import coil.size.Scale
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.*

private const val MAX_ZOOM = 5f
private const val OUTPUT_WIDTH = 840

private fun Bitmap.frameExtent(ratio: Float): Offset {
    val relative = width.toFloat() / height / ratio
    return Offset(maxOf(1f, relative), maxOf(1f, 1f / relative))
}

// Position and image extent in units of the frame, independent of display density.
private data class Framing(val zoom: Float = 1f, val shift: Offset = Offset.Zero) {
    fun transform(base: Offset, scale: Float, pan: Offset = Offset.Zero, pivot: Offset = Offset.Zero): Framing {
        val next = (zoom * scale).coerceIn(1f, MAX_ZOOM)
        val moved = pivot + (shift - pivot) * (next / zoom) + pan
        val dx = (base.x * next - 1f) / 2f
        val dy = (base.y * next - 1f) / 2f
        return Framing(next, Offset(moved.x.coerceIn(-dx, dx), moved.y.coerceIn(-dy, dy)))
    }

    fun bounds(base: Offset, width: Float, height: Float): RectF {
        val half = base * (zoom / 2f)
        val center = shift + Offset(.5f, .5f)
        return RectF((center.x - half.x) * width, (center.y - half.y) * height,
            (center.x + half.x) * width, (center.y + half.y) * height)
    }
}

private suspend fun loadPhoto(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    // Coil samples before applying EXIF. FIT caps the long edge even for panoramas.
    val request = ImageRequest.Builder(context).data(uri)
        .size(1024, 1024).scale(Scale.FIT).precision(Precision.INEXACT)
        .allowHardware(false).memoryCachePolicy(CachePolicy.DISABLED)
        .diskCachePolicy(CachePolicy.DISABLED).build()
    val result = context.imageLoader.execute(request) as? SuccessResult
    (result?.drawable as? BitmapDrawable)?.bitmap
}

private fun writePhoto(file: File, photo: Bitmap, ratio: Float, bounds: RectF) {
    val output = Bitmap.createBitmap(OUTPUT_WIDTH, (OUTPUT_WIDTH / ratio).roundToInt(), Bitmap.Config.ARGB_8888)
    try {
        output.eraseColor(android.graphics.Color.BLACK)
        BitmapCanvas(output).drawBitmap(photo, null, bounds, Paint(Paint.FILTER_BITMAP_FLAG))
        file.outputStream().use { check(output.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
    } finally {
        output.recycle()
    }
}

@Composable
internal fun CropDialog(uri: Uri, ratio: Float, shape: Shape, onCancel: () -> Unit, onApply: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val applyPhoto by rememberUpdatedState(onApply)
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var framing by remember { mutableStateOf(Framing()) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(uri) {
        bitmap = try {
            loadPhoto(context, uri)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
        failed = bitmap == null
    }

    fun save(photo: Bitmap, base: Offset) {
        if (saving) return
        saving = true
        failed = false
        val bounds = framing.bounds(base, OUTPUT_WIDTH.toFloat(), (OUTPUT_WIDTH / ratio).roundToInt().toFloat())
        scope.launch {
            // Keep ownership across cancellation during the dispatcher handoff.
            var pending: File? = null
            try {
                val path = withContext(Dispatchers.IO) {
                    val target = File.createTempFile("cover_", ".jpg", context.filesDir)
                    pending = target
                    writePhoto(target, photo, ratio, bounds)
                    target.absolutePath
                }
                applyPhoto(path)
                pending = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } catch (_: OutOfMemoryError) {
                failed = true
            } finally {
                pending?.let { withContext(NonCancellable + Dispatchers.IO) { it.delete() } }
                saving = false
            }
        }
    }

    Dialog(onDismissRequest = { if (!saving) onCancel() }) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(t("Encuadrar foto", "Frame photo"), style = MaterialTheme.typography.titleLarge)
                val photo = bitmap
                if (photo == null && !failed) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                }
                if (photo != null) {
                    val base = photo.frameExtent(ratio)
                    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
                    val hint = t("Arrastra para mover y pellizca para ajustar el zoom.", "Drag to move and pinch to zoom.")
                    Text(hint, style = MaterialTheme.typography.bodyMedium)
                    fun move(label: String, x: Float, y: Float) = CustomAccessibilityAction(label) {
                        val next = framing.transform(base, 1f, Offset(x, y))
                        val changed = !saving && next != framing
                        if (changed) framing = next
                        changed
                    }
                    Canvas(Modifier.fillMaxWidth().aspectRatio(ratio).clip(shape).background(Color.Black)
                        .semantics {
                            contentDescription = t("Vista previa del recorte", "Crop preview")
                            customActions = listOf(
                                move(t("Mover a la izquierda", "Move left"), -.1f, 0f),
                                move(t("Mover a la derecha", "Move right"), .1f, 0f),
                                move(t("Mover arriba", "Move up"), 0f, -.1f),
                                move(t("Mover abajo", "Move down"), 0f, .1f)
                            )
                        }.pointerInput(base, saving) {
                            if (!saving) detectTransformGestures { center, pan, scale, _ ->
                                val delta = Offset(pan.x / size.width, pan.y / size.height)
                                val pivot = Offset(center.x / size.width - .5f, center.y / size.height - .5f)
                                framing = framing.transform(base, scale, delta, pivot)
                            }
                        }) {
                        val bounds = framing.bounds(base, size.width, size.height)
                        drawContext.canvas.nativeCanvas.drawBitmap(photo, null, bounds, paint)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Zoom ${(framing.zoom * 100).roundToInt()}%", Modifier.weight(1f))
                        TextButton(onClick = { framing = Framing() }, enabled = !saving) {
                            Text(t("Restablecer", "Reset"))
                        }
                    }
                    Slider(value = framing.zoom, valueRange = 1f..MAX_ZOOM, enabled = !saving,
                        onValueChange = { framing = framing.transform(base, it / framing.zoom) },
                        modifier = Modifier.semantics { contentDescription = t("Zoom de foto", "Photo zoom") })
                }
                if (failed) Text(
                    if (photo == null) t("No se pudo leer la imagen. Prueba con otra foto.", "Couldn't read the image. Try another photo.")
                    else t("No se pudo guardar la foto. Inténtalo de nuevo.", "Couldn't save the photo. Try again."),
                    color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onCancel, enabled = !saving) { Text(t("Cancelar", "Cancel")) }
                    if (photo != null) {
                        Button(enabled = !saving, onClick = { save(photo, photo.frameExtent(ratio)) }) {
                            Text(if (saving) t("Guardando…", "Saving…") else t("Aplicar", "Apply"))
                        }
                    }
                }
            }
        }
    }
}
