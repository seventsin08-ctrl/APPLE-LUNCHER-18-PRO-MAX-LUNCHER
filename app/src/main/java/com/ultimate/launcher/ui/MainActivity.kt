package com.ultimate.launcher.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ultimate.launcher.core.CrashGuard
import com.ultimate.launcher.data.db.Containers
import com.ultimate.launcher.data.db.ItemEntity
import com.ultimate.launcher.data.db.ItemType
import com.ultimate.launcher.system.DynamicIslandService
import com.ultimate.launcher.ui.home.LauncherHost
import com.ultimate.launcher.ui.home.LauncherRoot
import com.ultimate.launcher.ui.home.LauncherViewModel
import com.ultimate.launcher.ui.onboarding.Onboarding
import com.ultimate.launcher.ui.settings.PinDialogActivity
import com.ultimate.launcher.ui.settings.SettingsActivity
import com.ultimate.launcher.ui.standby.StandByActivity
import com.ultimate.launcher.ui.tools.ToolsActivity
import com.ultimate.launcher.ui.widgets.WidgetProviderEntry
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity(), LauncherHost {
    private val vm: LauncherViewModel by viewModels()
    private var imageCallback: ((Uri) -> Unit)? = null
    private var permCallback: ((Boolean) -> Unit)? = null
    private var authSuccess: (() -> Unit)? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { imageCallback?.invoke(it) }; imageCallback = null }
    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> permCallback?.invoke(r.values.all { it }); permCallback = null }
    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> vm.onWidgetBound(r.resultCode == RESULT_OK) }
    private val configureWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> vm.onWidgetConfigured(r.resultCode == RESULT_OK) }
    private val pinAuth = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == RESULT_OK) authSuccess?.invoke(); authSuccess = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        vm.host = this
        val safe = CrashGuard.inSafeMode(this)
        vm.g.automation.onOpenStandby = { openStandBy() }
        setContent {
            val s by vm.settings.collectAsStateWithLifecycle()
            if (!s.onboardingDone) Onboarding(vm) else LauncherRoot(vm, safe)
        }
        handlePinRequest(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home while already on the home screen.
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) vm.goHome()
        handlePinRequest(intent)
    }

    override fun onStart() {
        super.onStart()
        vm.g.widgets.startListening()
        vm.g.apps.reload()
        lifecycleScope.launch { vm.g.automation.evaluate() }
        if (vm.settings.value.islandEnabled) DynamicIslandService.start(this)
    }

    override fun onStop() {
        super.onStop()
        vm.g.widgets.stopListening()
        vm.cancelDrag()
        val s = vm.settings.value
        if (s.autoBackup && System.currentTimeMillis() - s.lastAutoBackup > 24 * 3_600_000L) {
            vm.g.scope.launch {
                runCatching { vm.g.backup.saveLocal("auto") }
                vm.g.settings.update { it.copy(lastAutoBackup = System.currentTimeMillis()) }
            }
        }
    }

    /** Accepts "Add to Home screen" requests for pinned shortcuts from other apps. */
    private fun handlePinRequest(intent: Intent?) {
        if (intent?.action != LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT) return
        val la = getSystemService(LauncherApps::class.java)
        val req = runCatching { la.getPinItemRequest(intent) }.getOrNull() ?: return
        val info = req.shortcutInfo ?: return
        if (req.isValid && req.accept()) {
            lifecycleScope.launch {
                vm.g.layout.addWidget(
                    ItemEntity(type = ItemType.SHORTCUT, container = Containers.DESKTOP, packageName = info.`package`, shortcutId = info.id, className = info.activity?.className ?: "", userSerial = vm.g.apps.serialFor(info.userHandle), title = info.shortLabel?.toString()),
                    vm.currentPageId,
                )
            }
        }
    }

    // ---------------------------------------------------------------- LauncherHost

    override fun startIntent(intent: Intent, bounds: Rect?) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).also { if (bounds != null) it.sourceBounds = bounds }) }
            .onFailure { toast("No app can handle this action") }
    }

    override fun requestWidgetBind(appWidgetId: Int, entry: WidgetProviderEntry) {
        bindWidget.launch(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, entry.info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, entry.user),
        )
    }

    override fun requestWidgetConfigure(appWidgetId: Int) {
        val info = vm.g.widgets.info(appWidgetId) ?: return vm.onWidgetConfigured(true)
        runCatching {
            configureWidget.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(info.configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }.onFailure {
            // Some providers only allow configuration through the host API.
            runCatching { vm.g.widgets.host.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0, 4711, null) }.onFailure { vm.onWidgetConfigured(true) }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 4711) vm.onWidgetConfigured(resultCode == RESULT_OK)
    }

    /** Device biometrics / screen lock, or the launcher PIN as fallback. Never a fake prompt. */
    override fun authenticate(reason: String, onSuccess: () -> Unit) {
        val s = vm.settings.value
        val bm = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canBio = s.biometricEnabled && bm.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        when {
            canBio -> {
                val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                })
                prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(reason).setAllowedAuthenticators(authenticators).build())
            }
            s.hasPin -> { authSuccess = onSuccess; pinAuth.launch(Intent(this, PinDialogActivity::class.java).putExtra("reason", reason)) }
            else -> onSuccess() // No lock configured: nothing to protect with.
        }
    }

    override fun pickImage(onPicked: (Uri) -> Unit) {
        imageCallback = onPicked
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    override fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun requestPermissions(perms: Array<String>, onResult: (Boolean) -> Unit) {
        permCallback = onResult
        this.perms.launch(perms)
    }

    override fun openSettings(section: String?) { startActivity(Intent(this, SettingsActivity::class.java).putExtra("section", section)) }
    override fun openTools(tab: String?) { startActivity(Intent(this, ToolsActivity::class.java).putExtra("tab", tab)) }
    override fun openStandBy() { startActivity(Intent(this, StandByActivity::class.java)) }

    override fun setWindowBlur(radius: Int) {
        if (Build.VERSION.SDK_INT >= 31) runCatching { window.setBackgroundBlurRadius(radius) }
    }

    override fun onDestroy() { if (vm.host === this) vm.host = null; super.onDestroy() }
}
