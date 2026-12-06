package com.sarim.khata

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sarim.khata.BuildConfig
import com.sarim.khata.ui.KhataNavHost
import com.sarim.khata.ui.KhataViewModel
import com.sarim.khata.ui.Routes
import com.sarim.khata.ui.theme.KhataTheme

/**
 * The single activity.
 *
 * It handles the one way another app can hand Khata data: opening a `.json` or `.csv`
 * backup. `khata://` deep links are also delivered here (see the manifest), but they are
 * consumed by the nav graph itself, not by this class.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val vm: KhataViewModel by lazy {
            androidx.lifecycle.ViewModelProvider(this)[KhataViewModel::class.java]
        }

        handleIntent(intent, vm)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val configuration = LocalConfiguration.current
            val isWide = configuration.screenWidthDp >= 600

            // Lock state lives in a small SharedPreferences file, so a re-lock survives
            // the activity being recreated but not a reinstall.
            val lockState = remember { com.sarim.khata.security.LockState(this) }
            var locked by remember { mutableStateOf(false) }
            var lockError by remember { mutableStateOf<String?>(null) }

            // Re-check the lock every time the app comes back to the foreground.
            // Without this the PIN was only ever asked once per process: backgrounding
            // and returning walked straight past it, which made the lock decorative.
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    when (event) {
                        androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                            // Remember when we left, so the timeout is measured from here.
                            lockState.lastBackgroundedAt = System.currentTimeMillis()
                        }
                        androidx.lifecycle.Lifecycle.Event.ON_START -> {
                            val current = vm.settings.value
                            if (current.lockEnabled && current.pinHash.isNotBlank()) {
                                locked = com.sarim.khata.security.LockPolicy.shouldLock(
                                    lastInteractionAt = lockState.lastInteractionAt,
                                    lastBackgroundedAt = lockState.lastBackgroundedAt,
                                    now = System.currentTimeMillis(),
                                    timeoutSeconds = current.lockTimeoutSeconds,
                                    lockOnScreenOff = current.lockOnScreenOff,
                                    screenWasOff = lockState.screenWasOff,
                                )
                                lockState.screenWasOff = false
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // Decide once, on first composition, whether a PIN is needed.
            LaunchedEffect(settings.lockEnabled, settings.pinHash) {
                if (settings.lockEnabled && settings.pinHash.isNotBlank()) {
                    val needsLock = com.sarim.khata.security.LockPolicy.shouldLock(
                        lastInteractionAt = lockState.lastInteractionAt,
                        lastBackgroundedAt = lockState.lastBackgroundedAt,
                        now = System.currentTimeMillis(),
                        timeoutSeconds = settings.lockTimeoutSeconds,
                        lockOnScreenOff = settings.lockOnScreenOff,
                        screenWasOff = lockState.screenWasOff,
                    )
                    locked = needsLock || lockState.unlockedAt == 0L
                    lockState.screenWasOff = false
                } else {
                    locked = false
                }
            }

            // While the app lock is on, keep the contents out of screenshots and the
            // recents list.
            if (settings.lockEnabled) {
                window.setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE,
                )
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }

            KhataTheme(settings = settings) {
                // The lock gate. Without this the PIN was stored but never checked, so
                // turning on the lock did nothing at all.
                if (settings.lockEnabled && settings.pinHash.isNotBlank() && locked) {
                    com.sarim.khata.ui.security.LockScreen(
                        error = lockError,
                        onSubmit = { pin ->
                            if (com.sarim.khata.security.AppLock.verifyPin(pin, settings.pinHash)) {
                                lockState.markUnlocked()
                                lockError = null
                                locked = false
                            } else {
                                lockError = "That PIN is not right."
                            }
                        },
                    )
                } else {
                    KhataNavHost(
                        viewModel = vm,
                        settings = settings,
                        snackbarHostState = snackbarHostState,
                        isWide = isWide,
                        onWriteToUri = { uri, text -> writeText(uri, text) },
                        startDestination = if (settings.onboardingDone) Routes.HOME else Routes.ONBOARDING,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val vm = androidx.lifecycle.ViewModelProvider(this)[KhataViewModel::class.java]
        handleIntent(intent, vm)
    }

    private fun handleIntent(intent: Intent?, vm: KhataViewModel) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri: Uri? = intent.data
            // A `khata://` VIEW is a navigation deep link, not a backup file. The nav
            // graph claims it (NavController.handleDeepLink reads this same intent when
            // the graph is created); handing it to the importer would try to open a URI
            // that has no backing document and surface a bogus "could not read" error.
            val isDeepLink = uri?.scheme?.equals("khata", ignoreCase = true) == true
            if (uri != null && !isDeepLink) vm.readUriForImport(uri)
        }
        // Debug-only hooks. These must never exist in a release build: an exported
        // activity that accepts an arbitrary file path would let any app on the device
        // read the whole book out, or overwrite it. R8 also strips the calls in release
        // because the whole block is behind BuildConfig.DEBUG.
        if (BuildConfig.DEBUG) {
            intent?.getStringExtra(EXTRA_DEBUG_IMPORT_PATH)?.let { path ->
                vm.debugImportFromPath(path) { report ->
                    android.util.Log.i("KhataVerify", report)
                    toast(report.take(120))
                }
            }
            intent?.getStringExtra(EXTRA_DEBUG_DUMP_PATH)?.let { path ->
                vm.debugDumpBook(path) { report ->
                    android.util.Log.i("KhataVerify", report)
                }
            }
            if (intent?.getBooleanExtra(EXTRA_DEBUG_SCENARIO, false) == true) {
                vm.debugSettleScenario { report ->
                    android.util.Log.i("KhataVerify", report)
                }
            }
            if (intent?.getBooleanExtra(EXTRA_DEBUG_ITEMS, false) == true) {
                vm.debugItemsScenario { report ->
                    android.util.Log.i("KhataVerify", report)
                }
            }
            intent?.getStringExtra(EXTRA_DEBUG_SHARE_PERSON)?.let { personId ->
                vm.debugShareIntentReport(personId) { report ->
                    android.util.Log.i("KhataVerify", report)
                }
            }
            intent?.getStringExtra(EXTRA_DEBUG_CARD_PATH)?.let { path ->
                val personId = intent.getStringExtra(EXTRA_DEBUG_CARD_PERSON).orEmpty()
                vm.debugRenderCard(personId, path) { report ->
                    android.util.Log.i("KhataVerify", report)
                }
            }
        }
    }

    companion object {
        const val EXTRA_DEBUG_IMPORT_PATH = "com.sarim.khata.DEBUG_IMPORT_PATH"
        const val EXTRA_DEBUG_DUMP_PATH = "com.sarim.khata.DEBUG_DUMP_PATH"
        const val EXTRA_DEBUG_SCENARIO = "com.sarim.khata.DEBUG_SCENARIO"
        const val EXTRA_DEBUG_ITEMS = "com.sarim.khata.DEBUG_ITEMS"
        const val EXTRA_DEBUG_SHARE_PERSON = "com.sarim.khata.DEBUG_SHARE_PERSON"
        const val EXTRA_DEBUG_CARD_PATH = "com.sarim.khata.DEBUG_CARD_PATH"
        const val EXTRA_DEBUG_CARD_PERSON = "com.sarim.khata.DEBUG_CARD_PERSON"
    }

    private fun writeText(uri: Uri, text: String) {
        runCatching {
            contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        }.onSuccess {
            runOnUiThread { toast("Saved") }
        }.onFailure {
            runOnUiThread { toast("Could not save: ${it.message}") }
        }
    }

    private fun toast(message: String) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
    }
}
