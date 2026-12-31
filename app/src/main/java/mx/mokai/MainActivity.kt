package mx.mokai

import android.app.Application
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Ledger(app: Application) : AndroidViewModel(app) {
    var data by mutableStateOf<Book?>(null)
        private set
    var failure by mutableStateOf(false)
        private set
    var migrationNotice by mutableStateOf(false)
    private val pending = Channel<Book>(Channel.CONFLATED)

    init {
        reload()
        viewModelScope.launch {
            for (snapshot in pending) {
                failure = withContext(Dispatchers.IO) {
                    runCatching { storeBook(app, snapshot) }.isFailure
                }
            }
        }
    }

    fun reload() {
        failure = false
        migrationNotice = false
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                runCatching {
                    val context = getApplication<Application>()
                    val book = loadBook(context)
                    val cleaned = book.purge()
                    val migration = android.util.AtomicFile(java.io.File(context.filesDir, "pre-1.2.mokai"))
                    val legacy = cleaned.accounts.isNotEmpty() && !context.getSharedPreferences("format", 0).getBoolean("1.2", false)
                    var backupOk = true
                    if (legacy && !migration.baseFile.exists()) {
                        backupOk = runCatching {
                            val stream = migration.startWrite()
                            try {
                                exportArchive(cleaned, stream)
                                migration.finishWrite(stream)
                            } catch (e: Exception) {
                                runCatching { migration.failWrite(stream) }
                                throw e
                            }
                        }.isSuccess
                    }
                    if (backupOk) {
                        if (legacy || cleaned != book) storeBook(context, cleaned)
                        context.getSharedPreferences("format", 0).edit().putBoolean("1.2", true).apply()
                        val photos = (cleaned.accounts + cleaned.trash.map { it.data }).map { it.photo }.toSet()
                        context.filesDir.listFiles()?.filter {
                            it.name.startsWith("cover_") && it.extension == "jpg" && it.absolutePath !in photos &&
                                System.currentTimeMillis() - it.lastModified() > 86_400_000L
                        }?.forEach { it.delete() }
                    }
                    cleaned to !backupOk
                }
            }
            restored.onSuccess { (book, warn) -> migrationNotice = warn; applyBook(book) }.onFailure { failure = true }
        }
    }

    private fun applyBook(next: Book) {
        english.value = next.language == "en" || (next.language == "auto" && java.util.Locale.getDefault().language == "en")
        compactAmounts.value = next.compactMoney
        data = next
    }

    fun change(next: Book) {
        val cleaned = next.purge()
        applyBook(cleaned)
        pending.trySend(cleaned)
    }
}

class MainActivity : FragmentActivity() {
    private val ledger by viewModels<Ledger>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val book = ledger.data
            val dark = when (book?.theme) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            if (book == null) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(contentAlignment = Alignment.Center) {
                            if (ledger.failure) Button(onClick = ledger::reload) {
                                Text(t("No se pudo abrir tu información. Reintentar", "Could not load your data. Retry"))
                            } else CircularProgressIndicator()
                        }
                    }
                }
            } else SecurityGate(this@MainActivity) {
                Mokai(book, dark, ledger.failure, ledger.migrationNotice, ledger::change) { ledger.migrationNotice = false }
            }
        }
    }
}

val LocalBook = compositionLocalOf { Book() }
val LocalRepeat = staticCompositionLocalOf<(Entry) -> Unit> { {} }
val LocalExtra = staticCompositionLocalOf<(String) -> Unit> { {} }
val LocalQuickAccount = staticCompositionLocalOf<(Account, Boolean) -> Unit> { { _, _ -> } }
class CoverMotion { var origin: Pair<String, androidx.compose.ui.geometry.Rect>? = null }
val LocalCoverMotion = staticCompositionLocalOf { CoverMotion() }

private data class Movement(val entry: Entry?, val negative: Boolean, val section: String,
    val seed: Entry? = null, val full: Boolean = entry != null)

@Composable
private fun Mokai(book: Book, dark: Boolean, failure: Boolean, migrationNotice: Boolean, change: (Book) -> Unit, onMigrationNotice: () -> Unit) {
    var settings by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf<Kind?>(null) }
    var homeEdit by remember { mutableStateOf<Account?>(null) }
    var transaction by remember { mutableStateOf<Movement?>(null) }
    var extra by remember { mutableStateOf("") }
    var review by remember { mutableStateOf<Pair<Account, List<String>>?>(null) }
    val account = book.accounts.find { it.id == selected }
    val kind = form
    val entry = transaction
    val root = account == null && kind == null
    val formAccount = homeEdit ?: account
    val accent = if (account != null && book.photoColors && account.photo.isNotBlank()) coverAccent(account) else null
    val states = rememberSaveableStateHolder()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(book)
    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(migrationNotice) {
        if (migrationNotice) {
            host.showSnackbar(t("No se pudo crear copia preventiva. Se reintentará al reabrir.", "Could not create backup copy. It will retry on reopen."))
            onMigrationNotice()
        }
    }
    fun commit(next: Book, message: String, undo: Boolean) {
        change(next)
        if (book.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        host.currentSnackbarData?.dismiss()
        scope.launch {
            val action = host.showSnackbar(message, if (undo) t("Deshacer", "Undo") else null, duration = SnackbarDuration.Short)
            if (action == SnackbarResult.ActionPerformed && latest.accounts == next.accounts && latest.trash == next.trash) {
                change(latest.copy(accounts = book.accounts, trash = book.trash))
            }
        }
    }
    val open: (Account) -> Unit = { selected = it.id }
    val persist: (Account) -> Unit = { updated ->
        Drafts.saved(updated)
        val next = book.withAccount(updated)
        val editingFromHome = homeEdit != null
        val deleted = next.trash.size > book.trash.size
        when {
            deleted -> commit(next, t("Enviado a la papelera", "Moved to trash"), true)
            account != null && account.entries != updated.entries -> commit(next, t("Movimiento guardado", "Transaction saved"), true)
            form != null -> commit(next, t("Cuenta guardada", "Account saved"), false)
            else -> change(next)
        }
        selected = if (editingFromHome) null else updated.id
        form = null
        homeEdit = null
        transaction = null
    }
    val save: (Account) -> Unit = { updated ->
        val original = homeEdit ?: account
        if (original != null && original.historyOrder != updated.historyOrder) {
            change(book.copy(accounts = book.accounts.map { if (it.id == updated.id) updated else it }))
        } else if (review == null) {
            val reasons = updated.reviewReasons(original)
            if (reasons.isEmpty()) persist(updated) else review = updated to reasons
        }
    }
    val back: () -> Unit = {
        when {
            form != null -> {
                form = null
                homeEdit = null
            }
            transaction != null -> transaction = null
            selected != null -> selected = null
            else -> settings = false
        }
    }
    BackHandler(!root || settings, back)
    val repeat: (Entry) -> Unit = remember { { item ->
        transaction = Movement(null, item.amount < 0, item.section, item)
    } }
    val requestExtra: (String) -> Unit = remember { { extra = it } }
    val quickAccount: (Account, Boolean) -> Unit = remember { { item, negative ->
        selected = item.id
        transaction = Movement(null, negative, "")
    } }
    val deleteAccount: (Account) -> Unit = { target ->
        Drafts.deleted(context, target.id)
        commit(book.removeAccount(target), t("Cuenta eliminada", "Account deleted"), true)
        if (selected == target.id) selected = null
        if (homeEdit?.id == target.id) homeEdit = null
    }
    val motion = remember { CoverMotion() }
    CompositionLocalProvider(LocalBook provides book, LocalRepeat provides repeat, LocalExtra provides requestExtra, LocalQuickAccount provides quickAccount, LocalCoverMotion provides motion) {
    MaterialTheme(colorScheme = mokaiColors(book, dark, accent)) {
        Scaffold(snackbarHost = { SnackbarHost(host) }, bottomBar = {
            if (root) NavigationBar {
                NavigationBarItem(!settings, { settings = false }, { Icon(Icons.Rounded.Home, null) }, label = { Text(t("Inicio", "Home")) })
                NavigationBarItem(settings, { settings = true }, { Icon(Icons.Rounded.Settings, null) }, label = { Text(t("Ajustes", "Settings")) })
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                when {
                    kind != null -> AccountForm(kind, formAccount, save, back)
                    account != null && entry?.full == true -> MovementForm(account, entry.entry, entry.negative, entry.section, save, back, entry.seed)
                    account != null -> states.SaveableStateProvider(account.id) {
                        Detail(account, book.hidden, save, back, { form = account.kind }, {
                            deleteAccount(account)
                        }) { item, negative, section -> transaction = Movement(item, negative, section) }
                        if (extra.isNotEmpty()) ExtraDialog(extra, account, { copy ->
                            commit(book.withAccount(copy), t("Copia creada", "Copy created"), false)
                            extra = ""
                            selected = copy.id
                        }, { extra = "" })
                        if (entry != null) Quick(account, entry.negative, entry.section, entry.seed, save, { seed ->
                            transaction = entry.copy(seed = seed, section = seed.section, full = true)
                        }, back)
                    }
                    settings -> states.SaveableStateProvider("settings") { Settings(book, change, open) }
                    else -> states.SaveableStateProvider("home") { Home(book, change, open, { form = it }, { homeEdit = it; form = it.kind }, deleteAccount) }
                }
                review?.let { pending ->
                    AlertDialog(onDismissRequest = { review = null },
                        title = { Text(t("Revisa antes de guardar", "Review before saving")) },
                        text = { Text(pending.second.joinToString("\n\n")) },
                        dismissButton = { TextButton({ review = null }) { Text(t("Volver", "Back")) } },
                        confirmButton = { TextButton({
                            if (review != null) { review = null; persist(pending.first) }
                        }) { Text(t("Guardar", "Save")) } })
                }
                if (failure) AlertDialog(onDismissRequest = {}, title = { Text(t("Cambios sin guardar", "Unsaved changes")) },
                    text = { Text(t("Revisa el espacio disponible antes de cerrar Mokai.", "Check your available storage before closing Mokai.")) },
                    confirmButton = { TextButton(onClick = { change(book) }) { Text(t("Reintentar", "Retry")) } })
            }
        }
    }
    }
}
