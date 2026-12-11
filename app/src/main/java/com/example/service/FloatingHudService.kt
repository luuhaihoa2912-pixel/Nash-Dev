package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.engine.SoundFxEngine
import com.example.engine.TelemetryBus
import com.example.model.ThermalStatusLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

object FloatingHudBus {
    private val _isRunning = MutableStateFlow(false)
    val isRunning = _isRunning.asStateFlow()

    private val _quickBoostTrigger = MutableStateFlow(0L)
    val quickBoostTrigger = _quickBoostTrigger.asStateFlow()

    internal fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    internal fun emitQuickBoost() {
        _quickBoostTrigger.value = System.currentTimeMillis()
    }
}

class FloatingHudService : Service() {

    companion object {
        private const val CHANNEL_ID = "nash_floating_hud_channel"
        private const val NOTIFICATION_ID = 7701
        const val ACTION_STOP = "com.example.action.STOP_FLOATING_HUD"

        fun start(context: Context) {
            val intent = Intent(context, FloatingHudService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingHudService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var fpsTextView: TextView? = null
    private var tempTextView: TextView? = null
    private var hzTextView: TextView? = null
    private var boostButtonView: TextView? = null
    private var isCollapsed = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        TelemetryBus.start(applicationContext)
        FloatingHudBus.setRunning(true)
        if (Settings.canDrawOverlays(this)) {
            attachOverlayWindow()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        FloatingHudBus.setRunning(false)
        collectJob?.cancel()
        detachOverlayWindow()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun attachOverlayWindow() {
        if (rootView != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 28
            y = 140
        }

        val density = resources.displayMetrics.density
        val padH = (12 * density).roundToInt()
        val padV = (8 * density).roundToInt()

        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#E60B0F17"))
            setStroke((1.5f * density).roundToInt(), Color.parseColor("#00F0FF"))
            cornerRadius = 6f * density
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(padH, padV, padH, padV)
        }

        val brandLabel = TextView(this).apply {
            text = "NASH"
            setTextColor(Color.parseColor("#00F0FF"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, (8 * density).roundToInt(), 0)
        }

        val fpsView = TextView(this).apply {
            text = "60 FPS"
            setTextColor(Color.parseColor("#00E676"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, (8 * density).roundToInt(), 0)
        }

        val tempView = TextView(this).apply {
            text = "34.5C"
            setTextColor(Color.parseColor("#FF9E00"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, (8 * density).roundToInt(), 0)
        }

        val hzView = TextView(this).apply {
            text = "90Hz"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, (8 * density).roundToInt(), 0)
        }

        val boostBtnBg = GradientDrawable().apply {
            setColor(Color.parseColor("#2600F0FF"))
            setStroke((1f * density).roundToInt(), Color.parseColor("#00F0FF"))
            cornerRadius = 4f * density
        }
        val boostBtn = TextView(this).apply {
            text = "BOOST"
            setTextColor(Color.parseColor("#00F0FF"))
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            background = boostBtnBg
            setPadding(
                (7 * density).roundToInt(),
                (4 * density).roundToInt(),
                (7 * density).roundToInt(),
                (4 * density).roundToInt()
            )
            setOnClickListener {
                SoundFxEngine.playBoostEngage(true)
                FloatingHudBus.emitQuickBoost()
                text = "SYNCED"
                postDelayed({ text = "BOOST" }, 1400L)
            }
        }

        val closeBtn = TextView(this).apply {
            text = "X"
            setTextColor(Color.parseColor("#FF2A5F"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding((8 * density).roundToInt(), (2 * density).roundToInt(), (2 * density).roundToInt(), (2 * density).roundToInt())
            setOnClickListener { stopSelf() }
        }

        container.addView(brandLabel)
        container.addView(fpsView)
        container.addView(tempView)
        container.addView(hzView)
        container.addView(boostBtn)
        container.addView(closeBtn)

        // Draggable + Tap to collapse/expand details
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager?.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        isCollapsed = !isCollapsed
                        val vis = if (isCollapsed) View.GONE else View.VISIBLE
                        hzView.visibility = vis
                        boostBtn.visibility = vis
                        closeBtn.visibility = vis
                    }
                    true
                }
                else -> false
            }
        }

        rootView = container
        fpsTextView = fpsView
        tempTextView = tempView
        hzTextView = hzView
        boostButtonView = boostBtn

        runCatching { windowManager?.addView(container, params) }

        collectJob = serviceScope.launch {
            TelemetryBus.snapshot.collect { snap ->
                fpsTextView?.text = "${snap.currentFps} FPS"
                fpsTextView?.setTextColor(
                    when {
                        snap.currentFps >= 55 -> Color.parseColor("#00E676")
                        snap.currentFps >= 40 -> Color.parseColor("#FF9E00")
                        else -> Color.parseColor("#FF2A5F")
                    }
                )
                tempTextView?.text = String.format(java.util.Locale.US, "%.1f°C", snap.temperatureCelsius)
                tempTextView?.setTextColor(
                    when (snap.thermalStatus) {
                        ThermalStatusLevel.NOMINAL -> Color.parseColor("#00F0FF")
                        ThermalStatusLevel.WARM -> Color.parseColor("#FF9E00")
                        ThermalStatusLevel.THROTTLED -> Color.parseColor("#FF2A5F")
                    }
                )
                hzTextView?.text = "${snap.activeRefreshRateHz.roundToInt()}Hz"
            }
        }
    }

    private fun detachOverlayWindow() {
        rootView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootView = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.hud_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingHudService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.hud_notification_title))
            .setContentText(getString(R.string.hud_notification_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openAppIntent)
            .addAction(0, "Tắt HUD", stopIntent)
            .setOngoing(true)
            .build()
    }
}
