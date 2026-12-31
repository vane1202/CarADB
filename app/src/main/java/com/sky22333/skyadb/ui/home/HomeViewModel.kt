package com.sky22333.skyadb.ui.home

import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.data.AppSettingsStore
import com.sky22333.skyadb.diagnostics.UsbDiagnostics
import com.sky22333.skyadb.diagnostics.UsbStage
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.ui.state.ConnectionStatusKind
import com.sky22333.skyadb.ui.state.DeviceSessionPresentation
import com.sky22333.skyadb.ui.state.DeviceSessionPresentationMapper
import com.sky22333.skyadb.usb.UsbConnectionPhase
import com.sky22333.skyadb.usb.UsbConnectionStateMachine
import com.sky22333.skyadb.usb.UsbOtgActions
import com.sky22333.skyadb.usb.UsbOtgAttachment
import com.sky22333.skyadb.usb.UsbOtgMode
import com.sky22333.skyadb.usb.UsbPermissionEvent
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import com.sky22333.skyadb.validation.NetworkInputValidator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class HomeConnectionPhase {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    AUTH_FAILED,
    LOST_OR_DISCONNECTED,
}

data class HomeUiState(
    val endpoint: String = "",
    val defaultPort: Int = 5555,
    val recentDevices: List<AdbDevice> = emptyList(),
    val usbAttachments: List<UsbOtgAttachment> = emptyList(),
    val endpointError: String? = null,
    val connectEnabled: Boolean = false,
    val canDisconnect: Boolean = false,
    val operationStatus: OperationStatus = OperationStatus.Idle,
    val connectingUsbDeviceName: String? = null,
    val usbPhase: UsbConnectionPhase = UsbConnectionPhase.DISCONNECTED,
    val usbSessionId: Long = 0L,
    val connectionPhase: HomeConnectionPhase = HomeConnectionPhase.DISCONNECTED,
    val connectedDevice: AdbDevice? = null,
    val deviceInfo: DeviceInfo = DeviceInfo(),
    val vehicleSnapshot: VehicleSnapshot? = null,
    val connectDurationMillis: Long? = null,
    val vehicleSessionId: Long? = null,
    val sessionKind: AdbSessionKind = AdbSessionKind.None,
    val matchedProfileId: String? = null,
    val matchedProfileTitle: String? = null,
    val sessionPresentation: DeviceSessionPresentation = DeviceSessionPresentation(),
    val statusDetail: String? = null,
)

class HomeViewModel(
    private val adbRepository: AdbRepository = AppServices.adbRepository,
    private val settingsStore: AppSettingsStore? = AppServices.settingsStore,
    private val usbActions: UsbOtgActions? = AppServices.usbOtgActions,
    private val attachments: StateFlow<List<UsbOtgAttachment>> = AppServices.usbOtgHost.attachments,
    private val vehicleLibraryRepository: VehicleLibraryRepository = AppServices.vehicleLibraryRepository,
    workScopeOverride: CoroutineScope? = null,
    initialState: HomeUiState? = null,
) : ViewModel() {
    private val workScope: CoroutineScope = workScopeOverride ?: viewModelScope
    private val state = MutableStateFlow(initialState ?: HomeUiState())
    val uiState: StateFlow<HomeUiState> = state.asStateFlow()

    private var connectionJob: Job? = null
    private var permissionTimeoutJob: Job? = null
    private var permissionAttempt: UsbDiagnostics? = null
    private val usbStateMachine = UsbConnectionStateMachine()

    private var hadActiveConnection = false
    private var catalogLoaded = false
    private var latestReadState: VehicleReadState = VehicleReadState()

    init {
        workScope.launch {
            vehicleLibraryRepository.loadIfNeeded()
            catalogLoaded = true
            updatePresentation()
        }
        workScope.launch {
            vehicleLibraryRepository.catalog.collect { loaded ->
                if (loaded.profiles.isNotEmpty()) {
                    catalogLoaded = true
                }
                updatePresentation()
            }
        }
        workScope.launch {
            adbRepository.recentDevices.collect { devices ->
                val activeDevice = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val currentSessionKind = adbRepository.sessionKind()
                val isConnected = activeDevice != null || currentSessionKind != AdbSessionKind.None
                if (isConnected) hadActiveConnection = true
                val offlineDevice = devices.firstOrNull { it.connectionState == ConnectionState.Offline }
                val nextPhase = when {
                    isConnected -> HomeConnectionPhase.CONNECTED
                    state.value.connectionPhase == HomeConnectionPhase.CONNECTING -> HomeConnectionPhase.CONNECTING
                    state.value.connectionPhase == HomeConnectionPhase.AUTH_FAILED -> HomeConnectionPhase.AUTH_FAILED
                    offlineDevice != null || (hadActiveConnection && !isConnected) -> HomeConnectionPhase.LOST_OR_DISCONNECTED
                    else -> HomeConnectionPhase.DISCONNECTED
                }
                state.value =
                    state.value.copy(
                        recentDevices = devices,
                        canDisconnect = isConnected,
                        connectedDevice = activeDevice,
                        sessionKind = currentSessionKind,
                        connectionPhase = nextPhase,
                        vehicleSnapshot = if (isConnected) state.value.vehicleSnapshot else null,
                    )
                updatePresentation()
            }
        }
        workScope.launch {
            adbRepository.selectedDeviceInfo.collect { info ->
                state.value = state.value.copy(deviceInfo = info)
                updatePresentation()
            }
        }
        workScope.launch {
            adbRepository.currentVehicleSnapshot.collect { snap ->
                state.value = state.value.copy(vehicleSnapshot = snap)
                updatePresentation()
            }
        }
        workScope.launch {
            adbRepository.currentVehicleReadState.collect { readState ->
                latestReadState = readState
                updatePresentation()
            }
        }
        workScope.launch {
            adbRepository.lastConnectDurationMillis.collect { duration ->
                state.value = state.value.copy(connectDurationMillis = duration)
            }
        }
        workScope.launch {
            adbRepository.vehicleSessionId.collect { sid ->
                val currentSnap = state.value.vehicleSnapshot?.takeIf { sid != null && it.sessionId == sid }
                state.value = state.value.copy(
                    vehicleSessionId = sid,
                    vehicleSnapshot = currentSnap,
                )
                updatePresentation()
            }
        }
        workScope.launch {
            settingsStore?.settings?.collect { settings ->
                val current = state.value
                val validation = validateForm(current.endpoint, settings.defaultPort)
                state.value = current.copy(
                    defaultPort = settings.defaultPort,
                    endpointError = validation.error,
                    connectEnabled = validation.isValid && connectionJob?.isActive != true,
                )
            }
        }
        workScope.launch {
            attachments.collect { devices ->
                state.value = state.value.copy(usbAttachments = devices)
            }
        }
        workScope.launch {
            usbActions?.events?.collect { event ->
                when (event) {
                    is UsbPermissionEvent.Granted -> if (awaitingPermission(event.deviceName)) {
                        permissionTimeoutJob?.cancel()
                        permissionAttempt?.complete()
                        connectUsbOtg(event.deviceName, usbStateMachine.current.sessionId)
                    }
                    is UsbPermissionEvent.Denied -> if (awaitingPermission(event.deviceName)) {
                        permissionTimeoutJob?.cancel()
                        permissionAttempt?.failure(reason = R.string.home_usb_permission_denied)
                        permissionAttempt = null
                        val sid = usbStateMachine.current.sessionId
                        usbStateMachine.markCancelled(sid, "USB permission denied")
                        state.value =
                            state.value.copy(
                                connectingUsbDeviceName = null,
                                usbPhase = usbStateMachine.current.phase,
                                connectionPhase = HomeConnectionPhase.AUTH_FAILED,
                                statusDetail = appString(R.string.home_usb_permission_denied),
                                connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                                operationStatus =
                                    OperationStatus.Failed(
                                        text = appString(R.string.home_usb_permission_denied),
                                        suggestion = appString(R.string.home_usb_permission_hint),
                                    ),
                            )
                        updatePresentation()
                    }
                    is UsbPermissionEvent.Detached -> onUsbDeviceDetached(event.deviceName)
                }
            }
        }
        refreshUsbDevices()
    }

    fun refreshUsbDevices() {
        usbActions?.refresh()
    }

    fun onEndpointChanged(value: String) {
        updateForm(value)
    }

    fun onRecentDeviceSelected(device: AdbDevice) {
        updateForm("${device.host}:${device.port}")
    }

    fun onDiscoveredEndpointSelected(host: String, port: Int) {
        updateForm("$host:$port")
        onConnectClicked()
    }

    fun onPairedHostPrepared(host: String) {
        val current = state.value
        val port = NetworkInputValidator.endpoint(current.endpoint, current.defaultPort).port ?: current.defaultPort
        updateForm("$host:$port")
        state.value = state.value.copy(
            operationStatus = OperationStatus.Success(appString(R.string.home_pairing_success_ip_filled)),
        )
    }

    fun onDisconnectClicked() {
        TrialLog.record(TrialEvent.MANUAL)
        permissionAttempt = null
        connectionJob?.cancel()
        workScope.launch {
            adbRepository.disconnect()
            state.value =
                state.value.copy(
                    canDisconnect = false,
                    connectedDevice = null,
                    vehicleSnapshot = null,
                    connectDurationMillis = null,
                    vehicleSessionId = null,
                    sessionKind = AdbSessionKind.None,
                    matchedProfileId = null,
                    matchedProfileTitle = null,
                    connectingUsbDeviceName = null,
                    connectionPhase = HomeConnectionPhase.LOST_OR_DISCONNECTED,
                    statusDetail = appString(R.string.home_disconnected),
                    operationStatus =
                        OperationStatus.Success(appString(R.string.home_disconnected)),
                )
            updatePresentation()
        }
    }

    fun onConnectClicked() {
        val current = state.value
        val validation = validateForm(current.endpoint, current.defaultPort)
        if (!validation.isValid) {
            state.value =
                current.copy(
                    endpointError = validation.error,
                    connectEnabled = false,
                    operationStatus =
                        OperationStatus.Failed(
                            text = appString(R.string.home_cannot_connect),
                            suggestion = appString(R.string.home_check_ip_port),
                        ),
                )
            return
        }

        permissionAttempt = null
        state.value =
            current.copy(
                connectingUsbDeviceName = null,
                endpointError = validation.error,
                connectEnabled = false,
                connectionPhase = HomeConnectionPhase.CONNECTING,
                statusDetail = appString(R.string.home_connecting, validation.host, validation.port.toString()),
                operationStatus =
                    OperationStatus.Running(
                        appString(R.string.home_connecting, validation.host, validation.port.toString())
                    ),
            )
        updatePresentation()

        connectionJob?.cancel()
        connectionJob = workScope.launch {
            when (val result = adbRepository.connect(validation.host, requireNotNull(validation.port))) {
                is AdbOperationResult.Success -> {
                    state.value =
                        state.value.copy(
                            connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                            canDisconnect = true,
                            connectionPhase = HomeConnectionPhase.CONNECTED,
                            statusDetail = null,
                            operationStatus =
                                OperationStatus.Success(
                                    appString(R.string.home_connect_success, result.data)
                                ),
                        )
                    updatePresentation()
                }
                is AdbOperationResult.Failure -> {
                    val isAuthErr = result.message.contains("授权") || result.message.contains("权限") || result.cause is SecurityException
                    state.value =
                        state.value.copy(
                            connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                            connectionPhase = if (isAuthErr) HomeConnectionPhase.AUTH_FAILED else HomeConnectionPhase.DISCONNECTED,
                            statusDetail = result.message,
                            operationStatus =
                                OperationStatus.Failed(result.message, result.suggestion),
                        )
                    updatePresentation()
                }
            }
        }
    }

    private fun awaitingPermission(deviceName: String) =
        permissionAttempt != null && state.value.connectingUsbDeviceName == deviceName

    fun onUsbConnectClicked(deviceName: String) {
        if (awaitingPermission(deviceName) || connectionJob?.isActive == true) return
        val attachment =
            state.value.usbAttachments.firstOrNull { it.deviceName == deviceName } ?: return
        val sessionId = usbStateMachine.beginDetection(deviceName) ?: return
        if (!attachment.hasPermission) {
            permissionAttempt = UsbDiagnostics(UsbStage.HostPermission)
            usbStateMachine.requestPermission(sessionId)
            state.value =
                state.value.copy(
                    connectingUsbDeviceName = deviceName,
                    usbPhase = usbStateMachine.current.phase,
                    usbSessionId = sessionId,
                    operationStatus =
                        OperationStatus.Running(appString(R.string.home_waiting_usb_permission)),
                )
            permissionTimeoutJob?.cancel()
            permissionTimeoutJob = viewModelScope.launch {
                delay(15_000L)
                if (awaitingPermission(deviceName) && usbStateMachine.current.sessionId == sessionId) {
                    permissionAttempt?.failure(reason = R.string.home_usb_permission_denied)
                    permissionAttempt = null
                    usbStateMachine.markCancelled(sessionId, "USB permission timeout")
                    state.value = state.value.copy(
                        connectingUsbDeviceName = null,
                        usbPhase = usbStateMachine.current.phase,
                        connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                        operationStatus = OperationStatus.Failed(
                            text = appString(R.string.home_usb_permission_denied),
                            suggestion = appString(R.string.home_usb_permission_hint),
                        ),
                    )
                }
            }
            usbActions?.askPermission(deviceName)
            return
        }
        connectUsbOtg(deviceName, sessionId)
    }

    /** 官方 USB Host 文档：Detached 仅应清理与该 [UsbDevice] 的通信。 根因：此前对任意拔出都 disconnect，会误杀 Wi‑Fi ADB 会话。 */
    private suspend fun onUsbDeviceDetached(deviceName: String) {
        val connecting = state.value.connectingUsbDeviceName == deviceName
        if (connecting) {
            permissionTimeoutJob?.cancel()
            permissionAttempt = null
        }
        usbStateMachine.onDetached(deviceName)
        if (adbRepository.disconnectUsbIfActive(deviceName)) {
            state.value =
                state.value.copy(
                    connectingUsbDeviceName = null,
                    usbPhase = UsbConnectionPhase.DISCONNECTED,
                    canDisconnect = false,
                    operationStatus =
                        OperationStatus.Success(appString(R.string.repo_usb_device_disconnected)),
                )
            return
        }
        if (connecting) {
            connectionJob?.cancel()
            state.value =
                state.value.copy(
                    connectingUsbDeviceName = null,
                    usbPhase = UsbConnectionPhase.DISCONNECTED,
                    connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                    operationStatus =
                        OperationStatus.Failed(
                            appString(R.string.repo_usb_device_disconnected),
                            appString(R.string.usb_connection_hint),
                        ),
                )
        }
    }

    private fun connectUsbOtg(deviceName: String, sessionId: Long) {
        permissionTimeoutJob?.cancel()
        permissionAttempt = null
        val attachment = state.value.usbAttachments.firstOrNull { it.deviceName == deviceName }
        val modeLabel =
            when (attachment?.mode) {
                UsbOtgMode.Adb -> "ADB"
                UsbOtgMode.Fastboot -> "Fastboot"
                null -> "USB"
            }
        usbStateMachine.beginAdbAuthorizing(sessionId)
        state.value =
            state.value.copy(
                connectingUsbDeviceName = deviceName,
                usbPhase = usbStateMachine.current.phase,
                usbSessionId = sessionId,
                connectionPhase = HomeConnectionPhase.CONNECTING,
                statusDetail = appString(R.string.home_usb_otg_connecting, modeLabel),
                connectEnabled = false,
                operationStatus =
                    OperationStatus.Running(appString(R.string.home_usb_otg_connecting, modeLabel)),
            )
        updatePresentation()
        connectionJob?.cancel()
        connectionJob = workScope.launch {
            when (val result = adbRepository.connectUsbOtg(deviceName)) {
                is AdbOperationResult.Success -> {
                    if (usbStateMachine.current.sessionId != sessionId) return@launch
                    usbStateMachine.markReady(sessionId)
                    state.value =
                        state.value.copy(
                            connectingUsbDeviceName = null,
                            usbPhase = usbStateMachine.current.phase,
                            connectionPhase = HomeConnectionPhase.CONNECTED,
                            statusDetail = null,
                            connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                            canDisconnect = true,
                            operationStatus =
                                OperationStatus.Success(
                                    appString(R.string.home_usb_connect_success, result.data)
                                ),
                        )
                    updatePresentation()
                }
                is AdbOperationResult.Failure -> {
                    if (usbStateMachine.current.sessionId != sessionId) return@launch
                    usbStateMachine.markError(sessionId, result.message)
                    val isAuthErr = result.message.contains("授权") || result.message.contains("权限") || result.cause is SecurityException
                    state.value =
                        state.value.copy(
                            connectingUsbDeviceName = null,
                            usbPhase = usbStateMachine.current.phase,
                            connectionPhase = if (isAuthErr) HomeConnectionPhase.AUTH_FAILED else HomeConnectionPhase.DISCONNECTED,
                            statusDetail = result.message,
                            connectEnabled = validateForm(state.value.endpoint, state.value.defaultPort).isValid,
                            operationStatus =
                                OperationStatus.Failed(result.message, result.suggestion),
                        )
                    updatePresentation()
                }
            }
        }
    }

    private fun updatePresentation() {
        val current = state.value
        val profiles = vehicleLibraryRepository.catalog.value.profiles
        val connectionKind = when (current.connectionPhase) {
            HomeConnectionPhase.CONNECTED -> if (current.sessionKind == AdbSessionKind.UsbFastboot) {
                ConnectionStatusKind.CONNECTED_FASTBOOT
            } else {
                ConnectionStatusKind.CONNECTED_ADB
            }
            HomeConnectionPhase.CONNECTING -> ConnectionStatusKind.CONNECTING
            HomeConnectionPhase.AUTH_FAILED -> ConnectionStatusKind.AUTH_FAILED
            HomeConnectionPhase.LOST_OR_DISCONNECTED -> ConnectionStatusKind.LOST_OR_DISCONNECTED
            HomeConnectionPhase.DISCONNECTED -> ConnectionStatusKind.DISCONNECTED
        }
        val presentation = DeviceSessionPresentationMapper.map(
            connectionKind = connectionKind,
            sessionKind = current.sessionKind,
            fallbackLinkKind = current.connectedDevice?.linkKind,
            connectedDeviceName = current.connectedDevice?.name,
            deviceInfo = current.deviceInfo,
            activeSessionId = current.vehicleSessionId,
            readState = latestReadState,
            snapshot = current.vehicleSnapshot,
            catalogLoaded = catalogLoaded,
            profiles = profiles,
        )
        state.value = current.copy(
            matchedProfileId = presentation.match.confirmedProfileId,
            matchedProfileTitle = presentation.match.confirmedProfileTitle,
            sessionPresentation = presentation,
        )
    }

    private fun updateForm(endpoint: String) {
        if (connectionJob?.isActive == true) return
        val validation = validateForm(endpoint, state.value.defaultPort)
        state.value = state.value.copy(
            endpoint = endpoint,
            endpointError = validation.error,
            connectEnabled = validation.isValid,
            operationStatus = OperationStatus.Idle,
        )
    }

    private fun validateForm(endpoint: String, defaultPort: Int): ValidationResult {
        val result = NetworkInputValidator.endpoint(endpoint, defaultPort)
        return ValidationResult(
            host = result.host,
            port = result.port,
            error = result.ipError?.let(::appString) ?: result.portError?.resolve(AppServices.context),
            isValid = result.isValid,
        )
    }
}

private data class ValidationResult(
    val host: String,
    val port: Int?,
    val error: String?,
    val isValid: Boolean,
)
