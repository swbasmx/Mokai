package mx.mokai

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val JOB_ID = 0x4d4f4b41
private const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
private val backupLock = Mutex()

private val Context.autoPrefs: SharedPreferences
    get() = getSharedPreferences("auto_backup", Context.MODE_PRIVATE)

private fun Context.selectFolder(uri: Uri) {
    val previous = autoPrefs.getString("tree", null)?.let(Uri::parse)
    contentResolver.takePersistableUriPermission(uri, ACCESS)
    try {
        val folder = checkNotNull(DocumentFile.fromTreeUri(this, uri))
        check(folder.isDirectory && folder.canRead() && folder.canWrite())
        val edit = autoPrefs.edit().putString("tree", uri.toString()).putString("folder", folder.name)
        if (previous != uri) edit.remove("last").remove("status")
        edit.apply()
    } catch (e: Exception) {
        if (previous != uri) runCatching { contentResolver.releasePersistableUriPermission(uri, ACCESS) }
        throw e
    }
    if (previous != null && previous != uri) {
        runCatching { contentResolver.releasePersistableUriPermission(previous, ACCESS) }
    }
}

private fun Context.scheduleBackup(frequency: String) {
    val scheduler = checkNotNull(getSystemService(JobScheduler::class.java))
    if (frequency == "off") {
        scheduler.cancel(JOB_ID)
    } else {
        check(autoPrefs.contains("tree"))
        val info = JobInfo.Builder(JOB_ID, ComponentName(this, AutoBackupJob::class.java))
            .setPeriodic(TimeUnit.DAYS.toMillis(1)).setPersisted(true).build()
        check(scheduler.schedule(info) == JobScheduler.RESULT_SUCCESS)
    }
    autoPrefs.edit().putString("frequency", frequency).apply()
}

private fun Context.verifyBackup(uri: Uri, job: Job) {
    val temp = File(cacheDir, "verify-${UUID.randomUUID()}")
    check(temp.mkdir())
    try {
        checkNotNull(contentResolver.openInputStream(uri)).buffered().use { input ->
            readArchive(input, temp) { bytes ->
                job.ensureActive()
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                require(options.outMimeType == "image/jpeg" && options.outWidth in 1..840 && options.outHeight in 1..840)
            }
        }
    } finally {
        temp.deleteRecursively()
    }
}

private fun Context.writeBackup(job: Job) {
    val prefs = autoPrefs
    val tree = Uri.parse(checkNotNull(prefs.getString("tree", null)))
    val folder = checkNotNull(DocumentFile.fromTreeUri(this, tree))
    val id = prefs.getString("installation", null) ?: UUID.randomUUID().toString().also {
        check(prefs.edit().putString("installation", it).commit())
    }
    val prefix = "Mokai-$id-"
    val name = "$prefix${LocalDate.now()}-${UUID.randomUUID()}.mokai"
    job.ensureActive()
    val document = checkNotNull(folder.createFile("application/octet-stream", name))
    try {
        check(document.name == name)
        checkNotNull(contentResolver.openOutputStream(document.uri)).buffered().use { out ->
            exportArchive(loadBook(this), out)
        }
        job.ensureActive()
        verifyBackup(document.uri, job)
        job.ensureActive()
    } catch (e: Exception) {
        runCatching { document.delete() }
        throw e
    }

    // Keep creation order, independent of provider timestamps and changes to the clock.
    val key = "owned:$tree"
    val records = prefs.getString(key, null)?.lines().orEmpty() + "$name|${document.uri}"
    val last = LocalDate.now().toString()
    check(prefs.edit().putString(key, records.joinToString("\n")).putString("last", last)
        .putString("status", "ok").commit())
    if (records.size <= 5) return
    val children = folder.listFiles().associateBy { it.uri.toString() }
    if (document.uri.toString() !in children) {
        prefs.edit().putString("status", "cleanup").apply()
        return
    }
    val owned = records.filter { record ->
        job.ensureActive()
        val expected = record.substringBefore('|')
        val child = children[record.substringAfter('|')] ?: return@filter false
        expected.startsWith(prefix) && child.isFile && child.name == expected
    }
    val pending = owned.dropLast(5).filter { record ->
        job.ensureActive()
        val child = children.getValue(record.substringAfter('|'))
        !child.isFile || child.name != record.substringBefore('|') || !child.delete()
    }
    prefs.edit().putString(key, (pending + owned.takeLast(5)).joinToString("\n"))
        .putString("status", if (pending.isEmpty()) "ok" else "cleanup").apply()
}

private suspend fun Context.runBackup(manual: Boolean) = withContext(Dispatchers.IO) {
    backupLock.withLock {
        val prefs = autoPrefs
        if (!manual) {
            val last = prefs.getString("last", null)?.let { LocalDate.parse(it) }
            val due = when (prefs.getString("frequency", null)) {
                "weekly" -> last?.plusWeeks(1)
                "monthly" -> last?.plusMonths(1)
                else -> return@withLock
            }
            if (due != null && LocalDate.now() < due) return@withLock
        }
        val job = currentCoroutineContext().job
        try {
            runInterruptible { writeBackup(job) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            job.ensureActive()
            prefs.edit().putString("status", "failed").apply()
        }
    }
}

class AutoBackupJob : JobService() {
    private var task: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        task = CoroutineScope(Dispatchers.Main).launch {
            try {
                applicationContext.runBackup(manual = false)
            } finally {
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        task?.cancel()
        return false
    }

    override fun onDestroy() {
        task?.cancel()
        super.onDestroy()
    }
}

@Composable
fun AutoBackupSettings() {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.autoPrefs }
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(prefs.all) }
    var open by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> settings = prefs.all }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = false
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = true
            } finally { busy = false }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) perform { backupLock.withLock { context.selectFolder(uri) } }
    }
    val title = t("Copias automáticas", "Automatic backups")
    val frequency = settings["frequency"] as? String ?: "off"
    val enabled = frequency != "off"
    val hasTree = settings["tree"] != null
    val weekly = t("Semanal", "Weekly")
    val monthly = t("Mensual", "Monthly")
    val summary = when (frequency) {
        "weekly" -> weekly
        "monthly" -> monthly
        else -> t("Desactivadas", "Off")
    }
    val status = when (settings["status"]) {
        "failed" -> t("Falló la copia. Revisa los permisos y el espacio disponible.", "Backup failed. Check permissions and available space.")
        "cleanup" -> t("Copia verificada. No se pudieron eliminar algunas copias anteriores.", "Backup verified. Some older backups could not be removed.")
        "ok" -> t("Copia verificada", "Backup verified")
        else -> t("Sin copias aún", "No backups yet")
    }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text("$summary · $status") },
        modifier = Modifier.clickable { open = true }
    )
    if (!open) return
    var monthlySelected by rememberSaveable(frequency) { mutableStateOf(frequency == "monthly") }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Estas copias se guardan sin cifrar. Elige una carpeta privada. Se conservan las últimas 5 copias de esta instalación en esa carpeta.",
                    "These backups are unencrypted. Choose a private folder. The latest 5 backups from this installation are kept in that folder."))
                settings["folder"]?.let { Text(t("Carpeta: $it", "Folder: $it")) }
                OutlinedButton(enabled = !busy && !enabled, onClick = {
                    try { picker.launch(null) } catch (e: Exception) { error = true }
                }) { Text(t("Elegir carpeta", "Choose folder")) }
                if (enabled) Text(t("Desactiva las copias para cambiar la carpeta o la frecuencia.", "Turn backups off to change the folder or frequency."))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!monthlySelected, { monthlySelected = false }, { Text(weekly) }, enabled = !busy && !enabled)
                    FilterChip(monthlySelected, { monthlySelected = true }, { Text(monthly) }, enabled = !busy && !enabled)
                }
                Button(enabled = !busy && (enabled || hasTree), onClick = {
                    val next = if (enabled) "off" else if (monthlySelected) "monthly" else "weekly"
                    perform { backupLock.withLock { context.scheduleBackup(next) } }
                }) { Text(if (enabled) t("Desactivar", "Turn off") else t("Activar sin cifrar", "Enable unencrypted backups")) }
                settings["last"]?.let { Text(t("Última copia verificada: $it", "Last verified backup: $it")) }
                Text(status)
                OutlinedButton(enabled = !busy && hasTree, onClick = {
                    perform { context.runBackup(manual = true) }
                }) { Text(t("Crear copia ahora", "Back up now")) }
                if (busy) LinearProgressIndicator()
                if (error) Text(t("No se pudo completar la operación. Revisa la carpeta y los permisos.", "Could not complete the operation. Check the folder and permissions."), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text(t("Cerrar", "Close")) } }
    )
}
