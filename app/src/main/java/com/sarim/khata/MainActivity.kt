package com.sarim.khata

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sarim.khata.ui.KhataNavHost
import com.sarim.khata.ui.KhataViewModel
import com.sarim.khata.ui.Routes
import com.sarim.khata.ui.theme.KhataTheme

/**
 * The single activity.
 *
 * It also handles the two ways another app can hand Khata data: opening a `.json`
 * or `.csv` backup, and sharing text in to prefill an entry.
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val vm = androidx.lifecycle.ViewModelProvider(this)[KhataViewModel::class.java]
        handleIntent(intent, vm)
    }

    private fun handleIntent(intent: Intent?, vm: KhataViewModel) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val uri: Uri? = intent.data
                if (uri != null) vm.readUriForImport(uri)
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) vm.say("Shared text received: ${text.take(40)}")
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                if (!text.isNullOrBlank()) vm.say("Text received: ${text.take(40)}")
            }
        }
        // A debug-only hook so an automated run can import a file by path and
        // report the resulting balances without any UI interaction.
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
