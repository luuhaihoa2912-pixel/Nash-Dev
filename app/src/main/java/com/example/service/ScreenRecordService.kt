package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodecInfo
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.model.RecordResolution
import com.example.model.RecorderState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ScreenRecorderBus {
    private val _state = MutableStateFlow(RecorderState())
    val state = _state.asStateFlow()

    internal fun update(transform: (RecorderState) -> RecorderState) {
        _state.update(transform)
    }
}

class ScreenRecordService : Service() {

    companion object {
        private const val CHANNEL_ID = "nash_screen_recorder_channel"
        private const val NOTIFICATION_ID = 7702
        const val ACTION_START = "com.example.action.START_SCREEN_RECORD"
        const val ACTION_STOP = "com.example.action.STOP_SCREEN_RECORD"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_FPS = "target_fps"
        const val EXTRA_BITRATE_MBPS = "bitrate_mbps"
        const val EXTRA_WIDTH = "rec_width"
        const val EXTRA_HEIGHT = "rec_height"
        const val EXTRA_MIC_AUDIO = "mic_audio"

        fun startRecording(
            context: Context,
            resultCode: Int,
            data: Intent,
            fps: Int,
            bitrateMbps: Int,
            resolution: RecordResolution,
            micAudio: Boolean
        ) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_FPS, fps)
                putExtra(EXTRA_BITRATE_MBPS, bitrateMbps)
                putExtra(EXTRA_WIDTH, resolution.width)
                putExtra(EXTRA_HEIGHT, resolution.height)
                putExtra(EXTRA_MIC_AUDIO, micAudio)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var encoderThread: HandlerThread? = null
    private var encoderHandler: Handler? = null
    private var timerJob: Job? = null
    private var mediaProjection: MediaProjection? = null
    private var mediaRecorder: MediaRecorder? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var outputUri: Uri? = null
    private var outputPfd: ParcelFileDescriptor? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            encoderHandler?.post { stopAndRelease() } ?: stopAndRelease()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        encoderThread = HandlerThread("NashRecEncoder", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply {
            start()
            encoderHandler = Handler(looper)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            encoderHandler?.post { stopAndRelease() } ?: stopAndRelease()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (intent?.action == ACTION_START) {
            val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }

            if (resultCode == Activity.RESULT_OK && resultData != null) {
                val fps = intent.getIntExtra(EXTRA_FPS, 60)
                val bitrateMbps = intent.getIntExtra(EXTRA_BITRATE_MBPS, 14)
                val width = intent.getIntExtra(EXTRA_WIDTH, 1920)
                val height = intent.getIntExtra(EXTRA_HEIGHT, 1080)
                val mic = intent.getBooleanExtra(EXTRA_MIC_AUDIO, false)
                encoderHandler?.post {
                    beginCapture(resultCode, resultData, fps, bitrateMbps, width, height, mic)
                }
            } else {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun beginCapture(
        resultCode: Int,
        resultData: Intent,
        fps: Int,
        bitrateMbps: Int,
        width: Int,
        height: Int,
        micAudio: Boolean
    ) {
        runCatching {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpm.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("MediaProjection không khả dụng")
            mediaProjection = projection
            projection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "NASH_DEV_${fps}FPS_$timestamp.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/NASH_DEV")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Không tạo được file MP4")
            outputUri = uri
            val pfd = resolver.openFileDescriptor(uri, "rw")
                ?: throw IllegalStateException("Không mở được bộ ghi")
            outputPfd = pfd

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            // Align to 16px macroblock boundary for zero-copy hardware H.264 DMA encoding
            val metrics = resources.displayMetrics
            val isPortrait = metrics.heightPixels >= metrics.widthPixels
            val rawW = if (isPortrait) minOf(width, height) else maxOf(width, height)
            val rawH = if (isPortrait) maxOf(width, height) else minOf(width, height)
            val recW = ((rawW / 16) * 16).coerceAtLeast(480)
            val recH = ((rawH / 16) * 16).coerceAtLeast(480)

            recorder.apply {
                if (micAudio) {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                }
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(pfd.fileDescriptor)
                setVideoSize(recW, recH)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        setVideoEncodingProfileLevel(
                            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh,
                            MediaCodecInfo.CodecProfileLevel.AVCLevel41
                        )
                    }
                }
                if (micAudio) {
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(128_000)
                    setAudioSamplingRate(44_100)
                }
                setVideoEncodingBitRate(bitrateMbps * 1_000_000)
                setVideoFrameRate(fps)
                setCaptureRate(fps.toDouble())
                prepare()
            }
            mediaRecorder = recorder

            virtualDisplay = projection.createVirtualDisplay(
                "NASH_DEV_ZERO_LAG_CAPTURE",
                recW,
                recH,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                encoderHandler
            )

            recorder.start()

            ScreenRecorderBus.update {
                it.copy(
                    isRecording = true,
                    elapsedSeconds = 0,
                    activeFps = fps,
                    statusMessage = "REC ${recW}x${recH} • ${fps}FPS"
                )
            }

            timerJob?.cancel()
            timerJob = serviceScope.launch {
                var sec = 0
                while (isActive) {
                    delay(1000L)
                    sec++
                    ScreenRecorderBus.update { it.copy(elapsedSeconds = sec) }
                }
            }
        }.onFailure { err ->
            ScreenRecorderBus.update {
                it.copy(
                    isRecording = false,
                    elapsedSeconds = 0,
                    statusMessage = "Lỗi quay: ${err.message ?: "Unknown"}"
                )
            }
            stopAndRelease()
        }
    }

    private fun stopAndRelease() {
        timerJob?.cancel()
        timerJob = null

        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        runCatching { outputPfd?.close() }
        outputPfd = null

        outputUri?.let { uri ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    contentResolver.update(uri, doneValues, null, null)
                }
            }
        }
        outputUri = null

        ScreenRecorderBus.update {
            it.copy(
                isRecording = false,
                statusMessage = "Đã lưu Movies/NASH_DEV"
            )
        }
        stopSelf()
    }

    override fun onDestroy() {
        if (mediaRecorder != null || mediaProjection != null) {
            stopAndRelease()
        }
        encoderThread?.quitSafely()
        encoderThread = null
        encoderHandler = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.rec_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, ScreenRecordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.rec_notification_title))
            .setContentText(getString(R.string.rec_notification_text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openIntent)
            .addAction(0, "Dừng", stopIntent)
            .setOngoing(true)
            .build()
    }
}
