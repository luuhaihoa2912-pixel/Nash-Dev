package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import com.example.BuildConfig
import com.example.model.DeviceBrandType
import com.example.model.RefreshRateMode
import com.example.model.ShizukuAuthStatus
import com.example.model.ShizukuState
import com.example.shizuku.INashShizukuService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class ShizukuBridge(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 2026
    }

    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private var userService: INashShizukuService? = null
    private var isBound = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(context.packageName, NashShizukuUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("nash_ipc")
            .debuggable(BuildConfig.DEBUG)
            .version(1)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                userService = INashShizukuService.Stub.asInterface(binder)
                isBound = true
                _state.update {
                    it.copy(lastCommandLog = "Shizuku IPC UserService đã kết nối sẵn sàng")
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            isBound = false
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBound = false
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    bindUserServiceSafely()
                }
                refreshStatus()
            }
        }

    fun register() {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun unregister() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            if (isBound) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
                isBound = false
            }
        }
    }

    fun refreshStatus() {
        val installed = isShizukuAppInstalled()
        if (!installed) {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.NOT_INSTALLED,
                    versionCode = 0,
                    lastCommandLog = "Chưa phát hiện Shizuku App — đang dùng User-Space Engine"
                )
            }
            return
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.SERVICE_STOPPED,
                    versionCode = 0,
                    lastCommandLog = "Shizuku chưa chạy nền (Hãy bật qua Wireless Debugging)"
                )
            }
            return
        }

        val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
        if (preV11) {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.UNSUPPORTED_PRE_V11,
                    lastCommandLog = "Cần cập nhật Shizuku v11 trở lên"
                )
            }
            return
        }

        val version = runCatching { Shizuku.getVersion() }.getOrDefault(0)
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (granted) {
            bindUserServiceSafely()
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.AUTHORIZED,
                    versionCode = version,
                    lastCommandLog = "Shizuku v$version đã ủy quyền — IPC sẵn sàng"
                )
            }
        } else {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.PERMISSION_REQUIRED,
                    versionCode = version,
                    lastCommandLog = "Nhấn Ủy Quyền để cấp phép Shizuku IPC cho NASH DEV"
                )
            }
        }
    }

    fun requestAuthorization() {
        refreshStatus()
        if (_state.value.status == ShizukuAuthStatus.PERMISSION_REQUIRED) {
            runCatching {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }.onFailure { err ->
                _state.update {
                    it.copy(lastCommandLog = "Lỗi xin quyền Shizuku: ${err.message}")
                }
            }
        }
    }

    private fun bindUserServiceSafely() {
        if (isBound && userService != null) return
        runCatching {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        }
    }

    suspend fun executeCommand(command: String): String = withContext(Dispatchers.IO) {
        val service = userService
        if (_state.value.status != ShizukuAuthStatus.AUTHORIZED || service == null) {
            return@withContext "FALLBACK: Chạy chế độ chuẩn (Chưa ủy quyền Shizuku)"
        }
        val output = runCatching { service.executeCommand(command) }
            .getOrElse { "ERR: ${it.message}" }
        _state.update { it.copy(lastCommandLog = "$ $command -> $output") }
        output
    }

    suspend fun applyRefreshRateTuning(
        brand: DeviceBrandType,
        targetHz: Float,
        mode: RefreshRateMode
    ): String {
        if (_state.value.status != ShizukuAuthStatus.AUTHORIZED) {
            return "User-Space Sync: ${targetHz.toInt()}Hz (${mode.title})"
        }
        val hzValue = targetHz.toInt()
        val cmds = buildList {
            add("settings put system peak_refresh_rate $hzValue.0")
            if (mode == RefreshRateMode.LOCK_60HZ) {
                add("settings put system min_refresh_rate 60.0")
            } else {
                add("settings put system min_refresh_rate ${hzValue}.0")
            }
            if (brand == DeviceBrandType.SAMSUNG) {
                val samsungMode = if (hzValue >= 90) 1 else 0
                add("settings put secure refresh_rate_mode $samsungMode")
            } else if (brand == DeviceBrandType.VIVO) {
                add("settings put system vivo_screen_refresh_rate_mode $hzValue")
            }
        }
        var lastResult = "OK"
        for (cmd in cmds) {
            lastResult = executeCommand(cmd)
        }
        return "Shizuku IPC -> ${hzValue}Hz ($lastResult)"
    }

    suspend fun applyGameRenderScale(packageName: String?, scale: Float): String {
        if (_state.value.status != ShizukuAuthStatus.AUTHORIZED) {
            return "GFX Scale ${(scale * 100).toInt()}% (HUD Profile)"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !packageName.isNullOrBlank()) {
            val formatted = String.format(java.util.Locale.US, "%.2f", scale)
            return executeCommand("cmd game set --mode 2 --downscale $formatted $packageName")
        }
        return executeCommand("cmd game mode performance ${packageName ?: ""}".trim())
    }

    suspend fun runDeepTrimAndBoost(): String {
        if (_state.value.status != ShizukuAuthStatus.AUTHORIZED) {
            return "User-Space RAM Trim"
        }
        return executeCommand("am kill-all")
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }
}
