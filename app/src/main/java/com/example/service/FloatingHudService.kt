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
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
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
import com.example.engine.TouchScannerEngine
import com.example.model.KeyTriggerBinding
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

    private lateinit var kit: OverlayUiKit
    private var windowManager: WindowManager? = null
    private var rootFrame: FrameLayout? = null
    private var rootParams: WindowManager.LayoutParams? = null
    private var collapsedPill: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null

    // Separate overlay windows
    private var crosshairView: CrosshairOverlayView? = null
    private var targetPinView: TextView? = null
    private var targetPinParams: WindowManager.LayoutParams? = null
    private var floatingKeyView: TextView? = null
    private var floatingKeyParams: WindowManager.LayoutParams? = null

    // Pill views
    private var pillFpsView: TextView? = null
    private var pillTempView: TextView? = null
    private var pillPingView: TextView? = null

    // Square card refs (2 rows x 4 square cards)
    private var panelStatsView: TextView? = null
    private var panelStatusView: TextView? = null
    private var modeCard: OverlayUiKit.SquareCardRefs? = null
    private var boostCard: OverlayUiKit.SquareCardRefs? = null
    private var crosshairCard: OverlayUiKit.SquareCardRefs? = null
    private var triggerCard: OverlayUiKit.SquareCardRefs? = null
    private var keyCard: OverlayUiKit.SquareCardRefs? = null
    private var dndCard: OverlayUiKit.SquareCardRefs? = null
    private var recCard: OverlayUiKit.SquareCardRefs? = null
    private var pingCard: OverlayUiKit.SquareCardRefs? = null

    // Trigger & Key sub-bars
    private var triggerBar: LinearLayout? = null
    private var triggerCpsLabel: TextView? = null
    private var triggerSpamBtn: TextView? = null
    private var keyBar: LinearLayout? = null
    private var keyBindBtn: TextView? = null
    private var keyAccessBtn: TextView? = null
    private var sensQuickRow: LinearLayout? = null
    private var sens15Btn: TextView? = null
    private var sens30Btn: TextView? = null
    private var sens50Btn: TextView? = null

    private var latestProfile = TuningProfile()
    private var boostTextOverride: String? = null
    private var pingTextOverride: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        kit = OverlayUiKit(this)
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
            attachMainOverlay()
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
        TriggerKeyController.stopSpam()
        FloatingHudBus.setRunning(false)
        syncJob?.cancel()
        detachAllWindows()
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

    private fun attachMainOverlay() {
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
            x = kit.dp(10)
            y = kit.dp(88)
        }
        rootParams = params

        val frame = FrameLayout(this)
        val pill = buildCollapsedPill()
        val panel = buildSquareCardPanel()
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
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = kit.boxDrawable("#EA090D16", "#00F0FF", 12f, 1.4f)
            setPadding(kit.dp(9), kit.dp(7), kit.dp(10), kit.dp(7))
        }
        val ffBadge = kit.monoText("FF", 10.5f, "#07090E", bold = true).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00F0FF"))
                cornerRadius = kit.dpF(6f)
            }
            setPadding(kit.dp(6), kit.dp(2), kit.dp(6), kit.dp(2))
        }
        val fpsTv = kit.monoText("60", 11.5f, "#00E676", bold = true).apply {
            setPadding(kit.dp(7), 0, kit.dp(5), 0)
        }
        val tempTv = kit.monoText("34°", 11f, "#FF9E00", bold = true).apply {
            setPadding(0, 0, kit.dp(5), 0)
        }
        val pingTv = kit.monoText("--ms", 10f, "#94A3B8", bold = false)

        pillFpsView = fpsTv
        pillTempView = tempTv
        pillPingView = pingTv

        pill.addView(ffBadge)
        pill.addView(fpsTv)
        pill.addView(tempTv)
        pill.addView(pingTv)
        attachDragAndTap(pill, { rootParams }, { rootFrame }) { setExpandedState(true) }
        return pill
    }

    private fun buildSquareCardPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = kit.boxDrawable("#F20A0F1A", "#00F0FF", 14f, 1.3f)
            setPadding(kit.dp(11), kit.dp(10), kit.dp(11), kit.dp(10))
            layoutParams = FrameLayout.LayoutParams(kit.dp(304), FrameLayout.LayoutParams.WRAP_CONTENT)
        }

        // Top Bar (draggable)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, kit.dp(6))
        }
        val title = kit.monoText("NASH • FREE FIRE VIP", 11.5f, "#00F0FF", bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minBtn = kit.monoText("—", 14f, "#94A3B8", bold = true).apply {
            setPadding(kit.dp(10), kit.dp(2), kit.dp(6), kit.dp(2))
            setOnClickListener { setExpandedState(false) }
        }
        val closeBtn = kit.monoText("✕", 13.5f, "#FF2A5F", bold = true).apply {
            setPadding(kit.dp(8), kit.dp(2), kit.dp(2), kit.dp(2))
            setOnClickListener { stopSelf() }
        }
        header.addView(title)
        header.addView(minBtn)
        header.addView(closeBtn)
        attachDragAndTap(header, { rootParams }, { rootFrame }) {}
        panel.addView(header)

        // Telemetry Strip
        val statsTv = kit.monoText("60 FPS • 34°C • 60Hz • --ms", 10.5f, "#E2E8F0", bold = true).apply {
            background = kit.boxDrawable("#141B29", "#1E293B", 8f)
            gravity = Gravity.CENTER
            setPadding(kit.dp(8), kit.dp(6), kit.dp(8), kit.dp(6))
        }
        panelStatsView = statsTv
        panel.addView(statsTv, matchWrap(8))

        // Row 1 of Square Cards (4 cards)
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val mCard = kit.makeSquareCard("HZ", "MODE", "AUTO") { cyclePerformanceMode() }
        val bCard = kit.makeSquareCard("RAM", "BOOST", "TAP") { runOverlayBoost() }
        val cCard = kit.makeSquareCard("AIM", "TÂM ẢO", "OFF") { toggleCrosshair() }
        val tCard = kit.makeSquareCard("SPAM", "TRIGGER", "OFF") { toggleTriggerMode() }
        modeCard = mCard
        boostCard = bCard
        crosshairCard = cCard
        triggerCard = tCard
        addSquareCardToRow(row1, mCard.container, rightMargin = 6)
        addSquareCardToRow(row1, bCard.container, rightMargin = 6)
        addSquareCardToRow(row1, cCard.container, rightMargin = 6)
        addSquareCardToRow(row1, tCard.container, rightMargin = 0)
        panel.addView(row1, matchWrap(6))

        // Row 2 of Square Cards (4 cards)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val kCard = kit.makeSquareCard("MAP", "KEY PHÍM", "OFF") { toggleKeyMode() }
        val dCard = kit.makeSquareCard("DND", "CHẶN TB", "OFF") { toggleDnd() }
        val rCard = kit.makeSquareCard("MP4", "QUAY", "60FPS") { toggleRecording() }
        val pCard = kit.makeSquareCard("NET", "PING", "--ms") { refreshPing() }
        keyCard = kCard
        dndCard = dCard
        recCard = rCard
        pingCard = pCard
        addSquareCardToRow(row2, kCard.container, rightMargin = 6)
        addSquareCardToRow(row2, dCard.container, rightMargin = 6)
        addSquareCardToRow(row2, rCard.container, rightMargin = 6)
        addSquareCardToRow(row2, pCard.container, rightMargin = 0)
        panel.addView(row2, matchWrap(8))

        // Trigger Target Controls Bar (shown when Trigger ON)
        val tBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = kit.boxDrawable("#131A27", "#FF2A5F", 8f)
            setPadding(kit.dp(8), kit.dp(5), kit.dp(8), kit.dp(5))
            visibility = View.GONE
        }
        val tCpsTv = kit.monoText("T1 • 12/s", 10f, "#F1F5F9", bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minusBtn = kit.makeMiniPill("-", "#CBD5E1") { adjustTriggerCps(-2) }
        val plusBtn = kit.makeMiniPill("+", "#CBD5E1") { adjustTriggerCps(2) }
        val spamBtn = kit.makeMiniPill("SPAM", "#FF2A5F") { toggleTriggerSpam() }
        triggerCpsLabel = tCpsTv
        triggerSpamBtn = spamBtn
        tBar.addView(tCpsTv)
        tBar.addView(minusBtn, wrapWithLeft(4))
        tBar.addView(plusBtn, wrapWithLeft(4))
        tBar.addView(spamBtn, wrapWithLeft(6))
        triggerBar = tBar
        panel.addView(tBar, matchWrap(6))

        // Key Mode Controls Bar (shown when Key Mode ON)
        val kBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = kit.boxDrawable("#131A27", "#7C4DFF", 8f)
            setPadding(kit.dp(8), kit.dp(5), kit.dp(8), kit.dp(5))
            visibility = View.GONE
        }
        val kBind = kit.makeMiniPill("Phím: Vol+", "#00F0FF") { cycleKeyBinding() }
        val kAcc = kit.makeMiniPill("DV Trợ năng", "#FF9E00") {
            runCatching { startActivity(TriggerKeyController.buildAccessibilitySettingsIntent()) }
        }
        keyBindBtn = kBind
        keyAccessBtn = kAcc
        kBar.addView(kBind, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        kBar.addView(kAcc, wrapWithLeft(6))
        keyBar = kBar
        panel.addView(kBar, matchWrap(6))

        // Quick Nebula X/Y Sensitivity Bar (up to 5.00x)
        val sRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val s15 = kit.makeMiniPill("XY 1.5x", "#CBD5E1") { applyQuickSens(1.50f, 1.80f) }
        val s30 = kit.makeMiniPill("XY 3.0x", "#CBD5E1") { applyQuickSens(3.00f, 3.40f) }
        val s50 = kit.makeMiniPill("XY 5.0x", "#CBD5E1") { applyQuickSens(4.50f, 5.00f) }
        sens15Btn = s15
        sens30Btn = s30
        sens50Btn = s50
        sRow.addView(s15, weightParams(6))
        sRow.addView(s30, weightParams(6))
        sRow.addView(s50, weightParams(0))
        sensQuickRow = sRow
        panel.addView(sRow, matchWrap(6))

        val statusTv = kit.monoText("Sẵn sàng • Giữ nút FF để kéo", 9.5f, "#00E676", bold = false)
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
                ScreenRecorderBus.state,
                TriggerKeyController.isSpamming,
                TriggerKeyController.serviceConnected
            ) { snap, prof, rec, spamming, accConnected ->
                OverlayUiSnapshot(snap, prof, rec, spamming, accConnected)
            }.collect { state ->
                val snap = state.snap
                val prof = state.prof
                val rec = state.rec
                latestProfile = prof

                TriggerKeyController.keyModeEnabled = prof.keyModeEnabled
                TriggerKeyController.activeBinding = prof.keyBinding
                TriggerKeyController.targetCps = prof.triggerCps
                updateTargetScreenCoords(prof)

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
                val pingTxt = if (snap.pingMs >= 0) "${snap.pingMs}ms" else "--"
                pillPingView?.text = pingTxt

                panelStatsView?.text = String.format(
                    Locale.US,
                    "%d FPS • %.0f°C • %dHz • %s • %d%%",
                    snap.currentFps,
                    snap.temperatureCelsius,
                    snap.activeRefreshRateHz.roundToInt(),
                    pingTxt,
                    snap.batteryPercent
                )

                // Style 8 Square Cards
                kit.styleSquareCard(modeCard, true, "#00F0FF", prof.targetHzMode.shortLabel)
                kit.styleSquareCard(boostCard, boostTextOverride != null, "#FF9E00", boostTextOverride ?: "TỐI ƯU")
                kit.styleSquareCard(crosshairCard, prof.crosshairEnabled, "#00F0FF", if (prof.crosshairEnabled) prof.crosshairStyle.label else "OFF")
                kit.styleSquareCard(triggerCard, prof.triggerEnabled, "#FF2A5F", if (state.spamming) "SPAMMING" else if (prof.triggerEnabled) "${prof.triggerCps}/s" else "OFF")
                kit.styleSquareCard(keyCard, prof.keyModeEnabled, "#7C4DFF", if (prof.keyModeEnabled) prof.keyBinding.label else "OFF")
                kit.styleSquareCard(dndCard, prof.dndEnabled, "#FF9E00", if (prof.dndEnabled) "BẬT" else "OFF")
                val recStateText = if (rec.isRecording) String.format(Locale.US, "%02d:%02d", rec.elapsedSeconds / 60, rec.elapsedSeconds % 60) else "${prof.recordTargetFps}FPS"
                kit.styleSquareCard(recCard, rec.isRecording, "#FF2A5F", recStateText)
                kit.styleSquareCard(pingCard, snap.pingMs in 1..60, "#00E676", pingTextOverride ?: pingTxt)

                // Sub-bars
                triggerBar?.visibility = if (prof.triggerEnabled) View.VISIBLE else View.GONE
                triggerCpsLabel?.text = "T1 • ${prof.triggerCps}/s"
                triggerSpamBtn?.text = if (state.spamming) "DỪNG" else "SPAM"
                triggerSpamBtn?.setTextColor(Color.parseColor(if (state.spamming) "#00E676" else "#FF2A5F"))

                keyBar?.visibility = if (prof.keyModeEnabled) View.VISIBLE else View.GONE
                keyBindBtn?.text = prof.keyBinding.label
                keyAccessBtn?.text = if (state.accConnected) "Trợ năng: OK" else "Bật Trợ năng"
                keyAccessBtn?.setTextColor(Color.parseColor(if (state.accConnected) "#00E676" else "#FF9E00"))

                // Quick sens highlights
                sens15Btn?.setTextColor(Color.parseColor(if (prof.sensitivityY < 2.3f) "#00F0FF" else "#CBD5E1"))
                sens30Btn?.setTextColor(Color.parseColor(if (prof.sensitivityY in 2.3f..4.0f) "#00F0FF" else "#CBD5E1"))
                sens50Btn?.setTextColor(Color.parseColor(if (prof.sensitivityY > 4.0f) "#00F0FF" else "#CBD5E1"))

                syncCrosshairWindow(prof)
                syncTargetPinWindow(prof, state.spamming)
                syncFloatingKeyWindow(prof, state.spamming)
            }
        }
    }

    private fun updateTargetScreenCoords(prof: TuningProfile) {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager?.defaultDisplay?.getRealMetrics(dm)
        val w = dm.widthPixels.coerceAtLeast(720)
        val h = dm.heightPixels.coerceAtLeast(1280)
        TriggerKeyController.targetScreenX = prof.triggerNormX * w
        TriggerKeyController.targetScreenY = prof.triggerNormY * h
    }

    private fun syncCrosshairWindow(prof: TuningProfile) {
        if (!Settings.canDrawOverlays(this)) return
        if (!prof.crosshairEnabled) {
            crosshairView?.let { runCatching { windowManager?.removeView(it) } }
            crosshairView = null
            return
        }
        val view = crosshairView ?: CrosshairOverlayView(this).also { v ->
            val sz = kit.dp(64)
            val lp = WindowManager.LayoutParams(
                sz,
                sz,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            crosshairView = v
            runCatching { windowManager?.addView(v, lp) }
        }
        view.updateConfig(prof.crosshairStyle, prof.crosshairColor.argb.toInt(), prof.crosshairSizeDp)
    }

    private fun syncTargetPinWindow(prof: TuningProfile, isSpamming: Boolean) {
        if (!Settings.canDrawOverlays(this)) return
        if (!prof.triggerEnabled) {
            targetPinView?.let { runCatching { windowManager?.removeView(it) } }
            targetPinView = null
            targetPinParams = null
            return
        }
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager?.defaultDisplay?.getRealMetrics(dm)
        val screenW = dm.widthPixels.coerceAtLeast(720)
        val screenH = dm.heightPixels.coerceAtLeast(1280)

        val pin = targetPinView ?: kit.monoText("T1", 11f, "#FFFFFF", bold = true).also { v ->
            v.gravity = Gravity.CENTER
            val sizePx = kit.dp(42)
            val lp = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (prof.triggerNormX * screenW - sizePx / 2f).roundToInt()
                y = (prof.triggerNormY * screenH - sizePx / 2f).roundToInt()
            }
            targetPinParams = lp
            targetPinView = v
            attachPinDrag(v, lp, sizePx, screenW, screenH)
            runCatching { windowManager?.addView(v, lp) }
        }
        pin.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (isSpamming) "#88FF2A5F" else "#5500F0FF"))
            setStroke(kit.dp(2f), Color.parseColor(if (isSpamming) "#FF2A5F" else "#00F0FF"))
        }
    }

    private fun syncFloatingKeyWindow(prof: TuningProfile, isSpamming: Boolean) {
        if (!Settings.canDrawOverlays(this)) return
        if (!prof.keyModeEnabled) {
            floatingKeyView?.let { runCatching { windowManager?.removeView(it) } }
            floatingKeyView = null
            floatingKeyParams = null
            return
        }
        val btn = floatingKeyView ?: kit.monoText("K1", 12f, "#00F0FF", bold = true).also { v ->
            v.gravity = Gravity.CENTER
            val sizePx = kit.dp(46)
            val lp = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = kit.dp(16)
                y = kit.dp(240)
            }
            floatingKeyParams = lp
            floatingKeyView = v
            attachDragAndTap(v, { floatingKeyParams }, { floatingKeyView }) {
                TriggerKeyController.toggleSpam(applicationContext)
            }
            runCatching { windowManager?.addView(v, lp) }
        }
        btn.background = kit.boxDrawable(
            bgHex = if (isSpamming) "#66FF2A5F" else "#CC0B101B",
            strokeHex = if (isSpamming) "#FF2A5F" else "#7C4DFF",
            radiusDp = 10f,
            strokeDp = 1.6f
        )
        btn.setTextColor(Color.parseColor(if (isSpamming) "#FFFFFF" else "#00F0FF"))
    }

    private fun setExpandedState(expand: Boolean) {
        collapsedPill?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
    }

    private fun cyclePerformanceMode() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val all = RefreshRateMode.entries
        val next = all[(latestProfile.targetHzMode.ordinal + 1) % all.size]
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(targetHzMode = next) }
            val snap = TelemetryBus.snapshot.value
            val hz = NashNativeEngine.computeAdaptiveTargetHz(
                next,
                snap.temperatureCelsius,
                latestProfile.thermalCeilingC,
                snap.maxSupportedHz,
                latestProfile.smartAntiLagEnabled
            )
            val ok = NashAppContainer.shizuku(applicationContext).applyFreeFireProfile(
                latestProfile.selectedEdition,
                snap.brandType,
                hz,
                next,
                latestProfile.renderScale
            )
            panelStatusView?.text = "${next.title}: ${hz.toInt()}Hz ${if (ok) "(Shizuku)" else ""}"
        }
    }

    private fun runOverlayBoost() {
        SoundFxEngine.playBoostEngage(latestProfile.soundFxEnabled)
        boostTextOverride = "..."
        serviceScope.launch {
            val report = NashAppContainer.turboBoost(applicationContext)
                .runSmartTurboBoost(TelemetryBus.snapshot.value, latestProfile)
            boostTextOverride = "+${report.freedRamMb}M"
            panelStatusView?.text = "+${report.freedRamMb}MB RAM • ${report.targetHz}Hz"
            delay(1800L)
            boostTextOverride = null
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

    private fun toggleTriggerMode() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val next = !latestProfile.triggerEnabled
        if (!next) TriggerKeyController.stopSpam()
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile {
                it.copy(triggerEnabled = next)
            }
        }
        panelStatusView?.text = if (next) "Kéo nút T1 vào điểm muốn spam" else "Đã tắt Trigger Target"
    }

    private fun adjustTriggerCps(delta: Int) {
        val next = (latestProfile.triggerCps + delta).coerceIn(2, 25)
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(triggerCps = next) }
        }
    }

    private fun toggleTriggerSpam() {
        if (!TriggerKeyController.serviceConnected.value &&
            NashAppContainer.shizuku(applicationContext).state.value.isUserServiceBound.not()
        ) {
            panelStatusView?.text = "Cần bật Dịch vụ Trợ năng hoặc Shizuku"
            runCatching { startActivity(TriggerKeyController.buildAccessibilitySettingsIntent()) }
            return
        }
        val active = TriggerKeyController.toggleSpam(applicationContext)
        panelStatusView?.text = if (active) "Đang spam T1 (${latestProfile.triggerCps}/s)" else "Đã dừng spam T1"
    }

    private fun toggleKeyMode() {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        val next = !latestProfile.keyModeEnabled
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(keyModeEnabled = next) }
        }
        panelStatusView?.text = if (next) "Key Mode BẬT • Chạm K1 hoặc phím âm lượng" else "Key Mode TẮT"
    }

    private fun cycleKeyBinding() {
        val all = KeyTriggerBinding.entries
        val next = all[(latestProfile.keyBinding.ordinal + 1) % all.size]
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile { it.copy(keyBinding = next) }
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
        pingTextOverride = "..."
        serviceScope.launch {
            val ms = TelemetryBus.refreshPingNow()
            pingTextOverride = if (ms >= 0) "${ms}ms" else "ERR"
            panelStatusView?.text = if (ms >= 0) "Ping: ${ms}ms" else "Không có mạng"
            delay(1500L)
            pingTextOverride = null
        }
    }

    private fun applyQuickSens(x: Float, y: Float) {
        SoundFxEngine.playTacticalClick(latestProfile.soundFxEnabled)
        serviceScope.launch {
            NashAppContainer.repository(applicationContext).updateProfile {
                it.copy(sensitivityX = x, sensitivityY = y, touchCurveType = TouchCurveType.EXPONENTIAL)
            }
            val (ok, ptr) = TouchScannerEngine.applySystemTouchSensitivity(
                applicationContext,
                latestProfile.selectedEdition,
                x,
                y,
                latestProfile.touchSamplingBoost
            )
            panelStatusView?.text = "XY ${x}/${y} • Ptr $ptr ${if (ok) "(Shizuku)" else ""}"
        }
    }

    private fun detachAllWindows() {
        rootFrame?.let { runCatching { windowManager?.removeView(it) } }
        rootFrame = null
        crosshairView?.let { runCatching { windowManager?.removeView(it) } }
        crosshairView = null
        targetPinView?.let { runCatching { windowManager?.removeView(it) } }
        targetPinView = null
        floatingKeyView?.let { runCatching { windowManager?.removeView(it) } }
        floatingKeyView = null
    }

    private fun attachPinDrag(
        pin: View,
        lp: WindowManager.LayoutParams,
        sizePx: Int,
        screenW: Int,
        screenH: Int
    ) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        pin.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = lp.x
                    initY = lp.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = (initX + (ev.rawX - touchX)).roundToInt().coerceIn(0, screenW - sizePx)
                    lp.y = (initY + (ev.rawY - touchY)).roundToInt().coerceIn(0, screenH - sizePx)
                    runCatching { windowManager?.updateViewLayout(pin, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val normX = ((lp.x + sizePx / 2f) / screenW).coerceIn(0.05f, 0.95f)
                    val normY = ((lp.y + sizePx / 2f) / screenH).coerceIn(0.05f, 0.95f)
                    TriggerKeyController.targetScreenX = normX * screenW
                    TriggerKeyController.targetScreenY = normY * screenH
                    serviceScope.launch {
                        NashAppContainer.repository(applicationContext).updateProfile {
                            it.copy(triggerNormX = normX, triggerNormY = normY)
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun attachDragAndTap(
        target: View,
        getParams: () -> WindowManager.LayoutParams?,
        getWindowView: () -> View?,
        onTap: () -> Unit
    ) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        target.setOnTouchListener { _, ev ->
            val p = getParams() ?: return@setOnTouchListener false
            val wView = getWindowView() ?: return@setOnTouchListener false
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
                    runCatching { windowManager?.updateViewLayout(wView, p) }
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

    private fun addSquareCardToRow(row: LinearLayout, card: View, rightMargin: Int) {
        val lp = LinearLayout.LayoutParams(0, kit.dp(62), 1f).apply {
            this.rightMargin = kit.dp(rightMargin)
        }
        row.addView(card, lp)
    }

    private fun matchWrap(bottom: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = kit.dp(bottom) }
    }

    private fun weightParams(right: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            rightMargin = kit.dp(right)
        }
    }

    private fun wrapWithLeft(left: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = kit.dp(left) }
    }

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

    private data class OverlayUiSnapshot(
        val snap: com.example.model.TelemetrySnapshot,
        val prof: TuningProfile,
        val rec: com.example.model.RecorderState,
        val spamming: Boolean,
        val accConnected: Boolean
    )
}
