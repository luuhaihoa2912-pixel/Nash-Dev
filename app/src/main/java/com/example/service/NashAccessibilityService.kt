package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.example.engine.NashAppContainer
import com.example.model.KeyTriggerBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

object TriggerKeyController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var spamJob: Job? = null

    private val _serviceConnected = MutableStateFlow(false)
    val serviceConnected = _serviceConnected.asStateFlow()

    private val _isSpamming = MutableStateFlow(false)
    val isSpamming = _isSpamming.asStateFlow()

    @Volatile
    var keyModeEnabled: Boolean = false

    @Volatile
    var activeBinding: KeyTriggerBinding = KeyTriggerBinding.VOLUME_UP

    @Volatile
    var targetScreenX: Float = 540f

    @Volatile
    var targetScreenY: Float = 1200f

    @Volatile
    var targetCps: Int = 12

    private var serviceRef: WeakReference<NashAccessibilityService>? = null

    internal fun attach(service: NashAccessibilityService) {
        serviceRef = WeakReference(service)
        _serviceConnected.value = true
    }

    internal fun detach() {
        stopSpam()
        serviceRef = null
        _serviceConnected.value = false
    }

    fun buildAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun fireSingleTap(context: Context) {
        val x = targetScreenX
        val y = targetScreenY
        val svc = serviceRef?.get()
        if (svc != null) {
            svc.dispatchTap(x, y, 22L)
        } else {
            scope.launch {
                NashAppContainer.shizuku(context).tapScreen(x.toInt(), y.toInt())
            }
        }
    }

    fun toggleSpam(context: Context): Boolean {
        return if (_isSpamming.value) {
            stopSpam()
            false
        } else {
            startSpam(context)
            true
        }
    }

    fun startSpam(context: Context) {
        if (_isSpamming.value) return
        _isSpamming.value = true
        val appCtx = context.applicationContext
        spamJob?.cancel()
        spamJob = scope.launch {
            while (isActive && _isSpamming.value) {
                val cps = targetCps.coerceIn(1, 25)
                val intervalMs = (1000L / cps).coerceAtLeast(38L)
                val x = targetScreenX
                val y = targetScreenY
                val svc = serviceRef?.get()
                if (svc != null) {
                    svc.dispatchTap(x, y, 18L)
                } else {
                    NashAppContainer.shizuku(appCtx).tapScreen(x.toInt(), y.toInt())
                }
                delay(intervalMs)
            }
        }
    }

    fun stopSpam() {
        _isSpamming.value = false
        spamJob?.cancel()
        spamJob = null
    }
}

class NashAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        TriggerKeyController.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window content inspection disabled for zero-lag & privacy
    }

    override fun onInterrupt() {
        TriggerKeyController.stopSpam()
    }

    override fun onDestroy() {
        TriggerKeyController.detach()
        super.onDestroy()
    }

    fun dispatchTap(xPx: Float, yPx: Float, durationMs: Long = 20L) {
        val path = Path().apply {
            moveTo(xPx.coerceAtLeast(1f), yPx.coerceAtLeast(1f))
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        runCatching { dispatchGesture(gesture, null, null) }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!TriggerKeyController.keyModeEnabled) {
            return super.onKeyEvent(event)
        }
        val matchesBinding = when (TriggerKeyController.activeBinding) {
            KeyTriggerBinding.VOLUME_UP -> event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            KeyTriggerBinding.VOLUME_DOWN -> event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
            KeyTriggerBinding.FLOATING_KEY -> false
        }
        if (!matchesBinding) {
            return super.onKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            TriggerKeyController.toggleSpam(applicationContext)
        }
        return true
    }
}
