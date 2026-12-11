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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.QuickRecordActivity
import com.example.R
import com.example.engine.DndController
import com.example.engine.NashAppContainer
import com.example.engine.NashNativeEngine
import com.example.engine.SoundFxEngine
import com.example.engine.TelemetryBus
import com.example.model.CrosshairColorPreset
import com.example.model.CrosshairStyle
import com.example.model.RefreshRateMode
import com.example.model.ThermalStatusLevel
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object FloatingHudBus {
    private val _isRunning = MutableStateFlow(false)
    val isRunning = _isRunning.asStateFlow()

    internal fun setRunning(running: Boolean) {
        _isRunning.value = running
    }
}

class FloatingHudService : Service() {

    companion object {
        private const val CHANNEL_ID = "nash_floating_hud_channel"
        private const val NOTIFICATION_ID = 7701
        const val ACTION_STOP = "com.example.action.STOP_FLOATING_HUD"
        const val EXTRA_START_EXPANDED = "start_expanded"

        fun start(context: Context, startExpanded: Boolean = false) {
            val intent = Intent(context, FloatingHudService::class.java).apply {
                putExtra(EXTRA_START_EXPANDED, startExpanded)
            }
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
    private var syncJob: Job? = null
    private var timerJob: Job? = null

    private var windowManager: WindowManager? = null
    private var rootFrame: FrameLayout? = null
    private var rootParams: WindowManager.LayoutParams? = null
    private var collapsedPill: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null

    // Crosshair separate non-touchable centered window
    private var crosshairView: CrosshairOverlayView? = null
    private var crosshairParams: WindowManager.LayoutParams? = null

    // Pill views
    private var pillFpsView: TextView? = null
    private var pillTempView: TextView? = null
    private var pillPingView: TextView? = null

    // Expanded panel views
    private var panelStatsView: TextView? = null
    private var panelStatusView: TextView? = null
    private var modeChips: Map<RefreshRateMode, TextView> = emptyMap()
    private var boostTile: TextView? = null
    private var crosshairTile: TextView? = null
    private var dndTile: TextView? = null
    private var recTile: TextView? = null
    private var pingTile: TextView? = null
    private var antiLagTile: TextView? = null
    private var crosshairConfigRow: LinearLayout? = null
    private var styleChip: TextView? = null
    private var colorChip: TextView? = null
    private var sizeChip: TextView? = null
    private var timerTextView: TextView? = null
    private var timerToggleBtn: TextView? = null

    private var isExpanded = false
    private var matchTimerRunning = false
    private var matchTimerSec = 0
    private var latestProfile = TuningProfile()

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
        NashAppContainer.shizuku(applicationContext).register()
        FloatingHudBus.setRunning(true)

        if (Settings.canDrawOverlays(this)) {
            attachWindows()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.getBooleanExtra(EXTRA_START_EXPANDED, false) == true) {
            setExpandedState(true)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        FloatingHudBus.setRunning(false)
        syncJob?.cancel()
        timerJob?.cancel()
        detachWindows()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun overlayLayoutType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun attachWindows() {
        if (rootFrame != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayLayoutType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(10)
            y = dp(90)
        }
        rootParams = params

        val frame = FrameLayout(this)
        val pill = buildCollapsedPill()
        val panel = buildExpandedPanel()
        panel.visibility = View.GONE

        frame.addView(pill)
        frame.addView(panel)
        rootFrame = frame
        collapsedPill = pill
        expandedPanel = panel

        runCatching { windowManager?.addView(frame, params) }
        startObservingState()
    }

    private fun buildCollapsedPill(): LinearLayout {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#EA090D16"))
            setStroke(dp(1.5f), Color.parseColor("#00F0FF"))
            cornerRadius = dpF(16f)
        }
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }

        val ffBadge = makeMonoText("FF", 11f, "#07090E", bold = true).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00F0FF"))
                cornerRadius = dpF(6f)
            }
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        val fpsTv = makeMonoText("60", 12f, "#00E676", bold = true).apply {
            setPadding(dp(7), 0, dp(5), 0)
        }
        val tempTv = makeMonoText("34°", 11f, "#FF9E00", bold = true).apply {
            setPadding(0, 0, dp(5), 0)
        }
        val pingTv = makeMonoText("--ms", 10f, "#94A3B8", bold = false)

        pillFpsView = fpsTv
        pillTempView = tempTv
        pillPingView = pingTv

        pill.addView(ffBadge)
        pill.addView(fpsTv)
        pill.addView(tempTv)
        pill.addView(pingTv)

        attachDragAndTap(pill) { setExpandedState(true) }
        return pill
    }

    private fun buildExpandedPanel(): LinearLayout {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#F20B101B"))
            setStroke(dp(1.2f), Color.parseColor("#00F0FF"))
            cornerRadius = dpF(14f)
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg
            setPadding(dp(12), dp(10), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(dp(296), FrameLayout.LayoutParams.WRAP_CONTENT)
        }

        // Header (also draggable)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val title = makeMonoText("FREE FIRE • VIP", 12f, "#00F0FF", bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minBtn = makeHeaderAction("—", "#94A3B8") { setExpandedState(false) }
        val closeBtn = makeHeaderAction("✕", "#FF2A5F") { stopSelf() }
        header.addView(title)
        header.addView(minBtn)
        header.addView(closeBtn)
        attachDragAndTap(header) {}
        panel.addView(header)

        // Live telemetry bar
        val stats = makeMonoText("60 FPS • 34.0°C • 60Hz • --ms", 11f, "#E2E8F0", bold = true).apply {
            background = boxDrawable("#141B29", "#1E293B", 8f)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        panelStatsView = stats
        panel.addView(stats, matchWrapParams(bottom = 8))

        // Mode switcher: ECO / SMART / BEAST
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val modes = mutableMapOf<RefreshRateMode, TextView>()
        RefreshRateMode.entries.forEachIndexed { idx, mode ->
            val chip = makeChipButton(mode.shortLabel) { applyPerformanceMode(mode) }
            modes[mode] = chip
            modeRow.addView(chip, weightParams(right = if (idx < 2) 6 else 0))
        }
        modeChips = modes
        panel.addView(modeRow, matchWrapParams(bottom = 8))

        // VIP Quick Action Grid (2x3)
        val gridRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bTile = makeGridTile("Boost RAM") { runOverlayBoost() }
        val cTile = makeGridTile("Tâm Ảo") { toggleCrosshair() }
        val dTile = makeGridTile("Chặn TB") { toggleDnd() }
        boostTile = bTile
        crosshairTile = cTile
        dndTile = dTile
        gridRow1.addView(bTile, weightParams(right = 6))
        gridRow1.addView(cTile, weightParams(right = 6))
        gridRow1.addView(dTile, weightParams())
        panel.addView(gridRow1, matchWrapParams(bottom = 6))

        val gridRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val rTile = makeGridTile("Quay MP4") { toggleRecording() }
        val pTile = makeGridTile("Đo Ping") { refreshPing() }
        val aTile = makeGridTile("Chống Nóng") { toggleAntiLag() }
        recTile = rTile
        pingTile = pTile
        antiLagTile = aTile
        gridRow2.addView(rTile, weightParams(right = 6))
        gridRow2.addView(pTile, weightParams(right = 6))
        gridRow2.addView(aTile, weightParams())
        panel.addView(gridRow2, matchWrapParams(bottom = 8))

        // Crosshair quick controls (visible when crosshair ON)
        val chRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val sChip = makeChipButton("Chữ Thập") { cycleCrosshairStyle() }
        val colChip = makeChipButton("Cyan") { cycleCrosshairColor() }
        val szChip = makeChipButton("18dp") { cycleCrosshairSize() }
        styleChip = sChip
        colorChip = colChip
        sizeChip = szChip
        chRow.addView(sChip, weightParams(right = 6))
        chRow.addView(colChip, weightParams(right = 6))
        chRow.addView(szChip, weightParams())
        crosshairConfigRow = chRow
        panel.addView(chRow, matchWrapParams(bottom = 8))

        // Free Fire Aim Presets Row
        val aimRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        aimRow.addView(makeChipButton("Kéo Tâm") {
            applyAimPreset(1.45f, 1.85f, TouchCurveType.EXPONENTIAL, "Preset Kéo Tâm FF")
        }, weightParams(right = 6))
        aimRow.addView(makeChipButton("Cân Bằng") {
            applyAimPreset(1.25f, 1.25f, TouchCurveType.LINEAR, "Preset Cân Bằng")
        }, weightParams(right = 6))
        aimRow.addView(makeChipButton("AWM") {
            applyAimPreset(0.95f, 0.90f, TouchCurveType.SNIPER, "Preset AWM")
        }, weightParams())
        panel.addView(aimRow, matchWrapParams(bottom = 8))

        // Match Timer Row
        val timerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = boxDrawable("#141B29", "#1E293B", 8f)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val tLabel = makeMonoText("Bo Timer  00:00", 11f, "#CBD5E1", bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tToggle = makeMiniAction("Bắt đầu", "#00F0FF") { toggleMatchTimer() }
        val tReset = makeMiniAction("Reset", "#94A3B8") { resetMatchTimer() }
        timerTextView = tLabel
        timerToggleBtn = tToggle
        timerRow.addView(tLabel)
        timerRow.addView(tToggle)
        timerRow.addView(tReset)
        panel.addView(timerRow, matchWrapParams(bottom = 6))

        // Action status line
        val statusTv = makeMonoText("Sẵn sàng • Chạm để tùy chỉnh", 10f, "#00E676", bold = false)
        panelStatusView = statusTv
        panel.addView(statusTv)

        return panel
    }

    private fun startObservingState() {
        val repo = NashAppContainer.repository(applicationContext)
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            combine(
                TelemetryBus.snapshot,
                repo.profileFlow,
                ScreenRecorderBus.state
            ) { snap, prof, rec -> Triple(snap, prof, rec) }.collect { (snap, prof, rec) ->
                latestProfile = prof

                // Update pill
                pillFpsView?.text = "${snap.currentFps}"
                pillFpsView?.setTextColor(
                    when {
                        snap.currentFps >= 55 -> Color.parseColor("#00E676")
                        snap.currentFps >= 40 -> Color.parseColor("#FF9E00")
                        else -> Color.parseColor("#FF2A5F")
                    }
                )
                pillTempView?.text = "${snap.temperatureCelsius.roundToInt()}°"
                pillTempView?.setTextColor(
                    when (snap.thermalStatus) {
                        ThermalStatusLevel.NOMINAL -> Color.parseColor("#00F0FF")
                        ThermalStatusLevel.WARM -> Color.parseColor("#FF9E00")
                        ThermalStatusLevel.THROTTLED -> Color.parseColor("#FF2A5F")
                    }
                )
                pillPingView?.text = if (snap.pingMs >= 0) "${snap.pingMs}ms" else "--"

                // Update expanded telemetry
                val pingTxt = if (snap.pingMs >= 0) "${snap.pingMs}ms" else "--ms"
                panelStatsView?.text = String.format(
                    Locale.US,
                    "%d FPS • %.1f°C • %dHz • %s • %d%%",
                    snap.currentFps,
                    snap.temperatureCelsius,
                    snap.activeRefreshRateHz.roundToInt(),
                    pingTxt,
                    snap.batteryPercent
                )

                // Mode chips
                modeChips.forEach { (mode, tv) ->
                    val selected = prof.targetHzMode == mode
                    styleToggleChip(tv, selected, "#00F0FF")
                }

                // Grid tile states
                styleToggleChip(crosshairTile, prof.crosshairEnabled, "#00F0FF")
                styleToggleChip(dndTile, prof.dndEnabled, "#FF9E00")
                styleToggleChip(antiLagTile, prof.smartAntiLagEnabled, "#00E676")
                if (rec.isRecording) {
                    val m = rec.elapsedSeconds / 60
                    val s = rec.elapsedSeconds % 60
                    recTile?.text = String.format(Locale.US, "Dừng %02d:%02d", m, s)
                    styleToggleChip(recTile, true, "#FF2A5F")
                } else {
                    recTile?.text = "Quay MP4"
                    styleToggleChip(recTile, false, "#FF2A5F")
                }

                // Crosshair sub-row + overlay window
                crosshairConfigRow?.visibility = if (prof.crosshairEnabled) View.VISIBLE else View.GONE
                styleChip?.text = prof.crosshairStyle.label
                colorChip?.text = prof.crosshairColor.label
                sizeChip?.text = "${prof.crosshairSizeDp}dp"
                syncCrosshairWindow(prof)
            }
        }
    }

    private fun syncCrosshairWindow(prof: TuningProfile) {
        if (!Settings.canDrawOverlays(this)) return
        if (!prof.crosshairEnabled) {
            crosshairView?.let { runCatching { windowManager?.removeView(it) } }
            crosshairView = null
            crosshairParams = null
            return
        }
        val view = crosshairView ?: CrosshairOverlayView(this).also { v ->
            val sizePx = dp(64)
            val lp = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            crosshairParams = lp
            crosshairView = v
            runCatching { windowManager?.addView(v, lp) }
        }
        view.updateConfig(
            newStyle = prof.crosshairStyle,
            argb = prof.crosshairColor.argb.toInt(),
            sizeDp = prof.crosshairSizeDp
        )
    }

    private fun setExpandedState(expand: Boolean) {
        isExpanded = expand
        collapsedPill?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
    }

    private fun applyPerformanceMode(mode: RefreshRateMode) {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        serviceScope.launch {
            val repo = NashAppContainer.repository(applicationContext)
            repo.updateProfile { it.copy(targetHzMode = mode) }
            val snap = TelemetryBus.snapshot.value
            val targetHz = NashNativeEngine.computeAdaptiveTargetHz(
                mode = mode,
                currentTempC = snap.temperatureCelsius,
                thermalCeilingC = latestProfile.thermalCeilingC,
                maxHardwareHz = snap.maxSupportedHz,
                smartAntiLag = latestProfile.smartAntiLagEnabled
            )
            val shizukuOk = NashAppContainer.shizuku(applicationContext).applyFreeFireProfile(
                edition = latestProfile.selectedEdition,
                brand = snap.brandType,
                targetHz = targetHz,
                mode = mode,
                renderScale = latestProfile.renderScale
            )
            panelStatusView?.text = "${mode.title}: ${targetHz.toInt()}Hz ${if (shizukuOk) "(Shizuku)" else "(HUD)"}"
        }
    }

    private fun runOverlayBoost() {
        SoundFxEngine.playBoostEngage(latestProfile.soundFxEnabled)
        boostTile?.text = "Đang tối ưu..."
        serviceScope.launch {
            val report = NashAppContainer.turboBoost(applicationContext)
                .runSmartTurboBoost(TelemetryBus.snapshot.value, latestProfile)
            boostTile?.text = "+${report.freedRamMb}MB"
            panelStatusView?.text = "Giải phóng ${report.freedRamMb}MB • ${report.targetHz}Hz"
            delay(1800L)
            boostTile?.text = "Boost RAM"
        }
    }

    private fun toggleCrosshair() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile {
                it.copy(crosshairEnabled = !it.crosshairEnabled)
            }
        }
    }

    private fun cycleCrosshairStyle() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val all = CrosshairStyle.entries
        val next = all[(latestProfile.crosshairStyle.ordinal + 1) % all.size]
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(crosshairStyle = next) }
        }
    }

    private fun cycleCrosshairColor() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val all = CrosshairColorPreset.entries
        val next = all[(latestProfile.crosshairColor.ordinal + 1) % all.size]
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(crosshairColor = next) }
        }
    }

    private fun cycleCrosshairSize() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val sizes = listOf(14, 18, 24, 30)
        val idx = sizes.indexOf(latestProfile.crosshairSizeDp)
        val next = sizes[(idx + 1) % sizes.size]
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(crosshairSizeDp = next) }
        }
    }

    private fun toggleDnd() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        if (!DndController.hasPolicyAccess(this)) {
            panelStatusView?.text = "Cấp quyền Không làm phiền..."
            runCatching { startActivity(DndController.buildPolicyAccessIntent()) }
            return
        }
        val next = !latestProfile.dndEnabled
        DndController.setGamingDnd(this, next)
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(dndEnabled = next) }
        }
        panelStatusView?.text = if (next) "Đã bật Chặn Thông Báo" else "Đã tắt Chặn Thông Báo"
    }

    private fun toggleRecording() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        if (ScreenRecorderBus.state.value.isRecording) {
            ScreenRecordService.stopRecording(applicationContext)
            panelStatusView?.text = "Đã lưu video Movies/NASH_DEV"
        } else {
            QuickRecordActivity.launch(applicationContext)
        }
    }

    private fun refreshPing() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        pingTile?.text = "Đang đo..."
        serviceScope.launch {
            val ms = TelemetryBus.refreshPingNow()
            pingTile?.text = if (ms >= 0) "${ms}ms" else "Lỗi mạng"
            panelStatusView?.text = if (ms >= 0) "Ping hiện tại: ${ms}ms" else "Không có kết nối mạng"
            delay(1800L)
            pingTile?.text = "Đo Ping"
        }
    }

    private fun toggleAntiLag() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val next = !latestProfile.smartAntiLagEnabled
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile {
                it.copy(smartAntiLagEnabled = next)
            }
        }
        panelStatusView?.text = if (next) "Thermal Guard: BẬT" else "Thermal Guard: TẮT"
    }

    private fun applyAimPreset(x: Float, y: Float, curve: TouchCurveType, msg: String) {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile {
                it.copy(sensitivityX = x, sensitivityY = y, touchCurveType = curve)
            }
        }
        panelStatusView?.text = msg
    }

    private fun toggleMatchTimer() {
        matchTimerRunning = !matchTimerRunning
        timerToggleBtn?.text = if (matchTimerRunning) "Dừng" else "Chạy"
        if (matchTimerRunning) {
            timerJob?.cancel()
            timerJob = serviceScope.launch {
                while (isActive && matchTimerRunning) {
                    delay(1000L)
                    matchTimerSec++
                    updateTimerText()
                }
            }
        } else {
            timerJob?.cancel()
        }
    }

    private fun resetMatchTimer() {
        matchTimerRunning = false
        timerJob?.cancel()
        matchTimerSec = 0
        timerToggleBtn?.text = "Bắt đầu"
        updateTimerText()
    }

    private fun updateTimerText() {
        val m = matchTimerSec / 60
        val s = matchTimerSec % 60
        timerTextView?.text = String.format(Locale.US, "Bo Timer  %02d:%02d", m, s)
    }

    private fun detachWindows() {
        rootFrame?.let { runCatching { windowManager?.removeView(it) } }
        rootFrame = null
        crosshairView?.let { runCatching { windowManager?.removeView(it) } }
        crosshairView = null
    }

    private fun attachDragAndTap(target: View, onTap: () -> Unit) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        target.setOnTouchListener { _, ev ->
            val p = rootParams ?: return@setOnTouchListener false
            val frame = rootFrame ?: return@setOnTouchListener false
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = p.x
                    initY = p.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - touchX).roundToInt()
                    val dy = (ev.rawY - touchY).roundToInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    p.x = initX + dx
                    p.y = initY + dy
                    runCatching { windowManager?.updateViewLayout(frame, p) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onTap()
                    true
                }
                else -> false
            }
        }
    }

    private fun makeMonoText(text: String, sizeSp: Float, hex: String, bold: Boolean): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(Color.parseColor(hex))
            typeface = Typeface.MONOSPACE
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    }

    private fun makeHeaderAction(label: String, hex: String, onClick: () -> Unit): TextView {
        return makeMonoText(label, 14f, hex, bold = true).apply {
            setPadding(dp(10), dp(4), dp(4), dp(4))
            setOnClickListener { onClick() }
        }
    }

    private fun makeMiniAction(label: String, hex: String, onClick: () -> Unit): TextView {
        return makeMonoText(label, 10f, hex, bold = true).apply {
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener { onClick() }
        }
    }

    private fun makeChipButton(label: String, onClick: () -> Unit): TextView {
        return makeMonoText(label, 10f, "#CBD5E1", bold = true).apply {
            gravity = Gravity.CENTER
            background = boxDrawable("#161D2B", "#2A364B", 8f)
            setPadding(dp(6), dp(8), dp(6), dp(8))
            setOnClickListener { onClick() }
        }
    }

    private fun makeGridTile(label: String, onClick: () -> Unit): TextView {
        return makeMonoText(label, 10f, "#E2E8F0", bold = true).apply {
            gravity = Gravity.CENTER
            background = boxDrawable("#161D2B", "#2A364B", 9f)
            setPadding(dp(4), dp(11), dp(4), dp(11))
            setOnClickListener { onClick() }
        }
    }

    private fun styleToggleChip(tv: TextView?, active: Boolean, activeHex: String) {
        tv ?: return
        tv.background = boxDrawable(
            bgHex = if (active) "#24" + activeHex.removePrefix("#") else "#161D2B",
            strokeHex = if (active) activeHex else "#2A364B",
            radiusDp = 8f
        )
        tv.setTextColor(Color.parseColor(if (active) activeHex else "#CBD5E1"))
    }

    private fun boxDrawable(bgHex: String, strokeHex: String, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            setStroke(dp(1f), Color.parseColor(strokeHex))
            cornerRadius = dpF(radiusDp)
        }
    }

    private fun matchWrapParams(bottom: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(bottom) }
    }

    private fun weightParams(right: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            rightMargin = dp(right)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).roundToInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.hud_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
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
            .addAction(0, "Tắt Overlay", stopIntent)
            .setOngoing(true)
            .build()
    }
}
