package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import com.example.BuildConfig
import com.example.model.DeviceBrandType
import com.example.model.FreeFireEdition
import com.example.model.RefreshRateMode
import com.example.model.ShizukuAuthStatus
import com.example.model.ShizukuState
import com.example.shizuku.INashShizukuService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.util.Locale

class ShizukuBridge(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 2026
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bindMutex = Mutex()

    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    @Volatile
    private var userService: INashShizukuService? = null

    @Volatile
    private var isRegistered = false

    @Volatile
    private var pendingBindDeferred: CompletableDeferred<INashShizukuService?>? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, NashShizukuUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("nash_ipc")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE.coerceAtLeast(2))
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                val svc = INashShizukuService.Stub.asInterface(binder)
                userService = svc
                pendingBindDeferred?.complete(svc)
                pendingBindDeferred = null
                scope.launch {
                    val idOut = runCatching { svc.executeCommand("id") }.getOrDefault("")
                    val identity = when {
                        idOut.contains("uid=0") -> "root (uid=0)"
                        idOut.contains("uid=2000") -> "shell (uid=2000)"
                        idOut.isNotBlank() -> idOut.take(36)
                        else -> "IPC OK"
                    }
                    _state.update {
                        it.copy(
                            status = ShizukuAuthStatus.AUTHORIZED,
                            isUserServiceBound = true,
                            shellIdentity = identity,
                            lastCommandLog = "IPC kết nối: $identity"
                        )
                    }
                }
            } else {
                pendingBindDeferred?.complete(null)
                pendingBindDeferred = null
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            pendingBindDeferred?.complete(null)
            pendingBindDeferred = null
            _state.update {
                it.copy(
                    isUserServiceBound = false,
                    shellIdentity = "",
                    lastCommandLog = "IPC UserService đã ngắt"
                )
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        pendingBindDeferred?.complete(null)
        pendingBindDeferred = null
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                refreshStatus()
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    scope.launch { ensureUserServiceBound() }
                }
            }
        }

    fun register() {
        if (isRegistered) {
            refreshStatus()
            return
        }
        isRegistered = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun unregister() {
        if (!isRegistered) return
        isRegistered = false
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            if (userService != null) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
                userService = null
            }
        }
    }

    fun refreshStatus() {
        // Check binder first (covers both Shizuku and Sui)
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            userService = null
            val installed = isShizukuAppInstalled()
            _state.update {
                it.copy(
                    status = if (installed) ShizukuAuthStatus.SERVICE_STOPPED else ShizukuAuthStatus.NOT_INSTALLED,
                    versionCode = 0,
                    isUserServiceBound = false,
                    shellIdentity = "",
                    lastCommandLog = if (installed) {
                        "Mở app Shizuku → Bật qua Gỡ lỗi không dây"
                    } else {
                        "Cần cài Shizuku để kích hoạt quyền hệ thống"
                    }
                )
            }
            return
        }

        val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
        if (preV11) {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.UNSUPPORTED_PRE_V11,
                    isUserServiceBound = false,
                    lastCommandLog = "Cần Shizuku v11 trở lên"
                )
            }
            return
        }

        val version = runCatching { Shizuku.getVersion() }.getOrDefault(0)
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            userService = null
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.PERMISSION_REQUIRED,
                    versionCode = version,
                    isUserServiceBound = false,
                    shellIdentity = "",
                    lastCommandLog = "Bấm Cấp Quyền để mở popup Shizuku"
                )
            }
            return
        }

        val bound = userService?.asBinder()?.pingBinder() == true
        if (bound) {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.AUTHORIZED,
                    versionCode = version,
                    isUserServiceBound = true
                )
            }
        } else {
            _state.update {
                it.copy(
                    status = ShizukuAuthStatus.BINDING,
                    versionCode = version,
                    isUserServiceBound = false,
                    lastCommandLog = "Đang kết nối Shizuku IPC..."
                )
            }
            scope.launch { ensureUserServiceBound() }
        }
    }

    fun handlePrimaryAction() {
        refreshStatus()
        when (_state.value.status) {
            ShizukuAuthStatus.NOT_INSTALLED -> openShizukuStore()
            ShizukuAuthStatus.SERVICE_STOPPED -> openShizukuApp()
            ShizukuAuthStatus.PERMISSION_REQUIRED -> {
                runCatching {
                    Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
                }.onFailure { err ->
                    _state.update { it.copy(lastCommandLog = "Lỗi xin quyền: ${err.message}") }
                }
            }
            ShizukuAuthStatus.BINDING, ShizukuAuthStatus.AUTHORIZED -> {
                scope.launch { testIpcConnection() }
            }
            ShizukuAuthStatus.UNSUPPORTED_PRE_V11 -> openShizukuStore()
        }
    }

    private fun openShizukuApp() {
        val intent = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(intent) }
        } else {
            openShizukuStore()
        }
    }

    private fun openShizukuStore() {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$SHIZUKU_PACKAGE")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val started = runCatching { appContext.startActivity(marketIntent) }.isSuccess
        if (!started) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$SHIZUKU_PACKAGE")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(webIntent) }
        }
    }

    suspend fun ensureUserServiceBound(): INashShizukuService? = withContext(Dispatchers.IO) {
        val existing = userService
        if (existing != null && runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)) {
            return@withContext existing
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = binderAlive && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return@withContext null

        val deferred = bindMutex.withLock {
            val current = userService
            if (current != null && runCatching { current.asBinder().pingBinder() }.getOrDefault(false)) {
                return@withLock null
            }
            val newDeferred = CompletableDeferred<INashShizukuService?>()
            pendingBindDeferred = newDeferred
            runCatching {
                Shizuku.bindUserService(userServiceArgs, serviceConnection)
            }.onFailure {
                newDeferred.complete(null)
                pendingBindDeferred = null
                _state.update { st ->
                    st.copy(
                        status = ShizukuAuthStatus.PERMISSION_REQUIRED,
                        isUserServiceBound = false,
                        lastCommandLog = "Bind lỗi: ${it.message}"
                    )
                }
            }
            newDeferred
        }

        if (deferred == null) return@withContext userService
        withTimeoutOrNull(2800L) { deferred.await() }
    }

    suspend fun testIpcConnection(): String = withContext(Dispatchers.IO) {
        val service = ensureUserServiceBound()
        if (service == null) {
            refreshStatus()
            return@withContext "Chưa kết nối được IPC"
        }
        val out = executeCommand("id -un && getprop ro.build.version.release")
        _state.update { it.copy(lastCommandLog = "IPC OK: ${out.replace('\n', ' ')}") }
        out
    }

    suspend fun executeCommand(command: String): String = withContext(Dispatchers.IO) {
        val service = ensureUserServiceBound()
            ?: return@withContext "FALLBACK: User-Space"
        val output = runCatching { service.executeCommand(command) }
            .getOrElse {
                userService = null
                val retry = ensureUserServiceBound()
                if (retry != null) {
                    runCatching { retry.executeCommand(command) }.getOrElse { e -> "ERR: ${e.message}" }
                } else {
                    "ERR: ${it.message}"
                }
            }
        _state.update { it.copy(lastCommandLog = "$ $command → ${output.take(48)}") }
        output
    }

    suspend fun applyFreeFireProfile(
        edition: FreeFireEdition,
        brand: DeviceBrandType,
        targetHz: Float,
        mode: RefreshRateMode,
        renderScale: Float
    ): Boolean = withContext(Dispatchers.IO) {
        val service = ensureUserServiceBound() ?: return@withContext false
        val hzValue = targetHz.toInt()
        val cmds = buildList {
            add("settings put system peak_refresh_rate $hzValue.0")
            if (mode == RefreshRateMode.LOCK_60HZ) {
                add("settings put system min_refresh_rate 60.0")
            } else {
                add("settings put system min_refresh_rate $hzValue.0")
            }
            if (brand == DeviceBrandType.SAMSUNG) {
                add("settings put secure refresh_rate_mode ${if (hzValue >= 90) 1 else 0}")
            } else if (brand == DeviceBrandType.VIVO) {
                add("settings put system vivo_screen_refresh_rate_mode $hzValue")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val gameModeStr = when (mode) {
                    RefreshRateMode.LOCK_60HZ -> "battery"
                    RefreshRateMode.ADAPTIVE_SMART -> "standard"
                    RefreshRateMode.LOCK_90HZ -> "performance"
                }
                add("cmd game mode $gameModeStr ${edition.packageName}")
                if (renderScale < 0.99f) {
                    val formatted = String.format(Locale.US, "%.2f", renderScale)
                    add("cmd game set --mode 2 --downscale $formatted ${edition.packageName}")
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val fixedPerf = mode == RefreshRateMode.LOCK_90HZ
                add("cmd power set-fixed-performance-mode-enabled $fixedPerf")
            }
        }
        var anyOk = false
        for (cmd in cmds) {
            val res = runCatching { service.executeCommand(cmd) }.getOrDefault("")
            if (!res.startsWith("ERR") && !res.startsWith("EXC")) {
                anyOk = true
            }
        }
        _state.update {
            it.copy(lastCommandLog = "${edition.shortCode} → ${hzValue}Hz | Scale ${(renderScale * 100).toInt()}%")
        }
        anyOk
    }

    suspend fun applyTouchPointerTuning(
        edition: FreeFireEdition,
        pointerSpeed: Int,
        touchBoost: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val service = ensureUserServiceBound() ?: return@withContext false
        val clamped = pointerSpeed.coerceIn(-7, 7)
        val cmds = buildList {
            add("settings put system pointer_speed $clamped")
            if (touchBoost) {
                add("settings put secure long_press_timeout 250")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add("cmd game mode performance ${edition.packageName}")
            }
        }
        var ok = false
        for (cmd in cmds) {
            val res = runCatching { service.executeCommand(cmd) }.getOrDefault("")
            if (!res.startsWith("ERR") && !res.startsWith("EXC")) ok = true
        }
        _state.update {
            it.copy(lastCommandLog = "XY Pointer=$clamped (${edition.shortCode}) ${if (ok) "OK" else "FALLBACK"}")
        }
        ok
    }

    suspend fun applyGfxDownscale(
        edition: FreeFireEdition,
        blurLevel: Float,
        renderScale: Float
    ): Boolean = withContext(Dispatchers.IO) {
        val service = ensureUserServiceBound() ?: return@withContext false
        val effectiveScale = (renderScale - blurLevel * 0.20f).coerceIn(0.55f, 1.00f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val formatted = String.format(Locale.US, "%.2f", effectiveScale)
            val res = executeCommand("cmd game set --mode 2 --downscale $formatted ${edition.packageName}")
            return@withContext !res.startsWith("ERR") && !res.startsWith("EXC")
        }
        false
    }

    suspend fun tapScreen(x: Int, y: Int): Boolean = withContext(Dispatchers.IO) {
        val service = userService ?: return@withContext false
        val res = runCatching { service.executeCommand("input tap $x $y") }.getOrDefault("")
        !res.startsWith("ERR") && !res.startsWith("EXC")
    }

    suspend fun runDeepBoost(): Boolean = withContext(Dispatchers.IO) {
        val service = ensureUserServiceBound() ?: return@withContext false
        val res = executeCommand("am kill-all")
        !res.startsWith("ERR") && !res.startsWith("EXC")
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }
}
