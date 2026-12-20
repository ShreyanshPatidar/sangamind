package com.sangamind.heyassistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * After a wake phrase opens Claude or Gemini, presses that app's voice button so it starts
 * listening without a tap. Once you leave the app, it tells the listener to start again.
 * It only looks at the screen of the app it just opened.
 */
class VoiceButtonService : AccessibilityService() {

    override fun onServiceConnected() {
        Hub.accessibilityOn = true
        // Android binds this service on its own after a reboot; use that to bring listening back.
        if (Hub.enabled(this) && Hub.listener == null) {
            runCatching { startForegroundService(Intent(this, ListenService::class.java)) }
                .onFailure { Log.w(ListenService.TAG, "could not restart listening after boot", it) }
        }
    }

    override fun onDestroy() { Hub.accessibilityOn = false; super.onDestroy() }
    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val waiting = Hub.waitingFor
        if (waiting != null && pkg == waiting.pkg) {
            if (Hub.pressArmed() && press(waiting)) Hub.disarm()
            return
        }
        if (Assistant.entries.any { it.pkg == pkg }) return
        // Left the assistant for another real app: listen again.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            pkg != "com.android.systemui" && pkg != packageName && !Hub.pressArmed()
        ) Hub.listener?.resume()
    }

    private fun press(a: Assistant): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = find(root, a) ?: return false
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) target = target.parent
        if (target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) {
            Log.i(ListenService.TAG, "pressed ${a.label} voice button"); return true
        }
        val r = Rect().also { node.getBoundsInScreen(it) }
        val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        return dispatchGesture(
            GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 60)).build(), null, null)
    }

    private fun find(n: AccessibilityNodeInfo, a: Assistant): AccessibilityNodeInfo? {
        if (a.isVoiceButton(n.contentDescription, n.text)) return n
        for (i in 0 until n.childCount) n.getChild(i)?.let { c -> find(c, a)?.let { return it } }
        return null
    }
}
