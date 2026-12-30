package mx.mokai

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                runCatching {
                    val context = getApplication<Application>()
                    val book = loadBook(context)
                    val photos = book.accounts.map { it.photo }.toSet()
                    context.filesDir.listFiles()?.filter {
                        it.name.startsWith("cover_") && it.extension == "jpg" && it.absolutePath !in photos
                    }?.forEach { it.delete() }
                    book
                }
            }
            restored.onSuccess { data = it }.onFailure { failure = true }
        }
    }

    fun change(next: Book) {
        data = next
        pending.trySend(next)
    }
}

class MainActivity : ComponentActivity() {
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
                MaterialTheme(colorScheme = scheme(dark, Emerald)) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(contentAlignment = Alignment.Center) {
                            if (ledger.failure) Button(onClick = ledger::reload) {
                                Text("No se pudo abrir tu información. Reintentar")
                            } else CircularProgressIndicator()
                        }
                    }
                }
            } else Mokai(book, dark, ledger.failure, ledger::change)
        }
    }
}

private val Emerald = Color(0xFF00745D)

private fun scheme(dark: Boolean, accent: Color): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val ink = if (dark) Color.White else Color.Black
    val paper = if (dark) Color(0xFF111413) else Color(0xFFFBFDFA)
    val primary = lerp(accent, ink, if (dark) .56f else if (accent.luminance() > .24f) .55f else .14f)
    val container = lerp(paper, primary, .2f)
    val bg = lerp(paper, primary, .035f)
    return base.copy(primary = primary, onPrimary = paper, primaryContainer = container,
        onPrimaryContainer = ink, secondary = primary, onSecondary = paper,
        secondaryContainer = container, onSecondaryContainer = ink, background = bg,
        surface = bg, surfaceTint = primary, surfaceVariant = lerp(bg, primary, .12f),
        surfaceContainer = lerp(bg, primary, .08f), surfaceContainerLow = lerp(bg, primary, .05f),
        surfaceContainerHigh = lerp(bg, primary, .11f), surfaceContainerHighest = lerp(bg, primary, .14f))
}

private data class Movement(val entry: Entry?, val negative: Boolean, val section: String)

@Composable
private fun Mokai(book: Book, dark: Boolean, failure: Boolean, change: (Book) -> Unit) {
    var settings by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf<Kind?>(null) }
    var transaction by remember { mutableStateOf<Movement?>(null) }
    val account = book.accounts.find { it.id == selected }
    val kind = form
    val entry = transaction
    val root = account == null && kind == null
    val accent = if (account != null && book.photoColors) coverAccent(account) else Emerald
    val open: (Account) -> Unit = { selected = it.id }
    val save: (Account) -> Unit = { updated ->
        change(book.copy(accounts = listOf(updated) + book.accounts.filterNot { it.id == updated.id }))
        selected = updated.id
        form = null
        transaction = null
    }
    val back: () -> Unit = {
        when {
            form != null -> form = null
            transaction != null -> transaction = null
            selected != null -> selected = null
            else -> settings = false
        }
    }
    BackHandler(!root || settings, back)
    MaterialTheme(colorScheme = scheme(dark, accent)) {
        Scaffold(bottomBar = {
            if (root) NavigationBar {
                NavigationBarItem(!settings, { settings = false }, { Icon(Icons.Rounded.Home, null) }, label = { Text("Inicio") })
                NavigationBarItem(settings, { settings = true }, { Icon(Icons.Rounded.Settings, null) }, label = { Text("Ajustes") })
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                when {
                    kind != null -> AccountForm(kind, account, save, back)
                    account != null && entry != null -> MovementForm(account, entry.entry, entry.negative, entry.section, save, back)
                    account != null -> Detail(account, book.hidden, save, back, { form = account.kind }, {
                        change(book.copy(accounts = book.accounts.filterNot { it.id == account.id }))
                        selected = null
                    }) { item, negative, section -> transaction = Movement(item, negative, section) }
                    settings -> Settings(book, change, open)
                    else -> Home(book, change, open) { form = it }
                }
                if (failure) AlertDialog(onDismissRequest = {}, title = { Text("Cambios sin guardar") },
                    text = { Text("Revisa el espacio disponible antes de cerrar Mokai.") },
                    confirmButton = { TextButton(onClick = { change(book) }) { Text("Reintentar") } })
            }
        }
    }
}
