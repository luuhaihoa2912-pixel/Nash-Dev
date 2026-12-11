package com.example.data

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CrosshairColorPreset
import com.example.model.CrosshairStyle
import com.example.model.FreeFireEdition
import com.example.model.FreeFireInstallState
import com.example.model.KeyTriggerBinding
import com.example.model.RecordResolution
import com.example.model.RecordedClip
import com.example.model.RefreshRateMode
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.nashDataStore: DataStore<Preferences> by preferencesDataStore(name = "nash_ff_space")

class ProfileRepository(private val context: Context) {

    private object Keys {
        val EDITION = stringPreferencesKey("ff_edition")
        val TARGET_HZ_MODE = stringPreferencesKey("target_hz_mode")
        val SMART_ANTI_LAG = booleanPreferencesKey("smart_anti_lag")
        val THERMAL_CEILING = floatPreferencesKey("thermal_ceiling")
        val DND_ENABLED = booleanPreferencesKey("dnd_enabled")
        val SENS_X = floatPreferencesKey("sens_x")
        val SENS_Y = floatPreferencesKey("sens_y")
        val TOUCH_CURVE = stringPreferencesKey("touch_curve")
        val TOUCH_SAMPLING = booleanPreferencesKey("touch_sampling")
        val XY_SCAN_DONE = booleanPreferencesKey("xy_scan_done")
        val SCANNED_XDPI = floatPreferencesKey("scanned_xdpi")
        val SCANNED_YDPI = floatPreferencesKey("scanned_ydpi")
        val SCANNED_TOUCH_HZ = intPreferencesKey("scanned_touch_hz")
        val GFX_BLUR_LEVEL = floatPreferencesKey("gfx_blur_level")
        val RENDER_SCALE = floatPreferencesKey("render_scale")
        val CROSSHAIR_ENABLED = booleanPreferencesKey("crosshair_enabled")
        val CROSSHAIR_STYLE = stringPreferencesKey("crosshair_style")
        val CROSSHAIR_COLOR = stringPreferencesKey("crosshair_color")
        val CROSSHAIR_SIZE = intPreferencesKey("crosshair_size")
        val TRIGGER_ENABLED = booleanPreferencesKey("trigger_enabled")
        val TRIGGER_CPS = intPreferencesKey("trigger_cps")
        val TRIGGER_NORM_X = floatPreferencesKey("trigger_norm_x")
        val TRIGGER_NORM_Y = floatPreferencesKey("trigger_norm_y")
        val KEY_MODE_ENABLED = booleanPreferencesKey("key_mode_enabled")
        val KEY_BINDING = stringPreferencesKey("key_binding")
        val RECORD_FPS = intPreferencesKey("record_fps")
        val RECORD_BITRATE = intPreferencesKey("record_bitrate")
        val RECORD_RES = stringPreferencesKey("record_res")
        val RECORD_MIC = booleanPreferencesKey("record_mic")
        val SOUND_FX = booleanPreferencesKey("sound_fx")
        val FLOATING_HUD = booleanPreferencesKey("floating_hud")
    }

    val profileFlow: Flow<TuningProfile> = context.nashDataStore.data.map { prefs ->
        decodeProfile(prefs)
    }

    private fun decodeProfile(prefs: Preferences): TuningProfile {
        return TuningProfile(
            selectedEdition = prefs[Keys.EDITION]?.let {
                runCatching { FreeFireEdition.valueOf(it) }.getOrNull()
            } ?: FreeFireEdition.FREE_FIRE,
            targetHzMode = prefs[Keys.TARGET_HZ_MODE]?.let {
                runCatching { RefreshRateMode.valueOf(it) }.getOrNull()
            } ?: RefreshRateMode.ADAPTIVE_SMART,
            smartAntiLagEnabled = prefs[Keys.SMART_ANTI_LAG] ?: true,
            thermalCeilingC = prefs[Keys.THERMAL_CEILING] ?: 41.5f,
            dndEnabled = prefs[Keys.DND_ENABLED] ?: false,
            sensitivityX = (prefs[Keys.SENS_X] ?: 1.85f).coerceIn(0.50f, 5.00f),
            sensitivityY = (prefs[Keys.SENS_Y] ?: 2.45f).coerceIn(0.50f, 5.00f),
            touchCurveType = prefs[Keys.TOUCH_CURVE]?.let {
                runCatching { TouchCurveType.valueOf(it) }.getOrNull()
            } ?: TouchCurveType.EXPONENTIAL,
            touchSamplingBoost = prefs[Keys.TOUCH_SAMPLING] ?: true,
            xyScanDone = prefs[Keys.XY_SCAN_DONE] ?: false,
            scannedXdpi = prefs[Keys.SCANNED_XDPI] ?: 0f,
            scannedYdpi = prefs[Keys.SCANNED_YDPI] ?: 0f,
            scannedTouchHz = prefs[Keys.SCANNED_TOUCH_HZ] ?: 0,
            gfxBlurLevel = (prefs[Keys.GFX_BLUR_LEVEL] ?: 0.35f).coerceIn(0f, 1f),
            renderScale = prefs[Keys.RENDER_SCALE] ?: 0.85f,
            crosshairEnabled = prefs[Keys.CROSSHAIR_ENABLED] ?: false,
            crosshairStyle = prefs[Keys.CROSSHAIR_STYLE]?.let {
                runCatching { CrosshairStyle.valueOf(it) }.getOrNull()
            } ?: CrosshairStyle.CROSS,
            crosshairColor = prefs[Keys.CROSSHAIR_COLOR]?.let {
                runCatching { CrosshairColorPreset.valueOf(it) }.getOrNull()
            } ?: CrosshairColorPreset.CYAN,
            crosshairSizeDp = prefs[Keys.CROSSHAIR_SIZE] ?: 18,
            triggerEnabled = prefs[Keys.TRIGGER_ENABLED] ?: false,
            triggerCps = (prefs[Keys.TRIGGER_CPS] ?: 12).coerceIn(1, 25),
            triggerNormX = (prefs[Keys.TRIGGER_NORM_X] ?: 0.78f).coerceIn(0.05f, 0.95f),
            triggerNormY = (prefs[Keys.TRIGGER_NORM_Y] ?: 0.72f).coerceIn(0.05f, 0.95f),
            keyModeEnabled = prefs[Keys.KEY_MODE_ENABLED] ?: false,
            keyBinding = prefs[Keys.KEY_BINDING]?.let {
                runCatching { KeyTriggerBinding.valueOf(it) }.getOrNull()
            } ?: KeyTriggerBinding.VOLUME_UP,
            recordTargetFps = prefs[Keys.RECORD_FPS] ?: 60,
            recordBitrateMbps = prefs[Keys.RECORD_BITRATE] ?: 14,
            recordResolution = prefs[Keys.RECORD_RES]?.let {
                runCatching { RecordResolution.valueOf(it) }.getOrNull()
            } ?: RecordResolution.FHD_1080P,
            recordMicAudio = prefs[Keys.RECORD_MIC] ?: false,
            soundFxEnabled = prefs[Keys.SOUND_FX] ?: true,
            floatingHudEnabled = prefs[Keys.FLOATING_HUD] ?: false
        )
    }

    suspend fun updateProfile(transform: (TuningProfile) -> TuningProfile) {
        context.nashDataStore.edit { prefs ->
            val updated = transform(decodeProfile(prefs))
            prefs[Keys.EDITION] = updated.selectedEdition.name
            prefs[Keys.TARGET_HZ_MODE] = updated.targetHzMode.name
            prefs[Keys.SMART_ANTI_LAG] = updated.smartAntiLagEnabled
            prefs[Keys.THERMAL_CEILING] = updated.thermalCeilingC
            prefs[Keys.DND_ENABLED] = updated.dndEnabled
            prefs[Keys.SENS_X] = updated.sensitivityX.coerceIn(0.50f, 5.00f)
            prefs[Keys.SENS_Y] = updated.sensitivityY.coerceIn(0.50f, 5.00f)
            prefs[Keys.TOUCH_CURVE] = updated.touchCurveType.name
            prefs[Keys.TOUCH_SAMPLING] = updated.touchSamplingBoost
            prefs[Keys.XY_SCAN_DONE] = updated.xyScanDone
            prefs[Keys.SCANNED_XDPI] = updated.scannedXdpi
            prefs[Keys.SCANNED_YDPI] = updated.scannedYdpi
            prefs[Keys.SCANNED_TOUCH_HZ] = updated.scannedTouchHz
            prefs[Keys.GFX_BLUR_LEVEL] = updated.gfxBlurLevel.coerceIn(0f, 1f)
            prefs[Keys.RENDER_SCALE] = updated.renderScale
            prefs[Keys.CROSSHAIR_ENABLED] = updated.crosshairEnabled
            prefs[Keys.CROSSHAIR_STYLE] = updated.crosshairStyle.name
            prefs[Keys.CROSSHAIR_COLOR] = updated.crosshairColor.name
            prefs[Keys.CROSSHAIR_SIZE] = updated.crosshairSizeDp
            prefs[Keys.TRIGGER_ENABLED] = updated.triggerEnabled
            prefs[Keys.TRIGGER_CPS] = updated.triggerCps.coerceIn(1, 25)
            prefs[Keys.TRIGGER_NORM_X] = updated.triggerNormX.coerceIn(0.05f, 0.95f)
            prefs[Keys.TRIGGER_NORM_Y] = updated.triggerNormY.coerceIn(0.05f, 0.95f)
            prefs[Keys.KEY_MODE_ENABLED] = updated.keyModeEnabled
            prefs[Keys.KEY_BINDING] = updated.keyBinding.name
            prefs[Keys.RECORD_FPS] = updated.recordTargetFps
            prefs[Keys.RECORD_BITRATE] = updated.recordBitrateMbps
            prefs[Keys.RECORD_RES] = updated.recordResolution.name
            prefs[Keys.RECORD_MIC] = updated.recordMicAudio
            prefs[Keys.SOUND_FX] = updated.soundFxEnabled
            prefs[Keys.FLOATING_HUD] = updated.floatingHudEnabled
        }
    }

    suspend fun detectFreeFireEditions(): List<FreeFireInstallState> = withContext(Dispatchers.IO) {
        FreeFireEdition.entries.map { edition ->
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(
                        edition.packageName,
                        PackageManager.PackageInfoFlags.of(0)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(edition.packageName, 0)
                }
                true
            }.getOrDefault(false)
            FreeFireInstallState(edition = edition, isInstalled = installed)
        }
    }

    suspend fun loadNashRecordings(): List<RecordedClip> = withContext(Dispatchers.IO) {
        val clips = mutableListOf<RecordedClip>()
        runCatching {
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED
            )
            val selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            val selectionArgs = arrayOf("NASH_DEV_%")
            val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                while (cursor.moveToNext() && clips.size < 10) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val sizeMb = cursor.getLong(sizeCol) / (1024f * 1024f)
                    clips.add(
                        RecordedClip(
                            uriString = uri.toString(),
                            displayName = cursor.getString(nameCol) ?: "NASH_CLIP.mp4",
                            sizeMb = sizeMb,
                            dateAddedSeconds = cursor.getLong(dateCol)
                        )
                    )
                }
            }
        }
        clips
    }
}
