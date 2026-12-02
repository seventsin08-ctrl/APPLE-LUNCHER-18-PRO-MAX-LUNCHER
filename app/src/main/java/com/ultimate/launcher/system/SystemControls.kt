package com.ultimate.launcher.system

import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wrapper around public Android APIs used by Control Center and widgets. Each control either
 * changes the setting directly through a documented API (with the needed permission) or opens
 * the matching Android settings panel. Nothing is faked: [ControlSupport] tells the UI which.
 */
class SystemControls(private val context: Context) {
    enum class ControlSupport { DIRECT, NEEDS_PERMISSION, SETTINGS_PANEL, UNAVAILABLE }

    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val location = context.getSystemService(LocationManager::class.java)
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)

    private val _torch = MutableStateFlow(false)
    val torch: StateFlow<Boolean> = _torch.asStateFlow()
    private var torchCameraId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == torchCameraId) _torch.value = enabled }
    }

    init {
        torchCameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id -> cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
        if (torchCameraId != null) runCatching { cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) }
    }

    // ---------------- flashlight (direct, no permission) ----------------
    val hasFlash get() = torchCameraId != null
    fun setTorch(on: Boolean): Boolean = runCatching { cameraManager.setTorchMode(torchCameraId ?: return false, on); true }.getOrDefault(false)
    fun toggleTorch() = setTorch(!_torch.value)

    // ---------------- volume (direct) ----------------
    fun volume(stream: Int = AudioManager.STREAM_MUSIC): Float = audio.getStreamVolume(stream).toFloat() / audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    fun setVolume(fraction: Float, stream: Int = AudioManager.STREAM_MUSIC) {
        runCatching { audio.setStreamVolume(stream, (fraction * audio.getStreamMaxVolume(stream)).toInt(), 0) }
    }
    fun ringerMode() = audio.ringerMode

    // ---------------- brightness (needs WRITE_SETTINGS) ----------------
    fun canWriteSettings() = Settings.System.canWrite(context)
    fun brightness(): Float = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)
    fun isAutoBrightness(): Boolean = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC }.getOrDefault(false)
    fun setBrightness(fraction: Float): Boolean {
        if (!canWriteSettings()) return false
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (fraction.coerceIn(0.01f, 1f) * 255).toInt())
            true
        }.getOrDefault(false)
    }
    fun setAutoBrightness(on: Boolean) = canWriteSettings() && runCatching {
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, if (on) 1 else 0); true
    }.getOrDefault(false)

    // ---------------- rotation lock (needs WRITE_SETTINGS) ----------------
    fun autoRotate(): Boolean = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1 }.getOrDefault(true)
    fun setAutoRotate(on: Boolean): Boolean = canWriteSettings() && runCatching {
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 1 else 0); true
    }.getOrDefault(false)
    fun writeSettingsIntent() = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // ---------------- Do Not Disturb (needs notification policy access) ----------------
    fun hasDndAccess() = nm.isNotificationPolicyAccessGranted
    fun isDnd() = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
    fun setDnd(on: Boolean): Boolean = hasDndAccess() && runCatching {
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL); true
    }.getOrDefault(false)
    fun dndAccessIntent() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // ---------------- read-only states (toggling opens the system panel) ----------------
    fun isWifiOn() = runCatching { wifi.isWifiEnabled }.getOrDefault(false)
    fun isBluetoothOn(): Boolean = runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)
    fun isAirplane() = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    fun isMobileData(): Boolean = runCatching {
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    }.getOrDefault(false)
    fun isOnline(): Boolean = runCatching { connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true }.getOrDefault(false)
    fun networkLabel(): String = runCatching {
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return "Offline"
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
    }.getOrDefault("Unknown")
    fun isLocationOn() = runCatching { location.isLocationEnabled }.getOrDefault(false)
    fun isNfcOn(): Boolean? = runCatching { context.getSystemService(NfcManager::class.java)?.defaultAdapter?.isEnabled }.getOrNull()
    fun isPowerSave() = power.isPowerSaveMode
    fun isDarkUi() = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    // ---------------- battery ----------------
    fun batteryLevel(): Int = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    fun isCharging(): Boolean = context.getSystemService(BatteryManager::class.java).isCharging

    // ---------------- settings panels ----------------
    fun panel(id: String): Intent {
        val i = when (id) {
            "wifi" -> Intent(Settings.Panel.ACTION_WIFI)
            "internet" -> Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            "nfc" -> Intent(Settings.Panel.ACTION_NFC)
            "volume" -> Intent(Settings.Panel.ACTION_VOLUME)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "airplane" -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            "battery_saver" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            "hotspot" -> Intent("android.settings.TETHER_SETTINGS")
            "location" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            "vpn" -> Intent(Settings.ACTION_VPN_SETTINGS)
            "cast" -> Intent(Settings.ACTION_CAST_SETTINGS)
            "display" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "night" -> Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS)
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "dnd" -> Intent("android.settings.ZEN_MODE_SETTINGS")
            "data" -> Intent(Settings.ACTION_DATA_USAGE_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun open(intent: Intent): Boolean = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
        .getOrElse { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); false }.getOrDefault(false) }

    fun openPanel(id: String) = open(panel(id))

    // ---------------- quick app intents ----------------
    fun cameraIntent() = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    fun timerIntent() = Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_SKIP_UI, false)
    fun alarmsIntent() = Intent(AlarmClock.ACTION_SHOW_ALARMS)
    fun calculatorIntent(): Intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
    fun canResolve(i: Intent) = context.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY) != null

    // ---------------- device lock via device admin (user-consented) ----------------
    val adminComponent get() = ComponentName(context, LockAdminReceiver::class.java)
    fun isLockAdmin() = dpm.isAdminActive(adminComponent)
    fun lockNow(): Boolean = isLockAdmin() && runCatching { dpm.lockNow(); true }.getOrDefault(false)
    fun lockAdminIntent(): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Allows the launcher to lock the screen when you use the double-tap (or other) lock gesture. It cannot read or erase data.")
    fun removeLockAdmin() = runCatching { dpm.removeActiveAdmin(adminComponent) }

    // ---------------- multitasking (device-dependent) ----------------
    fun supportsFreeform(): Boolean = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT) ||
        Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1

    fun splitScreenIntentFlags() = Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK

    fun freeformOptions(bounds: Rect) = ActivityOptions.makeBasic().setLaunchBounds(bounds).toBundle()

    // ---------------- haptics ----------------
    fun haptic(strength: Int) {
        if (strength <= 0) return
        runCatching {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
            val effect = if (strength >= 2) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK
            v.vibrate(VibrationEffect.createPredefined(effect))
        }
    }
}
