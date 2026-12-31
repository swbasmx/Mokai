package mx.mokai

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*

@Composable
fun BackupSettings(book: Book, change: (Book) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("backups", Context.MODE_PRIVATE) }
    var open by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Book?>(null) }
    var status by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }
    var encrypt by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var unlock by remember { mutableStateOf("") }
    var lastBackup by remember { mutableStateOf(prefs.getString("last_backup", null)) }
    val previous = remember { AtomicFile(File(context.filesDir, "previous.mokai")) }
    val migration = remember { AtomicFile(File(context.filesDir, "pre-1.2.mokai")) }

    val lastBackupLabel = lastBackup?.let { t("Último respaldo: $it", "Last backup: $it") }
        ?: t("Aún no has guardado una copia.", "No backup saved yet.")
    val daysSince = remember(lastBackup) {
        lastBackup?.let { runCatching { ChronoUnit.DAYS.between(LocalDate.parse(it), LocalDate.now()) }.getOrNull() }
    }
    val reminder = daysSince == null || daysSince >= 30
    val reminderText = t("Recuerda guardar una copia reciente en un lugar privado.", "Remember to keep a recent backup in a private place.")

    fun runTask(message: String, onSuccess: () -> Unit = {}, task: () -> Book?) {
        if (working) return
        working = true
        status = ""
        formError = ""
        scope.launch {
            try {
                preview = withContext(Dispatchers.IO) { task() }
                status = message
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupPasswordException) {
                status = t("Contraseña incorrecta o archivo alterado. Tus cuentas no cambiaron.", "Wrong password or altered file. Your accounts were not changed.")
            } catch (e: Exception) {
                status = t("No se pudo completar la operación. Revisa el archivo, los permisos y el espacio disponible. Tus cuentas no cambiaron.", "Could not complete the operation. Check the file, permissions and available space. Your accounts were not changed.")
            } finally { working = false }
        }
    }
    fun inspect(source: () -> InputStream, pass: String? = null, onSuccess: () -> Unit = {}) = runTask("", onSuccess) {
        source().buffered().use { input ->
            val data = if (pass != null) openEncryptedArchive(input, pass.toCharArray()) else input
            data.use { stream ->
                readArchive(stream, context.filesDir) { bytes ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    require(opts.outMimeType == "image/jpeg" && opts.outWidth in 1..840 && opts.outHeight in 1..840)
                }
            }
        }
    }
    val output = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            val pass = if (encrypt) password else null
            val encrypted = encrypt
            runTask(
                if (encrypted) t("Copia cifrada guardada con todas tus cuentas y portadas.", "Encrypted backup saved with all your accounts and covers.")
                else t("Copia guardada con todas tus cuentas y portadas.", "Backup saved with all your accounts and covers."),
                onSuccess = {
                    val today = LocalDate.now().toString()
                    prefs.edit().putString("last_backup", today).apply()
                    lastBackup = today
                    password = ""
                    confirm = ""
                    encrypt = false
                }
            ) {
                requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).buffered().use { out ->
                    if (pass != null) exportEncryptedArchive(book, out, pass.toCharArray())
                    else exportArchive(book, out)
                }
                null
            }
        }
    }
    val input = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val encrypted = withContext(Dispatchers.IO) {
                    runCatching {
                        requireNotNull(context.contentResolver.openInputStream(uri)).buffered().use { isEncryptedBackup(it) }
                    }.getOrDefault(false)
                }
                if (encrypted) {
                    pendingUri = uri
                    unlock = ""
                    formError = ""
                    status = ""
                } else {
                    pendingUri = null
                    inspect({ requireNotNull(context.contentResolver.openInputStream(uri)) })
                }
            }
        }
    }
    ListItem(headlineContent = { Text(t("Copias de seguridad", "Backups")) },
        supportingContent = {
            Column {
                Text(t("Guardar o restaurar tus cuentas y fotos", "Save or restore your accounts and photos"))
                Text(lastBackupLabel)
                if (reminder) Text(reminderText)
            }
        },
        leadingContent = { Icon(Icons.Rounded.Backup, null) },
        modifier = Modifier.clickable { open = true })
    ListItem(headlineContent = { Text(t("Vibrar al guardar", "Vibrate on save")) }, trailingContent = {
        Switch(book.haptics, { change(book.copy(haptics = it)) })
    })
    ListItem(headlineContent = { Text(t("Ocultar centavos si son cero", "Hide cents when zero")) }, trailingContent = {
        Switch(book.compactMoney, { change(book.copy(compactMoney = it)) })
    })
    if (!open) return
    val candidate = preview
    fun close() {
        if (working) return
        if (candidate != null) {
            preview = null
            scope.launch(Dispatchers.IO) {
                (candidate.accounts + candidate.trash.map { it.data }).filter { it.photo.isNotEmpty() }.forEach { File(it.photo).delete() }
            }
        } else open = false
        password = ""
        confirm = ""
        unlock = ""
        encrypt = false
        pendingUri = null
        formError = ""
        status = ""
    }
    AlertDialog(onDismissRequest = ::close,
        title = { Text(if (candidate != null) t("¿Restaurar esta copia?", "Restore this backup?") else t("Copias de seguridad", "Backups")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (candidate != null) {
                    Text(t("${candidate.accounts.size} cuentas · ${candidate.accounts.sumOf { it.entries.size }} movimientos · ${candidate.accounts.count { it.photo.isNotEmpty() }} fotos",
                        "${candidate.accounts.size} accounts · ${candidate.accounts.sumOf { it.entries.size }} entries · ${candidate.accounts.count { it.photo.isNotEmpty() }} photos"))
                    Text(t("Se reemplazarán tus cuentas y ajustes. Mokai guardará el estado actual en este teléfono antes de continuar.", "Your accounts and settings will be replaced. Mokai will save the current state on this phone before continuing."))
                } else if (pendingUri != null) {
                    Text(t("Este archivo está cifrado. Escribe su contraseña para revisarlo antes de restaurar.", "This file is encrypted. Enter its password to review it before restoring."))
                    OutlinedTextField(unlock, { unlock = it; formError = "" }, label = { Text(t("Contraseña", "Password")) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    if (formError.isNotEmpty()) Text(formError)
                    Button(onClick = {
                        if (unlock.isEmpty()) {
                            formError = t("Escribe la contraseña de la copia.", "Enter the backup password.")
                            return@Button
                        }
                        val selected = pendingUri ?: return@Button
                        formError = ""
                        inspect({ requireNotNull(context.contentResolver.openInputStream(selected)) }, unlock) {
                            pendingUri = null
                            unlock = ""
                        }
                    }, Modifier.fillMaxWidth(), enabled = !working) { Text(t("Descifrar y revisar", "Decrypt and review")) }
                    TextButton({ pendingUri = null; unlock = ""; formError = ""; status = "" }, enabled = !working) {
                        Text(t("Elegir otro archivo", "Choose another file"))
                    }
                } else {
                    Text(t("El archivo .mokai contiene datos financieros y fotos. Sin contraseña se guarda sin cifrar; con contraseña se cifra con AES-GCM y una clave derivada con PBKDF2.", "The .mokai file contains financial data and photos. Without a password it is saved unencrypted; with a password it is encrypted with AES-GCM and a key derived with PBKDF2."))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Cifrar con contraseña", "Encrypt with password"))
                        Switch(checked = encrypt, onCheckedChange = { checked ->
                            encrypt = checked
                            formError = ""
                            if (!checked) { password = ""; confirm = "" }
                        })
                    }
                    if (encrypt) {
                        OutlinedTextField(password, { password = it; formError = "" }, label = { Text(t("Contraseña", "Password")) },
                            singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(confirm, { confirm = it; formError = "" }, label = { Text(t("Confirmar contraseña", "Confirm password")) },
                            singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    }
                    if (formError.isNotEmpty()) Text(formError)
                    Text(lastBackupLabel)
                    if (reminder) Text(reminderText)
                    Button(onClick = {
                        if (encrypt) {
                            if (password.isEmpty()) {
                                formError = t("Escribe una contraseña para cifrar la copia.", "Enter a password to encrypt the backup.")
                                return@Button
                            }
                            if (password != confirm) {
                                formError = t("Las contraseñas no coinciden.", "Passwords do not match.")
                                return@Button
                            }
                        }
                        formError = ""
                        output.launch("Mokai-${LocalDate.now()}.mokai")
                    }, Modifier.fillMaxWidth()) { Text(t("Crear copia", "Create backup")) }
                    OutlinedButton({ pendingUri = null; formError = ""; input.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
                        Text(t("Abrir archivo", "Open file"))
                    }
                    if (previous.baseFile.exists()) TextButton({ inspect({ previous.openRead() }) }) {
                        Text(t("Recuperar estado anterior", "Recover previous state"))
                    }
                    if (migration.baseFile.exists()) TextButton({ inspect({ migration.openRead() }) }) {
                        Text(t("Recuperar copia previa a 1.2", "Recover pre-1.2 backup"))
                    }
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
                        status = t("Copia restaurada.", "Backup restored.")
                    } catch (e: Exception) {
                        status = t("No se pudo guardar la copia preventiva. Tus datos siguen intactos.", "Could not save the safety copy. Your data is still intact.")
                    } finally { working = false }
                }
            }) { Text(t("Restaurar", "Restore")) }
        }, dismissButton = { TextButton(::close, enabled = !working) { Text(if (candidate == null) t("Cerrar", "Close") else t("Cancelar", "Cancel")) } })
}
