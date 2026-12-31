package mx.mokai

import android.content.Context
import android.util.AtomicFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TTL = 24 * 60 * 60 * 1000L
private val disk = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
private fun tag(value: String) = UUID.nameUUIDFromBytes(value.toByteArray()).toString()
private fun folder(context: Context) = File(context.noBackupFilesDir, "drafts-v1")

internal fun movementKey(account: Account, negative: Boolean, section: String, edit: Entry?, repeat: Entry?): String {
    val source = when {
        edit != null -> "edit:${tag(edit.id)}"
        repeat != null -> "repeat:${tag(repeat.id)}"
        else -> "new:${tag(section.trim())}"
    }
    return tag("${account.kind}:${account.currency}:$negative:$source")
}

internal object Drafts {
    // Main thread only. Confirmation can be deferred or cancelled by the host.
    var pending: Pair<String, DraftSession>? = null

    fun saved(updated: Account) {
        pending?.takeIf { it.first == updated.id }?.second?.finish()
    }

    fun deleted(context: Context, accountId: String) {
        val app = context.applicationContext
        val prefix = tag(accountId) + "-"
        disk.executor.execute {
            runCatching { folder(app).listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() } }
        }
    }
}

internal class DraftSession(private val app: Context, accountId: String?, val key: String) {
    private val filename = (accountId?.let(::tag) ?: "new") + "-" + tag(key)
    var ready by mutableStateOf(false)
    private var finished = false

    suspend fun read(): JSONObject? = withContext(disk) {
        runCatching {
            val dir = folder(app)
            val now = System.currentTimeMillis()
            dir.listFiles()?.forEach { if (now - it.lastModified() !in 0L..TTL) it.delete() }
            val file = AtomicFile(File(dir, filename))
            val json = JSONObject(file.readFully().decodeToString())
            json.takeIf { now - it.getLong("saved") in 0L..TTL }
        }.getOrNull()
    }

    fun write(fields: String?) {
        if (finished) return
        disk.executor.execute {
            runCatching {
                val file = AtomicFile(File(folder(app), filename))
                if (fields == null) file.delete() else {
                    val bytes = JSONObject(fields).put("saved", System.currentTimeMillis()).toString().toByteArray()
                    val stream = file.startWrite()
                    try {
                        stream.write(bytes)
                        file.finishWrite(stream)
                    } catch (e: Exception) {
                        file.failWrite(stream)
                        throw e
                    }
                }
            }
        }
    }

    fun submit(account: Account, save: (Account) -> Unit) {
        Drafts.pending = account.id to this
        save(account)
    }

    fun finish(fields: String? = null) {
        write(fields)
        finished = true
        detach()
    }

    fun detach() {
        if (Drafts.pending?.second === this) Drafts.pending = null
    }
}

internal fun JSONObject.draftDate(fallback: LocalDate): LocalDate =
    runCatching { LocalDate.parse(getString("date")) }.getOrDefault(fallback)

@Composable
internal fun rememberDraft(
    accountId: String?, key: String, cancel: () -> Unit,
    handoff: Boolean = false, snapshot: () -> JSONObject, restore: DraftSession.(JSONObject) -> Unit
): DraftSession {
    val app = LocalContext.current.applicationContext
    val session = remember(accountId, key, handoff) { DraftSession(app, accountId, key) }
    val initial = remember(session) { snapshot().toString() }
    val current by rememberUpdatedState(snapshot)
    var offered by remember(session) { mutableStateOf<JSONObject?>(null) }
    var recovered by remember(session) { mutableStateOf(handoff) }
    LaunchedEffect(session) {
        val stored = session.read()
        if (stored != null && !handoff) offered = stored else {
            if (stored != null) session.restore(stored)
            session.ready = true
        }
    }
    offered?.let { data ->
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(t("¿Recuperar borrador?", "Restore draft?")) },
            text = { Text(t("Se conserva solo en este dispositivo durante 24 horas.", "Kept only on this device for 24 hours.")) },
            confirmButton = { TextButton(onClick = {
                offered = null
                recovered = true
                session.restore(data)
                session.ready = true
            }) { Text(t("Recuperar", "Restore")) } },
            dismissButton = { TextButton(onClick = {
                offered = null
                session.write(null)
                session.ready = true
            }) { Text(t("Descartar", "Discard")) } }
        )
    }
    fun value() = current().toString().takeIf { recovered || it != initial }
    if (session.ready) {
        val fields = value()
        LaunchedEffect(session, fields) {
            delay(450)
            session.write(fields)
        }
    }
    DisposableEffect(session) {
        onDispose {
            if (session.ready) session.write(value())
            session.detach()
        }
    }
    return session
}
