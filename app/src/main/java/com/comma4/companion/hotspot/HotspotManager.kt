package com.comma4.companion.hotspot

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class HotspotState {
    OFF, TURNING_ON, ON, TURNING_OFF, UNKNOWN
}

class HotspotManager(private val context: Context) {

    private val _state = MutableStateFlow(HotspotState.UNKNOWN)
    val state: StateFlow<HotspotState> = _state

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    /**
     * Enable hotspot. Uses accessibility service to auto-toggle if available,
     * otherwise falls back to just opening settings.
     */
    fun enableHotspot(): Boolean {
        // Strategy 1: Accessibility service (auto-tap the switch)
        if (HotspotAccessibilityService.isRunning()) {
            HotspotAccessibilityService.requestToggle(enable = true)
            openHotspotSettings()
            _state.value = HotspotState.TURNING_ON
            return true
        }

        // Strategy 2: Reflection-based tethering API
        if (tryStartTethering()) {
            _state.value = HotspotState.TURNING_ON
            return true
        }

        // Fallback: just open settings
        openHotspotSettings()
        return false
    }

    /**
     * Disable hotspot.
     */
    fun disableHotspot(): Boolean {
        if (HotspotAccessibilityService.isRunning()) {
            HotspotAccessibilityService.requestToggle(enable = false)
            openHotspotSettings()
            _state.value = HotspotState.TURNING_OFF
            return true
        }

        if (tryStopTethering()) {
            _state.value = HotspotState.TURNING_OFF
            return true
        }

        openHotspotSettings()
        return false
    }

    /**
     * Called by the accessibility service when toggle succeeds.
     */
    fun onHotspotToggled(enabled: Boolean) {
        _state.value = if (enabled) HotspotState.ON else HotspotState.OFF
        _message.value = if (enabled) "Hotspot enabled" else "Hotspot disabled"
    }

    /**
     * Called by the accessibility service when hotspot is already in the desired state.
     */
    fun onHotspotAlreadyInState(enabled: Boolean) {
        _state.value = if (enabled) HotspotState.ON else HotspotState.OFF
        _message.value = if (enabled) "Hotspot is already on" else "Hotspot is already off"
    }

    /**
     * Opens the hotspot/tethering settings page directly.
     */
    fun openHotspotSettings() {
        // Try intents from most specific to least specific
        val intents = listOf(
            // Samsung-specific hotspot activity
            Intent().apply {
                setClassName("com.android.settings", "com.android.settings.wifi.mobileap.WifiApSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Samsung One UI 6+ / Android 14+
            Intent().apply {
                setClassName("com.android.settings", "com.samsung.android.settings.wifi.mobileap.WifiApSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Samsung tethering settings
            Intent().apply {
                setClassName("com.android.settings", "com.android.settings.TetherSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Generic Android hotspot intent
            Intent("com.android.settings.WIFI_TETHERING_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Standard tethering settings
            Intent("android.settings.TETHERING_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // Last resort
            Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in intents) {
            try {
                context.startActivity(intent)
                Log.d(TAG, "Opened hotspot settings via: ${intent.component ?: intent.action}")
                return
            } catch (_: Exception) {
                continue
            }
        }

        _message.value = "Could not open hotspot settings"
    }

    /**
     * Open the accessibility settings so the user can enable our service.
     */
    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        _message.value = "Enable 'Comma 4 Companion' in Accessibility settings"
    }

    private fun tryStartTethering(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val callbackClass = Class.forName("android.net.ConnectivityManager\$OnStartTetheringCallback")
            val startMethod = cm.javaClass.getDeclaredMethod(
                "startTethering",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                callbackClass,
                Handler::class.java
            )
            val callback = java.lang.reflect.Proxy.newProxyInstance(
                callbackClass.classLoader,
                arrayOf(callbackClass)
            ) { _, method, _ ->
                when (method.name) {
                    "onTetheringStarted" -> {
                        _state.value = HotspotState.ON
                        _message.value = "Hotspot enabled"
                    }
                    "onTetheringFailed" -> {
                        _state.value = HotspotState.OFF
                        _message.value = "Failed to enable hotspot"
                    }
                }
                null
            }
            startMethod.invoke(cm, 0, false, callback, Handler(Looper.getMainLooper()))
            true
        } catch (e: Exception) {
            Log.d(TAG, "Programmatic tethering not available: ${e.message}")
            false
        }
    }

    private fun tryStopTethering(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val stopMethod = cm.javaClass.getDeclaredMethod(
                "stopTethering",
                Int::class.javaPrimitiveType
            )
            stopMethod.invoke(cm, 0)
            _state.value = HotspotState.OFF
            _message.value = "Hotspot disabled"
            true
        } catch (e: Exception) {
            Log.d(TAG, "Programmatic stop not available: ${e.message}")
            false
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    companion object {
        private const val TAG = "HotspotManager"

        var instance: HotspotManager? = null
            private set

        fun init(context: Context): HotspotManager {
            return instance ?: HotspotManager(context.applicationContext).also { instance = it }
        }
    }
}
