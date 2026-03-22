package com.comma4.companion.hotspot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class HotspotAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var retryCount = 0
    private val maxRetries = 10
    private val retryDelayMs = 300L

    private val retryRunnable = Runnable {
        if (!pendingToggle) return@Runnable
        val root = rootInActiveWindow ?: run {
            scheduleRetry()
            return@Runnable
        }
        tryToggleHotspot(root)
    }

    private fun scheduleRetry() {
        if (!pendingToggle) return
        retryCount++
        if (retryCount <= maxRetries) {
            Log.d(TAG, "Switch not found, retrying ($retryCount/$maxRetries)")
            handler.postDelayed(retryRunnable, retryDelayMs)
        } else {
            Log.d(TAG, "Max retries reached, giving up")
            pendingToggle = false
            retryCount = 0
        }
    }

    override fun onServiceConnected() {
        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout = 200
        }
        serviceInfo = info
        instance = this
        Log.d(TAG, "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!pendingToggle) return
        if (event?.packageName != "com.android.settings") return

        val root = rootInActiveWindow ?: return
        tryToggleHotspot(root)
    }

    private fun tryToggleHotspot(root: AccessibilityNodeInfo) {
        if (!pendingToggle) return
        val shouldEnable = pendingAction == Action.ENABLE

        // Samsung: find the switchbar container (id: sesl_switchbar_container)
        // This is the clickable row with the "Mobile Hotspot" on/off switch
        val switchBarContainer = findNodeById(root, "com.android.settings:id/sesl_switchbar_container")
        if (switchBarContainer != null) {
            // Find the actual switch inside to check its state
            val switchWidget = findNodeById(root, "com.android.settings:id/sesl_switchbar_switch")
            val isChecked = switchWidget?.isChecked ?: false

            if (isChecked != shouldEnable) {
                Log.d(TAG, "Samsung switchbar found (checked=$isChecked), clicking container to ${if (shouldEnable) "enable" else "disable"}")
                switchBarContainer.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                onToggleSuccess(shouldEnable, toggled = true)
            } else {
                Log.d(TAG, "Hotspot already ${if (isChecked) "on" else "off"}")
                onToggleSuccess(shouldEnable, toggled = false)
            }
            return
        }

        // Generic Android: find any Switch widget
        val switches = findNodes(root) { node ->
            node.className?.toString() == "android.widget.Switch" && node.isCheckable
        }

        for (sw in switches) {
            val isChecked = sw.isChecked
            if (isChecked != shouldEnable) {
                Log.d(TAG, "Found switch (checked=$isChecked), clicking")
                // Try clicking the switch itself first
                if (sw.isClickable) {
                    sw.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } else {
                    // Samsung switches are not clickable — click the parent container
                    var parent = sw.parent
                    while (parent != null) {
                        if (parent.isClickable) {
                            parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            break
                        }
                        parent = parent.parent
                    }
                }
                onToggleSuccess(shouldEnable, toggled = true)
            } else {
                onToggleSuccess(shouldEnable, toggled = false)
            }
            return
        }

        // Switch not found yet — settings page may still be loading, schedule retry
        scheduleRetry()
    }

    private fun onToggleSuccess(enabled: Boolean, toggled: Boolean) {
        pendingToggle = false
        retryCount = 0
        handler.removeCallbacks(retryRunnable)
        notifyResult(enabled, toggled)
    }

    private fun notifyResult(enabled: Boolean, toggled: Boolean) {
        Handler(Looper.getMainLooper()).postDelayed({
            if (toggled) {
                HotspotManager.instance?.onHotspotToggled(enabled)
            } else {
                HotspotManager.instance?.onHotspotAlreadyInState(enabled)
            }
            // Go back to our app after toggling
            performGlobalAction(GLOBAL_ACTION_BACK)
        }, 500)
    }

    private fun findNodeById(root: AccessibilityNodeInfo, id: String): AccessibilityNodeInfo? {
        val nodes = root.findAccessibilityNodeInfosByViewId(id)
        return nodes?.firstOrNull()
    }

    private fun findNodes(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): List<AccessibilityNodeInfo> {
        val results = mutableListOf<AccessibilityNodeInfo>()
        findNodesRecursive(root, predicate, results)
        return results
    }

    private fun findNodesRecursive(
        node: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean,
        results: MutableList<AccessibilityNodeInfo>
    ) {
        if (predicate(node)) {
            results.add(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findNodesRecursive(child, predicate, results)
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
        pendingToggle = false
        retryCount = 0
        handler.removeCallbacks(retryRunnable)
    }

    override fun onDestroy() {
        handler.removeCallbacks(retryRunnable)
        instance = null
        super.onDestroy()
    }

    enum class Action { ENABLE, DISABLE }

    companion object {
        private const val TAG = "HotspotA11yService"
        var instance: HotspotAccessibilityService? = null
            private set
        var pendingToggle = false
        var pendingAction = Action.ENABLE

        fun requestToggle(enable: Boolean) {
            pendingAction = if (enable) Action.ENABLE else Action.DISABLE
            pendingToggle = true
        }

        fun isRunning(): Boolean = instance != null
    }
}
