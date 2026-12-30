package mx.mokai

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Build
import android.view.View
import android.view.ViewParent
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.concurrent.atomic.AtomicBoolean

private const val PREFS = "mokai_security"
private const val KEY_LOCK = "lock_enabled"
private const val KEY_HIDE_RECENTS = "hide_recents"
private const val KEY_BLOCK_CAPTURES = "block_captures"

// Local, private preferences. They are never part of Book or its backups.
private object SecurityStore {
    private var prefs: SharedPreferences? = null

    var lockEnabled by mutableStateOf(false)
        private set
    var hideRecents by mutableStateOf(false)
        private set
    var blockCaptures by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val stored = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = stored
        lockEnabled = stored.getBoolean(KEY_LOCK, false)
        hideRecents = stored.getBoolean(KEY_HIDE_RECENTS, false)
        blockCaptures = stored.getBoolean(KEY_BLOCK_CAPTURES, false)
    }

    fun setLock(enabled: Boolean) {
        lockEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_LOCK, enabled)?.commit()
    }

    fun updateHideRecents(enabled: Boolean) {
        hideRecents = enabled
        prefs?.edit()?.putBoolean(KEY_HIDE_RECENTS, enabled)?.commit()
    }

    fun updateBlockCaptures(enabled: Boolean) {
        blockCaptures = enabled
        prefs?.edit()?.putBoolean(KEY_BLOCK_CAPTURES, enabled)?.commit()
    }
}

private enum class AuthResult { OK, CANCELED, UNAVAILABLE }

private fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

private fun hasDeviceCredential(context: Context): Boolean =
    (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true

private fun canAuthenticateNow(context: Context): Boolean {
    if (hasDeviceCredential(context)) return true
    return runCatching {
        BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)
}

@Suppress("DEPRECATION")
private fun keyguardIntent(context: Context, title: String, subtitle: String) =
    (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)
        ?.takeIf { it.isDeviceSecure }
        ?.createConfirmDeviceCredentialIntent(title, subtitle)

@Composable
private fun rememberAuthenticator(activity: FragmentActivity?): (String, String, (AuthResult) -> Unit) -> Unit {
    val context = LocalContext.current
    var keyguardPending by remember { mutableStateOf<((AuthResult) -> Unit)?>(null) }
    var prompting by remember { mutableStateOf(false) }
    var activePrompt by remember { mutableStateOf<BiometricPrompt?>(null) }
    val disposed = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        disposed.set(false)
        onDispose {
            disposed.set(true)
            keyguardPending = null
            val prompt = activePrompt
            activePrompt = null
            prompting = false
            if (prompt != null) runCatching { prompt.cancelAuthentication() }
        }
    }

    val keyguardLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = keyguardPending
        keyguardPending = null
        prompting = false
        if (!disposed.get()) {
            callback?.invoke(
                if (result.resultCode == Activity.RESULT_OK) AuthResult.OK else AuthResult.CANCELED
            )
        }
    }

    @Suppress("DEPRECATION")
    fun startKeyguard(title: String, subtitle: String, onDone: (AuthResult) -> Unit) {
        if (disposed.get()) {
            prompting = false
            onDone(AuthResult.CANCELED)
            return
        }
        val intent = keyguardIntent(context, title, subtitle)
        if (intent == null) {
            prompting = false
            onDone(AuthResult.UNAVAILABLE)
            return
        }
        keyguardPending = onDone
        prompting = true
        try {
            keyguardLauncher.launch(intent)
        } catch (e: Exception) {
            keyguardPending = null
            prompting = false
            onDone(AuthResult.CANCELED)
        }
    }

    return result@{ title: String, subtitle: String, onDone: (AuthResult) -> Unit ->
        if (prompting || disposed.get()) return@result
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onDone(AuthResult.UNAVAILABLE)
            return@result
        }
        prompting = true

        val biometricAvailable = runCatching {
            val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }
            BiometricManager.from(activity).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)

        if (!biometricAvailable) {
            startKeyguard(title, subtitle) { result ->
                if (!disposed.get()) onDone(result)
            }
            return@result
        }

        try {
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (disposed.get()) return
                    activePrompt = null
                    prompting = false
                    onDone(AuthResult.OK)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (disposed.get()) return
                    activePrompt = null
                    val canceled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    if (!canceled && hasDeviceCredential(context)) {
                        startKeyguard(title, subtitle) { result ->
                            if (!disposed.get()) onDone(result)
                        }
                    } else {
                        prompting = false
                        onDone(AuthResult.CANCELED)
                    }
                }

                override fun onAuthenticationFailed() {
                    // Keep the prompt open while the user tries again.
                }
            }
            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
            activePrompt = prompt
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()
            } else {
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .setNegativeButtonText(t("Usar PIN", "Use PIN"))
                    .build()
            }
            prompt.authenticate(info)
        } catch (e: Exception) {
            activePrompt = null
            if (hasDeviceCredential(context)) {
                startKeyguard(title, subtitle) { result ->
                    if (!disposed.get()) onDone(result)
                }
            } else {
                prompting = false
                onDone(AuthResult.CANCELED)
            }
        }
    }
}

private fun setSecureFlag(activity: Activity, secure: Boolean) {
    val window = activity.window
    if (secure) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

private fun applyRecentsHidden(activity: Activity, hidden: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        activity.setRecentsScreenshotEnabled(!hidden)
    }
}

@Composable
private fun SecureWindow(activity: FragmentActivity, locked: androidx.compose.runtime.State<Boolean>) {
    val isLocked = locked.value
    DisposableEffect(activity) {
        val lifecycle = activity.lifecycle

        fun applyPersistent() {
            val legacyHide = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && SecurityStore.hideRecents
            val secure = SecurityStore.blockCaptures ||
                legacyHide ||
                (SecurityStore.lockEnabled && locked.value)
            setSecureFlag(activity, secure)
            applyRecentsHidden(activity, SecurityStore.hideRecents || SecurityStore.lockEnabled)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    // Protect the recents thumbnail before the system takes its snapshot.
                    if (SecurityStore.lockEnabled) setSecureFlag(activity, true)
                }
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> applyPersistent()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        applyPersistent()
        onDispose { lifecycle.removeObserver(observer) }
    }

    val hide = SecurityStore.hideRecents
    val block = SecurityStore.blockCaptures
    val lock = SecurityStore.lockEnabled
    SideEffect {
        val legacyHide = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && hide
        setSecureFlag(activity, block || legacyHide || (lock && isLocked))
        applyRecentsHidden(activity, hide || lock)
    }
}

private class GateState(enabled: Boolean) {
    val locked = mutableStateOf(enabled)
    val authenticating = mutableStateOf(false)
    val authInFlight = mutableStateOf(false)
    val failed = mutableStateOf(false)
    val unavailable = mutableStateOf(false)
    val resumePrompt = mutableStateOf(enabled)
    val promptTick = mutableStateOf(0)
    val enabledSeen = mutableStateOf(enabled)
}

@Composable
fun SecurityGate(activity: FragmentActivity, content: @Composable () -> Unit) {
    val context = LocalContext.current
    SecurityStore.init(context)
    val lockEnabled = SecurityStore.lockEnabled
    val gate = remember { GateState(lockEnabled) }
    val authenticate = rememberAuthenticator(activity)
    val disposed = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        disposed.set(false)
        onDispose { disposed.set(true) }
    }

    LaunchedEffect(lockEnabled) {
        if (!lockEnabled) {
            gate.locked.value = false
            gate.failed.value = false
            gate.unavailable.value = false
            gate.resumePrompt.value = false
            gate.enabledSeen.value = false
        } else if (!gate.enabledSeen.value) {
            // Enabled from settings after the user just authenticated there.
            gate.enabledSeen.value = true
            gate.locked.value = false
        }
    }

    val requestUnlock: () -> Unit = {
        if (!gate.authInFlight.value && !disposed.get()) {
            if (!SecurityStore.lockEnabled) {
                gate.locked.value = false
            } else {
                gate.authInFlight.value = true
                gate.authenticating.value = true
                gate.failed.value = false
                gate.unavailable.value = false
                gate.resumePrompt.value = false
                authenticate(
                    t("Desbloquear Mokai", "Unlock Mokai"),
                    t("Verifica tu identidad para continuar", "Verify your identity to continue")
                ) { result ->
                    if (!disposed.get()) {
                        gate.authInFlight.value = false
                        gate.authenticating.value = false
                        when (result) {
                            AuthResult.OK -> {
                                gate.locked.value = false
                                gate.failed.value = false
                                gate.unavailable.value = false
                                gate.resumePrompt.value = false
                            }
                            AuthResult.UNAVAILABLE -> {
                                gate.failed.value = false
                                gate.unavailable.value = true
                            }
                            AuthResult.CANCELED -> {
                                if (canAuthenticateNow(context)) {
                                    gate.failed.value = true
                                    gate.unavailable.value = false
                                } else {
                                    gate.failed.value = false
                                    gate.unavailable.value = true
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(activity) {
        val lifecycle = activity.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (SecurityStore.lockEnabled) {
                        gate.locked.value = true
                        gate.failed.value = false
                        gate.unavailable.value = false
                        if (!gate.authInFlight.value) gate.resumePrompt.value = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (SecurityStore.lockEnabled &&
                        gate.locked.value &&
                        gate.resumePrompt.value &&
                        !gate.authInFlight.value
                    ) {
                        gate.resumePrompt.value = false
                        gate.promptTick.value++
                    }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            SecurityStore.lockEnabled &&
            gate.locked.value &&
            gate.resumePrompt.value &&
            !gate.authInFlight.value
        ) {
            gate.resumePrompt.value = false
            gate.promptTick.value++
        }
    }

    val tick = gate.promptTick.value
    LaunchedEffect(tick) {
        if (tick > 0 && gate.locked.value && SecurityStore.lockEnabled) requestUnlock()
    }

    SecureWindow(activity, gate.locked)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().alpha(if (gate.locked.value) 0f else 1f)) {
            content()
        }
        if (gate.locked.value) {
            LockOverlay(
                busy = gate.authenticating.value,
                failed = gate.failed.value,
                unavailable = gate.unavailable.value,
                onUnlock = requestUnlock,
                onDisable = {
                    SecurityStore.setLock(false)
                    gate.locked.value = false
                    gate.failed.value = false
                    gate.unavailable.value = false
                    gate.resumePrompt.value = false
                }
            )
        }
    }
}

private fun findDialogWindow(view: View): Window? {
    var parent: ViewParent? = view.parent
    while (parent != null) {
        if (parent is DialogWindowProvider) return parent.window
        parent = parent.parent
    }
    return (view.rootView.parent as? DialogWindowProvider)?.window
}

@Composable
private fun LockOverlay(
    busy: Boolean,
    failed: Boolean,
    unavailable: Boolean,
    onUnlock: () -> Unit,
    onDisable: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            findDialogWindow(view)?.let { window ->
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                window.setDimAmount(0f)
            }
        }
        BackHandler(enabled = true) { }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = t("Mokai está bloqueado", "Mokai is locked"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = t(
                        "Verifica tu identidad para ver tus cuentas.",
                        "Verify your identity to see your accounts."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (unavailable) {
                    Text(
                        text = t(
                            "No hay huella ni PIN configurados en este dispositivo.",
                            "No fingerprint or PIN is set up on this device."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onDisable,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(t("Desactivar bloqueo y continuar", "Disable lock and continue"))
                    }
                } else {
                    if (failed) {
                        Text(
                            text = t(
                                "No se pudo verificar. Intenta de nuevo.",
                                "Couldn't verify. Try again."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = onUnlock,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(t("Desbloquear", "Unlock"))
                        }
                    }
                }
            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun SecuritySettings(book: Book, change: (Book) -> Unit) {
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    SecurityStore.init(context)
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val authenticate = rememberAuthenticator(activity)

    Column(Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(t("Bloqueo de la app", "App lock")) },
            supportingContent = {
                Text(t(
                    "Pide huella, rostro o PIN al abrir y al volver del fondo.",
                    "Ask for fingerprint, face or PIN when opening and returning from the background."
                ))
            },
            leadingContent = { Icon(Icons.Rounded.Lock, null) },
            trailingContent = {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Switch(
                        checked = SecurityStore.lockEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                SecurityStore.setLock(false)
                                message = ""
                            } else {
                                busy = true
                                message = ""
                                authenticate(
                                    t("Activar bloqueo", "Enable app lock"),
                                    t(
                                        "Verifica tu identidad para activar el bloqueo.",
                                        "Verify your identity to enable app lock."
                                    )
                                ) { result ->
                                    busy = false
                                    when (result) {
                                        AuthResult.OK -> {
                                            SecurityStore.setLock(true)
                                            message = t("Bloqueo activado.", "App lock enabled.")
                                        }
                                        AuthResult.UNAVAILABLE -> {
                                            message = t(
                                                "Configura un PIN o una huella en el dispositivo para activar el bloqueo.",
                                                "Set up a PIN or fingerprint on your device to enable app lock."
                                            )
                                        }
                                        AuthResult.CANCELED -> {
                                            message = t(
                                                "No se activó el bloqueo.",
                                                "App lock wasn't enabled."
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }
        )
        ListItem(
            headlineContent = { Text(t("Ocultar en recientes", "Hide in recents")) },
            supportingContent = {
                Text(t(
                    "Evita que la vista previa muestre tus cuentas en la barra de aplicaciones recientes.",
                    "Prevents the preview from showing your accounts in the recent apps overview."
                ))
            },
            trailingContent = {
                Switch(
                    checked = SecurityStore.hideRecents,
                    onCheckedChange = { SecurityStore.updateHideRecents(it) }
                )
            }
        )
        ListItem(
            headlineContent = { Text(t("Bloquear capturas", "Block screenshots")) },
            supportingContent = {
                Text(t(
                    "Impide tomar capturas de pantalla o grabar la pantalla de Mokai.",
                    "Prevents screenshots or screen recording of Mokai."
                ))
            },
            trailingContent = {
                Switch(
                    checked = SecurityStore.blockCaptures,
                    onCheckedChange = { SecurityStore.updateBlockCaptures(it) }
                )
            }
        )
        if (message.isNotEmpty()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
