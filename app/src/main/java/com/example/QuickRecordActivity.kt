package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.engine.NashAppContainer
import com.example.engine.TelemetryBus
import com.example.service.ScreenRecordService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Invisible trampoline activity that requests MediaProjection consent
 * directly over Free Fire when the user taps Record in the VIP Floating Overlay.
 */
class QuickRecordActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val profile = runBlocking { NashAppContainer.repository(this@QuickRecordActivity).profileFlow.first() }
            val maxHz = TelemetryBus.snapshot.value.maxSupportedHz.toInt().coerceIn(60, 90)
            ScreenRecordService.startRecording(
                context = applicationContext,
                resultCode = result.resultCode,
                data = data,
                fps = profile.recordTargetFps.coerceAtMost(maxHz),
                bitrateMbps = profile.recordBitrateMbps,
                resolution = profile.recordResolution,
                micAudio = profile.recordMicAudio
            )
        }
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, QuickRecordActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            context.startActivity(intent)
        }
    }
}
