package com.example.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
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
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GameAppEntry
import com.example.model.RecordResolution
import com.example.model.RecordedClip
import com.example.model.RefreshRateMode
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.nashDataStore: DataStore<Preferences> by preferencesDataStore(name = "nash_dev_profile")

class ProfileRepository(private val context: Context) {

    private object Keys {
        val TARGET_HZ_MODE = stringPreferencesKey("target_hz_mode")
        val SMART_ANTI_LAG = booleanPreferencesKey("smart_anti_lag")
        val THERMAL_CEILING = floatPreferencesKey("thermal_ceiling")
        val SENS_X = floatPreferencesKey("sens_x")
        val SENS_Y = floatPreferencesKey("sens_y")
        val TOUCH_CURVE = stringPreferencesKey("touch_curve")
        val TOUCH_SAMPLING = booleanPreferencesKey("touch_sampling")
        val GFX_BLUR_ENABLED = booleanPreferencesKey("gfx_blur_enabled")
        val GFX_BLUR_INTENSITY = floatPreferencesKey("gfx_blur_intensity")
        val RENDER_SCALE = floatPreferencesKey("render_scale")
        val TEXTURE_LOD = booleanPreferencesKey("texture_lod")
        val RECORD_FPS = intPreferencesKey("record_fps")
        val RECORD_BITRATE = intPreferencesKey("record_bitrate")
        val RECORD_RES = stringPreferencesKey("record_res")
        val RECORD_MIC = booleanPreferencesKey("record_mic")
        val SOUND_FX = booleanPreferencesKey("sound_fx")
        val FLOATING_HUD = booleanPreferencesKey("floating_hud")
        val PINNED_GAMES = stringSetPreferencesKey("pinned_games")
    }

    val profileFlow: Flow<TuningProfile> = context.nashDataStore.data.map { prefs ->
        TuningProfile(
            targetHzMode = prefs[Keys.TARGET_HZ_MODE]?.let {
                runCatching { RefreshRateMode.valueOf(it) }.getOrNull()
            } ?: RefreshRateMode.ADAPTIVE_SMART,
            smartAntiLagEnabled = prefs[Keys.SMART_ANTI_LAG] ?: true,
            thermalCeilingC = prefs[Keys.THERMAL_CEILING] ?: 41.5f,
            sensitivityX = prefs[Keys.SENS_X] ?: 1.25f,
            sensitivityY = prefs[Keys.SENS_Y] ?: 1.15f,
            touchCurveType = prefs[Keys.TOUCH_CURVE]?.let {
                runCatching { TouchCurveType.valueOf(it) }.getOrNull()
            } ?: TouchCurveType.EXPONENTIAL,
            touchSamplingBoost = prefs[Keys.TOUCH_SAMPLING] ?: true,
            gfxBlurEnabled = prefs[Keys.GFX_BLUR_ENABLED] ?: true,
            gfxBlurIntensity = prefs[Keys.GFX_BLUR_INTENSITY] ?: 14f,
            renderScale = prefs[Keys.RENDER_SCALE] ?: 0.85f,
            textureLodBalanced = prefs[Keys.TEXTURE_LOD] ?: true,
            recordTargetFps = prefs[Keys.RECORD_FPS] ?: 60,
            recordBitrateMbps = prefs[Keys.RECORD_BITRATE] ?: 14,
            recordResolution = prefs[Keys.RECORD_RES]?.let {
                runCatching { RecordResolution.valueOf(it) }.getOrNull()
            } ?: RecordResolution.FHD_1080P,
            recordMicAudio = prefs[Keys.RECORD_MIC] ?: false,
            soundFxEnabled = prefs[Keys.SOUND_FX] ?: true,
            floatingHudEnabled = prefs[Keys.FLOATING_HUD] ?: false,
            pinnedGamePackages = prefs[Keys.PINNED_GAMES] ?: emptySet()
        )
    }

    suspend fun updateProfile(transform: (TuningProfile) -> TuningProfile) {
        context.nashDataStore.edit { prefs ->
            val current = TuningProfile(
                targetHzMode = prefs[Keys.TARGET_HZ_MODE]?.let {
                    runCatching { RefreshRateMode.valueOf(it) }.getOrNull()
                } ?: RefreshRateMode.ADAPTIVE_SMART,
                smartAntiLagEnabled = prefs[Keys.SMART_ANTI_LAG] ?: true,
                thermalCeilingC = prefs[Keys.THERMAL_CEILING] ?: 41.5f,
                sensitivityX = prefs[Keys.SENS_X] ?: 1.25f,
                sensitivityY = prefs[Keys.SENS_Y] ?: 1.15f,
                touchCurveType = prefs[Keys.TOUCH_CURVE]?.let {
                    runCatching { TouchCurveType.valueOf(it) }.getOrNull()
                } ?: TouchCurveType.EXPONENTIAL,
                touchSamplingBoost = prefs[Keys.TOUCH_SAMPLING] ?: true,
                gfxBlurEnabled = prefs[Keys.GFX_BLUR_ENABLED] ?: true,
                gfxBlurIntensity = prefs[Keys.GFX_BLUR_INTENSITY] ?: 14f,
                renderScale = prefs[Keys.RENDER_SCALE] ?: 0.85f,
                textureLodBalanced = prefs[Keys.TEXTURE_LOD] ?: true,
                recordTargetFps = prefs[Keys.RECORD_FPS] ?: 60,
                recordBitrateMbps = prefs[Keys.RECORD_BITRATE] ?: 14,
                recordResolution = prefs[Keys.RECORD_RES]?.let {
                    runCatching { RecordResolution.valueOf(it) }.getOrNull()
                } ?: RecordResolution.FHD_1080P,
                recordMicAudio = prefs[Keys.RECORD_MIC] ?: false,
                soundFxEnabled = prefs[Keys.SOUND_FX] ?: true,
                floatingHudEnabled = prefs[Keys.FLOATING_HUD] ?: false,
                pinnedGamePackages = prefs[Keys.PINNED_GAMES] ?: emptySet()
            )
            val updated = transform(current)
            prefs[Keys.TARGET_HZ_MODE] = updated.targetHzMode.name
            prefs[Keys.SMART_ANTI_LAG] = updated.smartAntiLagEnabled
            prefs[Keys.THERMAL_CEILING] = updated.thermalCeilingC
            prefs[Keys.SENS_X] = updated.sensitivityX
            prefs[Keys.SENS_Y] = updated.sensitivityY
            prefs[Keys.TOUCH_CURVE] = updated.touchCurveType.name
            prefs[Keys.TOUCH_SAMPLING] = updated.touchSamplingBoost
            prefs[Keys.GFX_BLUR_ENABLED] = updated.gfxBlurEnabled
            prefs[Keys.GFX_BLUR_INTENSITY] = updated.gfxBlurIntensity
            prefs[Keys.RENDER_SCALE] = updated.renderScale
            prefs[Keys.TEXTURE_LOD] = updated.textureLodBalanced
            prefs[Keys.RECORD_FPS] = updated.recordTargetFps
            prefs[Keys.RECORD_BITRATE] = updated.recordBitrateMbps
            prefs[Keys.RECORD_RES] = updated.recordResolution.name
            prefs[Keys.RECORD_MIC] = updated.recordMicAudio
            prefs[Keys.SOUND_FX] = updated.soundFxEnabled
            prefs[Keys.FLOATING_HUD] = updated.floatingHudEnabled
            prefs[Keys.PINNED_GAMES] = updated.pinnedGamePackages
        }
    }

    suspend fun loadInstalledLaunchableApps(pinnedPackages: Set<String>): List<GameAppEntry> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            resolveInfos
                .mapNotNull { info ->
                    val appInfo = info.activityInfo?.applicationInfo ?: return@mapNotNull null
                    val pkg = appInfo.packageName
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm).toString()
                    val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appInfo.category == ApplicationInfo.CATEGORY_GAME
                    } else {
                        @Suppress("DEPRECATION")
                        (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    }
                    GameAppEntry(
                        packageName = pkg,
                        appName = label,
                        isGameCategory = isGame,
                        isPinned = pkg in pinnedPackages
                    )
                }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<GameAppEntry> { it.isPinned }
                        .thenByDescending { it.isGameCategory }
                        .thenBy { it.appName.lowercase() }
                )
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
                while (cursor.moveToNext() && clips.size < 12) {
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
