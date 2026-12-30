package mx.mokai

import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import kotlinx.coroutines.*

@Composable
fun BackupSettings(book: Book, change: (Book) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Book?>(null) }
    var status by remember { mutableStateOf("") }
    val previous = remember { AtomicFile(File(context.filesDir, "previous.mokai")) }

    fun runTask(message: String, task: () -> Book?) {
        if (working) return
        working = true
        status = ""
        scope.launch {
            try {
                preview = withContext(Dispatchers.IO) { task() }
                status = message
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "No se pudo completar la operación. Revisa el archivo, los permisos y el espacio disponible. Tus cuentas no cambiaron."
            } finally { working = false }
        }
    }
    fun inspect(source: () -> InputStream) = runTask("") {
        source().buffered().use { input ->
            readArchive(input, context.filesDir) { bytes ->
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                require(opts.outMimeType == "image/jpeg" && opts.outWidth in 1..840 && opts.outHeight in 1..840)
            }
        }
    }
    val output = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) runTask("Copia guardada con todas tus cuentas y portadas.") {
            requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).buffered().use { exportArchive(book, it) }
            null
        }
    }
    val input = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) inspect { requireNotNull(context.contentResolver.openInputStream(uri)) }
    }
    ListItem(headlineContent = { Text("Copias de seguridad") },
        supportingContent = { Text("Guardar o restaurar tus cuentas y fotos") },
        leadingContent = { Icon(Icons.Rounded.Backup, null) },
        modifier = Modifier.clickable { open = true })
    ListItem(headlineContent = { Text("Vibrar al guardar") }, trailingContent = {
        Switch(book.haptics, { change(book.copy(haptics = it)) })
    })
    ListItem(headlineContent = { Text("Ocultar centavos si son cero") }, trailingContent = {
        Switch(book.compactMoney, { change(book.copy(compactMoney = it)) })
    })
    if (!open) return
    val candidate = preview
    fun close() {
        if (working) return
        if (candidate != null) {
            preview = null
            scope.launch(Dispatchers.IO) { candidate.accounts.filter { it.photo.isNotEmpty() }.forEach { File(it.photo).delete() } }
        } else open = false
        status = ""
    }
    AlertDialog(onDismissRequest = ::close,
        title = { Text(if (candidate != null) "¿Restaurar esta copia?" else "Copias de seguridad") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (candidate == null) {
                    Text("El archivo .mokai contiene datos financieros y fotos sin cifrar. Guárdalo en un lugar privado.")
                    Button({ output.launch("Mokai-${LocalDate.now()}.mokai") }, Modifier.fillMaxWidth()) { Text("Crear copia") }
                    OutlinedButton({ input.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) { Text("Abrir archivo") }
                    if (previous.baseFile.exists()) TextButton({ inspect { previous.openRead() } }) { Text("Recuperar estado anterior") }
                } else {
                    Text("${candidate.accounts.size} cuentas · ${candidate.accounts.sumOf { it.entries.size }} movimientos · ${candidate.accounts.count { it.photo.isNotEmpty() }} fotos")
                    Text("Se reemplazarán tus cuentas y ajustes. Mokai guardará el estado actual en este teléfono antes de continuar.")
                }
                if (status.isNotEmpty()) Text(status)
            }
        },
        confirmButton = {
            if (!working && candidate != null) TextButton({
                working = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val stream = previous.startWrite()
                            try {
                                exportArchive(book, stream)
                                previous.finishWrite(stream)
                            } catch (e: Throwable) { previous.failWrite(stream); throw e }
                        }
                        change(candidate)
                        preview = null
                        status = "Copia restaurada."
                    } catch (e: Exception) {
                        status = "No se pudo guardar la copia preventiva. Tus datos siguen intactos."
                    } finally { working = false }
                }
            }) { Text("Restaurar") }
        }, dismissButton = { TextButton(::close, enabled = !working) { Text(if (candidate == null) "Cerrar" else "Cancelar") } })
}
