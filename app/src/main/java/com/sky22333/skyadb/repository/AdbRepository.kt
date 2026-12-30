package com.sky22333.skyadb.repository

import com.sky22333.skyadb.diagnostics.LogCategory
import com.sky22333.skyadb.diagnostics.LogLevel
import com.sky22333.skyadb.diagnostics.ReportContextTracker
import com.sky22333.skyadb.diagnostics.StructuredLogEntry
import com.sky22333.skyadb.diagnostics.StructuredLogStore
import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.adb.FastbootOtgManager
import com.sky22333.skyadb.adb.KadbManager
import com.sky22333.skyadb.data.AppSettingsStore
import com.sky22333.skyadb.data.RecentDeviceStore
import com.sky22333.skyadb.diagnostics.DiagnosticModule
import com.sky22333.skyadb.diagnostics.UsbDiagnostics
import com.sky22333.skyadb.diagnostics.UsbStage
import com.sky22333.skyadb.diagnostics.alsoLog
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.FastbootDeviceSummary
import com.sky22333.skyadb.model.RebootMode
import com.sky22333.skyadb.model.RemoteFileEntry
import com.sky22333.skyadb.model.ShellCommandResult
import com.sky22333.skyadb.usb.UsbOtgHost
import com.sky22333.skyadb.usb.UsbOtgMode
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleReadStateTracker
import com.sky22333.skyadb.vehicle.VehicleReader
import com.sky22333.skyadb.vehicle.VehicleRepository
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.VehicleStaticCache
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface AdbRepository : VehicleRepository {
    val recentDevices: Flow<List<AdbDevice>>
    val selectedDeviceInfo: Flow<DeviceInfo>
    val lastConnectDurationMillis: kotlinx.coroutines.flow.StateFlow<Long?>
        get() = MutableStateFlow(null)
    val currentVehicleSnapshot: kotlinx.coroutines.flow.StateFlow<VehicleSnapshot?>
        get() = MutableStateFlow(null)
    val currentVehicleReadState: kotlinx.coroutines.flow.StateFlow<VehicleReadState>
        get() = MutableStateFlow(VehicleReadState())

    suspend fun connect(host: String, port: Int): AdbOperationResult<String>

    suspend fun connectUsbOtg(deviceName: String): AdbOperationResult<String>

    suspend fun runFastbootCommand(command: String): AdbOperationResult<String>

    suspend fun reboot(mode: RebootMode, deviceId: String): AdbOperationResult<String>

    suspend fun fastbootSummary(): AdbOperationResult<FastbootDeviceSummary>

    suspend fun pair(host: String, port: Int, pairingCode: String): AdbOperationResult<Unit>

    suspend fun refreshDeviceInfo(): AdbOperationResult<DeviceInfo>

    suspend fun runShell(command: String, timeoutMillis: Long? = 30_000): AdbOperationResult<ShellCommandResult>

    suspend fun install(
        apkFile: File,
        onProgress: ((transferred: Long, total: Long) -> Unit)? = null,
    ): AdbOperationResult<Unit>

    suspend fun listPackages(): AdbOperationResult<List<AppInfo>>

    suspend fun listUsers(): AdbOperationResult<List<com.sky22333.skyadb.model.DeviceUser>> =
        AdbOperationResult.Success(emptyList())

    suspend fun listPackagesForUser(userId: Int): AdbOperationResult<List<AppInfo>> = listPackages()

    suspend fun launchApp(packageName: String): AdbOperationResult<Unit>

    suspend fun forceStopApp(packageName: String): AdbOperationResult<Unit>

    suspend fun setAppEnabled(packageName: String, enabled: Boolean): AdbOperationResult<Unit>

    suspend fun exportAppApk(packageName: String, localFile: File): AdbOperationResult<File>

    suspend fun uninstall(packageName: String): AdbOperationResult<Unit>

    suspend fun listFiles(remotePath: String): AdbOperationResult<List<RemoteFileEntry>>

    suspend fun makeDirectory(remotePath: String): AdbOperationResult<Unit>

    suspend fun deleteFile(remotePath: String, isDirectory: Boolean): AdbOperationResult<Unit>

    suspend fun renameFile(remotePath: String, newName: String): AdbOperationResult<Unit>

    suspend fun push(
        localFile: File,
        remotePath: String,
        onProgress: ((transferred: Long, total: Long) -> Unit)? = null,
    ): AdbOperationResult<Unit>

    suspend fun pull(remotePath: String, localFile: File): AdbOperationResult<Unit>

    suspend fun captureScreenshot(localFile: File): AdbOperationResult<File>

    suspend fun disconnect()

    suspend fun disconnectUsbIfActive(deviceName: String): Boolean

    fun sessionKind(): AdbSessionKind

    fun isActiveUsbDevice(deviceName: String): Boolean
}

class DefaultAdbRepository(
    private val kadbManager: KadbManager,
    private val fastbootOtgManager: FastbootOtgManager,
    private val usbOtgHost: UsbOtgHost,
    private val recentDeviceStore: RecentDeviceStore,
    private val settingsStore: AppSettingsStore,
) : AdbRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val connectionMutex = Mutex()
    private val recentDeviceState = MutableStateFlow(emptyList<AdbDevice>())
    private val deviceInfoState = MutableStateFlow(DeviceInfo())
    private val connectDurationState = MutableStateFlow<Long?>(null)
    private val vehicleSnapshotState = MutableStateFlow<VehicleSnapshot?>(null)
    private val vehicleReadTracker = VehicleReadStateTracker()
    private val vehicleSession = MutableStateFlow<Long?>(null)
    private var generation = 0L
    override val vehicleSessionId = vehicleSession.asStateFlow()
    override val lastConnectDurationMillis = connectDurationState.asStateFlow()
    override val currentVehicleSnapshot = vehicleSnapshotState.asStateFlow()
    override val currentVehicleReadState = vehicleReadTracker.state
    private var connectedAt = 0L
    private val vehicleStaticCache = VehicleStaticCache()
    private var lastIdentifiedSessionId: Long? = null
    private var lastIdentifiedSignature: String? = null
    internal val trialSession = if (com.sky22333.skyadb.BuildConfig.DEBUG) {
        com.sky22333.skyadb.vehicle.VehicleSession(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), this) {
            sessionKind() == AdbSessionKind.UsbAdb
        }
    } else null

    override val recentDevices: Flow<List<AdbDevice>> = recentDeviceState.asStateFlow()
    override val selectedDeviceInfo: Flow<DeviceInfo> = deviceInfoState.asStateFlow()

    init {
        scope.launch {
            recentDeviceStore.devices.collect { devices ->
                connectionMutex.withLock {
                    val connectedIds =
                        recentDeviceState.value
                            .filter { it.connectionState == ConnectionState.Connected }
                            .map { it.id }
                            .toSet()
                    val activeUsb =
                        recentDeviceState.value.filter {
                            it.linkKind == AdbLinkKind.UsbOtg &&
                                it.connectionState == ConnectionState.Connected
                        }
                    recentDeviceState.value =
                        activeUsb +
                            devices.map { device ->
                                if (device.id in connectedIds) {
                                    device.copy(
                                        connectionState = ConnectionState.Connected,
                                    )
                                } else {
                                    device
                                }
                            }
                }
            }
        }
    }

    override suspend fun connect(host: String, port: Int): AdbOperationResult<String> =
        connectionMutex.withLock {
            disconnectLocked()
            val settings = settingsStore.settings.first()
            TrialLog.record(TrialEvent.WIFI)
            val started = System.nanoTime()
            val result =
                kadbManager.connect(
                    host = host,
                    port = port,
                    connectTimeoutMillis = settings.connectionTimeoutSeconds * 1_000,
                    socketTimeoutMillis = settings.commandTimeoutSeconds * 1_000,
                )
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            TrialLog.record(if (result is AdbOperationResult.Success) TrialEvent.WIFI_OK else TrialEvent.WIFI_FAIL,
                millis = elapsedMs)
            if (result is AdbOperationResult.Success) {
                connectDurationState.value = elapsedMs
                persistConnectedDevice(
                    AdbDevice(
                        id = "$host:$port",
                        name = appString(R.string.repo_device_name_android),
                        host = host,
                        port = port,

                        connectionState = ConnectionState.Connected,

                        linkKind = AdbLinkKind.Wifi,
                    )
                )
            }
            return@withLock result.logFailure(DiagnosticModule.WifiAdb, "连接设备", "$host:$port")
        }

    override suspend fun connectUsbOtg(deviceName: String): AdbOperationResult<String> =
        connectionMutex.withLock {
            val started = System.nanoTime()
            TrialLog.record(TrialEvent.CONNECT)
            val diagnostics = UsbDiagnostics(UsbStage.Discovery)
            val device =
                usbOtgHost.getDevice(deviceName)
                    ?: return@withLock diagnostics.failure(reason = R.string.repo_usb_device_disconnected)
            if (!usbOtgHost.hasPermission(device)) {
                diagnostics.stage = UsbStage.HostPermission
                return@withLock diagnostics.failure(reason = R.string.repo_usb_permission_missing)
            }

            disconnectLocked()
            val settings = settingsStore.settings.first()
            diagnostics.stage = UsbStage.Mode
            val mode =
                usbOtgHost.attachments.value.firstOrNull { it.deviceName == deviceName }?.mode
                    ?: return@withLock diagnostics.failure(reason = R.string.repo_usb_mode_unknown)

            diagnostics.complete()
            val result =
                when (mode) {
                    UsbOtgMode.Adb ->
                        try {
                            kadbManager.connectUsb(
                                usbManager = usbOtgHost.usbManager(),
                                device = device,
                                connectTimeoutMillis = settings.connectionTimeoutSeconds * 1_000,
                                socketTimeoutMillis = settings.commandTimeoutSeconds * 1_000,
                            )
                        } catch (cancelled: CancellationException) {
                            TrialLog.record(TrialEvent.CANCEL, millis = (System.nanoTime() - started) / 1_000_000)
                            throw cancelled
                        }
                    UsbOtgMode.Fastboot ->
                        fastbootOtgManager.connect(
                            usbManager = usbOtgHost.usbManager(),
                            device = device,
                        )
                }

            if (result is AdbOperationResult.Success) {
                when (mode) {
                    UsbOtgMode.Adb -> {
                        val elapsedMs = (System.nanoTime() - started) / 1_000_000
                        connectDurationState.value = elapsedMs
                        TrialLog.record(TrialEvent.CONNECTED, millis = elapsedMs)
                        persistConnectedDevice(
                            AdbDevice(
                                id = "usb-otg:$deviceName",
                                name = appString(R.string.repo_device_name_usb),
                                host = "usb-otg",
                                port = 0,

                                connectionState = ConnectionState.Connected,

                                linkKind = AdbLinkKind.UsbOtg,
                            )
                        )
                    }
                    UsbOtgMode.Fastboot -> {
                        kadbManager.markUsbFastbootSession(deviceName)
                        persistConnectedDevice(
                            AdbDevice(
                                id = "fastboot:$deviceName",
                                name = appString(R.string.repo_device_name_fastboot),
                                host = "fastboot",
                                port = 0,

                                connectionState = ConnectionState.Connected,

                                linkKind = AdbLinkKind.UsbOtg,
                            )
                        )
                    }
                }
            }

            return@withLock if (mode == UsbOtgMode.Fastboot) {
                result.logFailure(DiagnosticModule.UsbOtg, "USB OTG Fastboot")
            } else result
        }

    override suspend fun runFastbootCommand(command: String): AdbOperationResult<String> =
        connectionMutex.withLock {
            if (kadbManager.sessionKind() != AdbSessionKind.UsbFastboot) {
                return@withLock AdbOperationResult.Failure(
                    message = appString(R.string.repo_not_fastboot),
                    suggestion = appString(R.string.fastboot_connect_via_usb_otg_suggestion),
                )
            }
            try {
                fastbootOtgManager
                    .sendCommand(command)
                    .logFailure(DiagnosticModule.Fastboot, "Fastboot 命令", command.take(80))
            } finally {
                clearClosedFastbootSession()
            }
        }

    suspend fun fastbootCommand(command: String, expectedSession: String): AdbOperationResult<String> =
        connectionMutex.withLock {
            if (kadbManager.sessionKind() != AdbSessionKind.UsbFastboot || fastbootOtgManager.currentSessionId() != expectedSession) {
                return@withLock AdbOperationResult.Failure(appString(R.string.repo_not_fastboot), appString(R.string.fastboot_connect_via_usb_otg_suggestion))
            }
            try { fastbootOtgManager.sendCommand(command) } finally { clearClosedFastbootSession() }
        }

    suspend fun fastbootImage(action: String, partition: String, stream: java.io.FileInputStream, size: Long, maxChunkSize: Long?, expectedSession: String, onProgress: (Long, Long) -> Unit): AdbOperationResult<String> =
        connectionMutex.withLock {
            if (kadbManager.sessionKind() != AdbSessionKind.UsbFastboot || fastbootOtgManager.currentSessionId() != expectedSession) {
                return@withLock AdbOperationResult.Failure(appString(R.string.repo_not_fastboot), appString(R.string.fastboot_connect_via_usb_otg_suggestion))
            }
            try { fastbootOtgManager.image(action, partition, stream, size, maxChunkSize, expectedSession, onProgress) }
            finally { clearClosedFastbootSession() }
        }

    suspend fun fastbootPull(action: String, partition: String, file: File, expectedSession: String, onProgress: (Long, Long) -> Unit): AdbOperationResult<String> =
        connectionMutex.withLock {
            if (kadbManager.sessionKind() != AdbSessionKind.UsbFastboot || fastbootOtgManager.currentSessionId() != expectedSession) {
                return@withLock AdbOperationResult.Failure(appString(R.string.repo_not_fastboot), appString(R.string.fastboot_connect_via_usb_otg_suggestion))
            }
            try { fastbootOtgManager.pull(action, partition, file, expectedSession, onProgress) }
            finally { clearClosedFastbootSession() }
        }

    override suspend fun reboot(mode: RebootMode, deviceId: String): AdbOperationResult<String> = connectionMutex.withLock {
        if (recentDeviceState.value.none { it.id == deviceId && it.connectionState == ConnectionState.Connected }) {
            return@withLock AdbOperationResult.Failure(appString(R.string.kadb_not_connected), appString(R.string.kadb_connect_before_shell_suggestion))
        }
        val result = when (kadbManager.sessionKind()) {
            AdbSessionKind.UsbFastboot -> fastbootOtgManager.sendCommand(mode.fastbootCommand)
            AdbSessionKind.Wifi, AdbSessionKind.UsbAdb -> kadbManager.reboot(mode.adbTarget)
            AdbSessionKind.None -> return@withLock AdbOperationResult.Failure(appString(R.string.kadb_not_connected), appString(R.string.kadb_connect_before_shell_suggestion))
        }
        if (result is AdbOperationResult.Success) withContext(NonCancellable) { disconnectLocked() }
        else clearClosedFastbootSession()
        result
    }

    override suspend fun fastbootSummary(): AdbOperationResult<FastbootDeviceSummary> =
        connectionMutex.withLock {
            try {
                fastbootOtgManager.readSummary().logFailure(DiagnosticModule.Fastboot, "读取设备摘要")
            } finally {
                clearClosedFastbootSession()
            }
        }

    private suspend fun clearClosedFastbootSession() {
        if (
            kadbManager.sessionKind() == AdbSessionKind.UsbFastboot &&
                fastbootOtgManager.currentDeviceName() == null
        ) {
            withContext(NonCancellable) { disconnectLocked() }
        }
    }

    override suspend fun pair(
        host: String,
        port: Int,
        pairingCode: String,
    ): AdbOperationResult<Unit> {
        return kadbManager
            .pair(host, port, pairingCode)
            .logFailure(DiagnosticModule.Pairing, "无线配对", "$host:$port")
    }

    override suspend fun readVehicle(sessionId: Long): VehicleSnapshot = withContext(Dispatchers.IO) {
        // Capture the client and its own cached properties together. Do not hold the
        // connection lock across shell I/O, otherwise detaching could block behind a read.
        fun checkSession() {
            if (vehicleSession.value != sessionId) throw CancellationException("ADB session changed")
        }
        val snapshot = vehicleReadTracker.executeRead(
            sessionId = sessionId,
            isSessionActive = { vehicleSession.value == sessionId },
        ) {
            val (token, info) = connectionMutex.withLock {
                checkSession()
                checkNotNull(kadbManager.sessionToken()) to deviceInfoState.value
            }
            suspend fun requireLiveTransport() {
                checkSession()
                // Kadb can lazily reopen a dead transport. Stop the entire batch instead
                // of combining cached identity fields with data from a new connection.
                if (kadbManager.isConnected() && kadbManager.sessionToken() === token) return
                connectionMutex.withLock {
                    checkSession()
                    endTrialConnection(TrialEvent.LOST)
                    deviceInfoState.value = DeviceInfo()
                    markConnectedDevices(ConnectionState.Offline)
                }
                throw CancellationException("ADB transport closed")
            }
            VehicleReader.readOptimized(
                info = info,
                cache = vehicleStaticCache,
                forceRefresh = false,
                includeDisabledPackages = true,
                onResult = { field, elapsed, error ->
                    TrialLog.record(TrialEvent.RESULT, millis = elapsed, field = field, error = error)
                },
                mergedDisplayQuery = { mergedCmd ->
                    requireLiveTransport()
                    val res = kadbManager.shell(mergedCmd, timeoutMillis = 5_000, expectedSession = token)
                    requireLiveTransport()
                    if (res is AdbOperationResult.Success && res.data.exitCode == 0 && res.data.output.isNotBlank()) {
                        res.data.output
                    } else {
                        null
                    }
                },
            ) { query ->
                requireLiveTransport()
                TrialLog.record(TrialEvent.QUERY, field = query)
                val result = kadbManager.shell(query.command, timeoutMillis = 5_000, expectedSession = token)
                requireLiveTransport()
                when (result) {
                    is AdbOperationResult.Failure -> throw result.cause ?: IOException()
                    is AdbOperationResult.Success -> with(result.data) {
                        if (exitCode != 0 || errorOutput.isNotBlank()) {
                            if (VehicleReader.isDenied(errorOutput) || VehicleReader.isDenied(output)) throw SecurityException()
                            if (exitCode != 0 || output.isBlank()) throw IOException()
                        }
                        output
                    }
                }
            }.also { checkSession() }.copy(sessionId = sessionId)
        }
        vehicleSnapshotState.value = snapshot

        val idSignature = "${snapshot.profile.name}|${snapshot.sdk}|${snapshot.physicalSize}|${snapshot.physicalDensity}"
        if (lastIdentifiedSessionId != sessionId || lastIdentifiedSignature != idSignature) {
            lastIdentifiedSessionId = sessionId
            lastIdentifiedSignature = idSignature
            val now = System.currentTimeMillis()
            StructuredLogStore.record(
                StructuredLogEntry(
                    id = "veh-id-$sessionId-$now",
                    sessionId = "s-$sessionId",
                    profileId = if (snapshot.profile.name == "H6") "CA-0001" else null,
                    vehicleProfile = snapshot.profile.name,
                    category = LogCategory.VEHICLE,
                    level = if (snapshot.errors.isEmpty()) LogLevel.INFO else LogLevel.WARN,
                    operation = "VEHICLE_IDENTIFIED",
                    startedAtMillis = snapshot.capturedAtMillis - snapshot.elapsedMillis,
                    endedAtMillis = snapshot.capturedAtMillis,
                    durationMs = snapshot.elapsedMillis,
                    status = if (snapshot.errors.isEmpty()) "OK" else "PARTIAL",
                    reason = "errors=${snapshot.errors.size}, reused=${snapshot.fromDeviceInfo.size}",
                    clientVersion = BuildConfig.VERSION_NAME,
                    targetAndroid = snapshot.androidVersion,
                    targetSdk = snapshot.sdk,
                ),
            )
        }
        snapshot
    }

    override suspend fun refreshDeviceInfo(): AdbOperationResult<DeviceInfo> =
        connectionMutex.withLock {
            refreshDeviceInfoLocked()
        }

    private suspend fun refreshDeviceInfoLocked(): AdbOperationResult<DeviceInfo> {
        if (kadbManager.sessionKind() == AdbSessionKind.UsbFastboot) {
            return AdbOperationResult.Failure(
                message = appString(R.string.repo_fastboot_no_device_info),
                suggestion = appString(R.string.repo_fastboot_no_device_info_suggestion),
            )
        }
        val usb = kadbManager.sessionKind() == AdbSessionKind.UsbAdb
        val diagnostics = if (usb) UsbDiagnostics(UsbStage.DeviceInfo) else null
        val result = kadbManager.fetchDeviceInfo()
        if (result is AdbOperationResult.Success) {
            diagnostics?.complete()
            deviceInfoState.value = result.data
        } else {
            deviceInfoState.value = DeviceInfo()
            if (!kadbManager.isConnected()) {
                endTrialConnection(TrialEvent.LOST)
                markConnectedDevices(ConnectionState.Offline)
            }
        }
        if (diagnostics != null && result is AdbOperationResult.Failure) return diagnostics.failure(result.cause)
        return result.logFailure(DiagnosticModule.WifiAdb, "刷新设备信息")
    }

    override suspend fun runShell(command: String, timeoutMillis: Long?): AdbOperationResult<ShellCommandResult> {
        if (kadbManager.sessionKind() == AdbSessionKind.UsbFastboot) {
            return AdbOperationResult.Failure(
                message = appString(R.string.repo_fastboot_no_shell),
                suggestion = appString(R.string.repo_fastboot_no_shell_suggestion),
            )
        }
        val res = kadbManager
            .shell(command, timeoutMillis = timeoutMillis)
            .logFailure(DiagnosticModule.Shell, "执行 Shell", command.take(80))
        if (res is AdbOperationResult.Success && res.data.exitCode == 0) {
            val lower = command.lowercase()
            if ("wm size" in lower || "wm density" in lower || "pm enable" in lower || "pm disable" in lower) {
                vehicleStaticCache.bumpConfigVersion("shell_config_change")
            }
        }
        return res
    }

    override suspend fun install(
        apkFile: File,
        onProgress: ((transferred: Long, total: Long) -> Unit)?,
    ): AdbOperationResult<Unit> {
        return kadbManager
            .install(apkFile, onProgress)
            .also { if (it is AdbOperationResult.Success) vehicleStaticCache.bumpConfigVersion("apk_installed") }
            .logFailure(DiagnosticModule.Install, "安装 APK", apkFile.name)
    }

    override suspend fun listPackages(): AdbOperationResult<List<AppInfo>> = kadbManager.listPackages()

    override suspend fun listUsers(): AdbOperationResult<List<com.sky22333.skyadb.model.DeviceUser>> = kadbManager.listUsers()

    override suspend fun listPackagesForUser(userId: Int): AdbOperationResult<List<AppInfo>> = kadbManager.listPackages(userId)

    override suspend fun launchApp(packageName: String): AdbOperationResult<Unit> {
        return kadbManager
            .launchApp(packageName)
            .logFailure(DiagnosticModule.Apps, "启动应用", packageName)
    }

    override suspend fun forceStopApp(packageName: String): AdbOperationResult<Unit> {
        return kadbManager
            .forceStopApp(packageName)
            .logFailure(DiagnosticModule.Apps, "停止应用", packageName)
    }

    override suspend fun setAppEnabled(
        packageName: String,
        enabled: Boolean,
    ): AdbOperationResult<Unit> {
        return kadbManager
            .setAppEnabled(packageName, enabled)
            .also { if (it is AdbOperationResult.Success) vehicleStaticCache.bumpConfigVersion("app_enabled_changed") }
            .logFailure(DiagnosticModule.Apps, if (enabled) "启用应用" else "冻结应用", packageName)
    }

    override suspend fun exportAppApk(
        packageName: String,
        localFile: File,
    ): AdbOperationResult<File> {
        return kadbManager
            .exportAppApk(packageName, localFile)
            .logFailure(DiagnosticModule.Apps, "导出 APK", packageName)
    }

    override suspend fun uninstall(packageName: String): AdbOperationResult<Unit> {
        return kadbManager
            .uninstall(packageName)
            .also { if (it is AdbOperationResult.Success) vehicleStaticCache.bumpConfigVersion("apk_uninstalled") }
            .logFailure(DiagnosticModule.Apps, "卸载应用", packageName)
    }

    override suspend fun listFiles(remotePath: String): AdbOperationResult<List<RemoteFileEntry>> {
        return kadbManager
            .listFiles(remotePath)
            .logFailure(DiagnosticModule.Files, "读取目录", remotePath)
    }

    override suspend fun makeDirectory(remotePath: String): AdbOperationResult<Unit> {
        return kadbManager
            .makeDirectory(remotePath)
            .logFailure(DiagnosticModule.Files, "新建文件夹", remotePath)
    }

    override suspend fun deleteFile(
        remotePath: String,
        isDirectory: Boolean,
    ): AdbOperationResult<Unit> {
        return kadbManager
            .deleteFile(remotePath, isDirectory)
            .logFailure(DiagnosticModule.Files, if (isDirectory) "删除目录" else "删除文件", remotePath)
    }

    override suspend fun renameFile(remotePath: String, newName: String): AdbOperationResult<Unit> {
        return kadbManager
            .renameFile(remotePath, newName)
            .logFailure(DiagnosticModule.Files, "重命名", remotePath)
    }

    override suspend fun push(
        localFile: File,
        remotePath: String,
        onProgress: ((transferred: Long, total: Long) -> Unit)?,
    ): AdbOperationResult<Unit> {
        return kadbManager
            .push(localFile, remotePath, onProgress)
            .logFailure(DiagnosticModule.Files, "推送文件", remotePath)
    }

    override suspend fun pull(remotePath: String, localFile: File): AdbOperationResult<Unit> {
        return kadbManager
            .pull(remotePath, localFile)
            .logFailure(DiagnosticModule.Files, "拉取文件", remotePath)
    }

    override suspend fun captureScreenshot(localFile: File): AdbOperationResult<File> {
        return kadbManager
            .captureScreenshot(localFile)
            .logFailure(DiagnosticModule.Screenshot, "截图")
    }

    override suspend fun disconnect() = connectionMutex.withLock { disconnectLocked() }

    override suspend fun disconnectUsbIfActive(deviceName: String): Boolean {
        val client = kadbManager.sessionToken()
        val fastboot = fastbootOtgManager.currentSessionId()
        if (!isActiveUsbDevice(deviceName)) return false
        return connectionMutex.withLock {
            // The user can switch devices or reconnect on the same port while we wait.
            if (client !== kadbManager.sessionToken() || fastboot != fastbootOtgManager.currentSessionId() ||
                !isActiveUsbDevice(deviceName)
            ) return@withLock false
            disconnectLocked()
            true
        }
    }

    private fun endTrialConnection(event: TrialEvent) {
        if (connectedAt != 0L) TrialLog.record(event, millis = (System.nanoTime() - connectedAt) / 1_000_000)
        connectedAt = 0L
        vehicleSession.value = null
        vehicleSnapshotState.value = null
        vehicleReadTracker.onSessionChanged(null)
    }

    private suspend fun disconnectLocked() {
        endTrialConnection(TrialEvent.DISCONNECT)
        kadbManager.disconnect()
        fastbootOtgManager.disconnect()
        kadbManager.clearUsbFastbootSession()
        val next =
            recentDeviceState.value.map {
                it.copy(connectionState = ConnectionState.Disconnected)
            }
        recentDeviceState.value = next
        deviceInfoState.value = DeviceInfo()
        connectDurationState.value = null
        vehicleSnapshotState.value = null
        vehicleReadTracker.onSessionChanged(null)
    }

    override fun sessionKind(): AdbSessionKind = kadbManager.sessionKind()

    override fun isActiveUsbDevice(deviceName: String): Boolean {
        return kadbManager.isActiveUsbDevice(deviceName) ||
            fastbootOtgManager.currentDeviceName() == deviceName
    }

    private suspend fun persistConnectedDevice(connectedDevice: AdbDevice) {
        recentDeviceState.value = upsertRecentDevice(connectedDevice)
        if (connectedDevice.linkKind == AdbLinkKind.Wifi) {
            recentDeviceStore.upsert(
                connectedDevice.copy(connectionState = ConnectionState.Disconnected)
            )
        }

        val unknown = appString(R.string.unknown)
        if (connectedDevice.linkKind == AdbLinkKind.Wifi || connectedDevice.host == "usb-otg") {
            connectedAt = System.nanoTime()
            val infoResult = refreshDeviceInfoLocked()
            // A vendor may reject a general info query while the ADB transport is healthy.
            if (infoResult is AdbOperationResult.Success || kadbManager.isConnected()) {
                val sid = ++generation
                vehicleSnapshotState.value = null
                vehicleReadTracker.onSessionChanged(sid)
                vehicleSession.value = sid
                ReportContextTracker.updateSessionId("s-$sid")
            }
            if (infoResult is AdbOperationResult.Success) {
                val deviceName =
                    listOf(infoResult.data.brand, infoResult.data.model)
                        .filter { it != unknown }
                        .joinToString(" ")
                        .ifBlank { appString(R.string.repo_device_name_android) }
                val namedDevice = connectedDevice.copy(name = deviceName)
                recentDeviceState.value = upsertRecentDevice(namedDevice)
                if (namedDevice.linkKind == AdbLinkKind.Wifi) {
                    recentDeviceStore.upsert(
                        namedDevice.copy(connectionState = ConnectionState.Disconnected)
                    )
                }
            }
        }
    }

    private fun upsertRecentDevice(device: AdbDevice): List<AdbDevice> {
        val others =
            recentDeviceState.value.filter { it.id != device.id && it.linkKind == AdbLinkKind.Wifi }
        return (listOf(device) + others).take(MaxRecentDevices)
    }

    private fun markConnectedDevices(connectionState: ConnectionState) {
        val next =
            recentDeviceState.value.map { device ->
                if (device.connectionState == ConnectionState.Connected) {
                    device.copy(connectionState = connectionState)
                } else {
                    device
                }
            }
        recentDeviceState.value = next
    }

    private companion object {
        const val MaxRecentDevices = 8
    }
}

private fun <T> AdbOperationResult<T>.logFailure(
    module: DiagnosticModule,
    operation: String,
    target: String? = null,
): AdbOperationResult<T> {
    if (this is AdbOperationResult.Failure) {
        alsoLog(module, operation, target)
    }
    return this
}
