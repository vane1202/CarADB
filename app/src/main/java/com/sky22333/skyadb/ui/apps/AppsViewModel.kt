package com.sky22333.skyadb.ui.apps

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.R
import android.graphics.Bitmap
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.apps.AppEnabledFilter
import com.sky22333.skyadb.apps.AppInspectHelpers
import com.sky22333.skyadb.apps.DeviceAppsProbe
import com.sky22333.skyadb.files.LocalFileManager
import com.sky22333.skyadb.i18n.appString
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceUser
import com.sky22333.skyadb.model.OperationStatus
import com.sky22333.skyadb.repository.AdbRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTargetAction {
    Launch,
    ForceStop,
    Freeze,
    Enable,
    Uninstall,
}

data class AppActionCapabilities(
    val launchEnabled: Boolean = true,
    val stopEnabled: Boolean = true,
    val freezeEnabled: Boolean = true,
    val enableEnabled: Boolean = true,
    val uninstallEnabled: Boolean = true,
    @param:StringRes val restrictionReasonRes: Int? = null,
) {
    fun isAllowed(action: AppTargetAction): Boolean = when (action) {
        AppTargetAction.Launch -> launchEnabled
        AppTargetAction.ForceStop -> stopEnabled
        AppTargetAction.Freeze -> freezeEnabled
        AppTargetAction.Enable -> enableEnabled
        AppTargetAction.Uninstall -> uninstallEnabled
    }

    companion object {
        val AllAllowed = AppActionCapabilities()

        fun forSelection(
            connected: Boolean,
            selectedUserId: Int?,
        ): AppActionCapabilities {
            if (!connected) {
                return AppActionCapabilities(
                    launchEnabled = false,
                    stopEnabled = false,
                    freezeEnabled = false,
                    enableEnabled = false,
                    uninstallEnabled = false,
                )
            }
            if (selectedUserId == null) {
                return AllAllowed
            }
            if (selectedUserId == 0) {
                // KadbManager.setAppEnabled(pkg, false) explicitly targets `--user 0`.
                // Uninstall, Enable, Launch, and ForceStop omit `--user` in the current protocol.
                return AppActionCapabilities(
                    launchEnabled = false,
                    stopEnabled = false,
                    freezeEnabled = true,
                    enableEnabled = false,
                    uninstallEnabled = false,
                    restrictionReasonRes = R.string.apps_user0_scope_restriction,
                )
            }
            // Secondary users (e.g. user 10): current protocol cannot bind `--user <id>`,
            // and Freeze hardcodes `--user 0`. Disable all write/control actions to prevent mis-targeting.
            return AppActionCapabilities(
                launchEnabled = false,
                stopEnabled = false,
                freezeEnabled = false,
                enableEnabled = false,
                uninstallEnabled = false,
                restrictionReasonRes = R.string.apps_secondary_user_scope_restriction,
            )
        }
    }
}

data class AppsUiState(
    val connected: Boolean = true,
    val deviceName: String = "",
    val sessionId: String? = null,
    val sessionToken: Long = 0L,
    val query: String = "",
    val filter: AppFilter = AppFilter.All,
    val enabledFilter: AppEnabledFilter = AppEnabledFilter.All,
    val users: List<DeviceUser> = emptyList(),
    val selectedUserId: Int? = null,
    val apps: List<AppInfo> = emptyList(),
    val inspectApp: AppInfo? = null,
    val iconRevision: Long = 0,
    val pendingAction: AppPendingAction? = null,
    val pendingExportPackage: String? = null,
    val operationStatus: OperationStatus = OperationStatus.Idle,
    val loading: Boolean = false,
) {
    val actionCapabilities: AppActionCapabilities
        get() = AppActionCapabilities.forSelection(
            connected = connected,
            selectedUserId = selectedUserId,
        )

    val hasActiveFilter: Boolean
        get() = query.isNotBlank() ||
            filter != AppFilter.All ||
            enabledFilter != AppEnabledFilter.All

    val filteredApps: List<AppInfo>
        get() = AppInspectHelpers.filterApps(
            apps = apps,
            query = query,
            isSystemFilter = when (filter) {
                AppFilter.All -> null
                AppFilter.User -> false
                AppFilter.System -> true
            },
            enabledFilter = enabledFilter,
        )
}

enum class AppFilter(@param:StringRes val labelRes: Int) {
    All(R.string.apps_filter_all),
    User(R.string.apps_filter_user),
    System(R.string.apps_filter_system),
}

sealed interface AppPendingAction {
    val packageName: String
    val sessionId: String?
    val sessionToken: Long
    val deviceName: String
    val selectedUserId: Int?

    data class Uninstall(
        override val packageName: String,
        override val sessionId: String? = null,
        override val sessionToken: Long = 0L,
        override val deviceName: String = "",
        override val selectedUserId: Int? = null,
    ) : AppPendingAction

    data class SetEnabled(
        override val packageName: String,
        val enabled: Boolean,
        val isSystem: Boolean,
        override val sessionId: String? = null,
        override val sessionToken: Long = 0L,
        override val deviceName: String = "",
        override val selectedUserId: Int? = null,
    ) : AppPendingAction
}

class AppsViewModel(
    private val fileManagerProvider: () -> LocalFileManager = { AppServices.localFileManager },
    private val adbRepository: AdbRepository = AppServices.adbRepository,
    private val useDeviceProbe: Boolean = true,
    private val scopeOverride: CoroutineScope? = null,
    private val textResolver: (Int, Array<out Any>) -> String = { resId, args -> appString(resId, *args) },
) : ViewModel() {
    private val workScope: CoroutineScope
        get() = scopeOverride ?: viewModelScope

    private fun text(@StringRes resId: Int, vararg args: Any): String = textResolver(resId, args)
    private val state = MutableStateFlow(
        AppsUiState(
            connected = adbRepository.sessionKind() != AdbSessionKind.None &&
                adbRepository.sessionKind() != AdbSessionKind.UsbFastboot,
        ),
    )
    val uiState: StateFlow<AppsUiState> = state.asStateFlow()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loadJob: Job? = null
    private var sessionCounter: Long = 0L
    private var lastConnectedKey: String? = null
    private var inFlightLoadKey: Pair<Long, Int?>? = null
    private var loadedKey: Pair<Long, Int?>? = null
    @Volatile private var probe: DeviceAppsProbe? = null

    init {
        workScope.launch {
            combine(adbRepository.recentDevices, adbRepository.vehicleSessionId) { devices, vSession ->
                devices to vSession
            }.collect { (devices, vSession) ->
                val active = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val kind = adbRepository.sessionKind()
                val isAdbConnected = active != null && kind != AdbSessionKind.None && kind != AdbSessionKind.UsbFastboot
                val nextKey = if (isAdbConnected) "${active.id}#${vSession ?: 0L}" else null
                if (!isAdbConnected) {
                    val wasConnected = state.value.connected || lastConnectedKey != null
                    if (wasConnected) {
                        sessionCounter++
                    }
                    lastConnectedKey = null
                    inFlightLoadKey = null
                    loadedKey = null
                    loadJob?.cancel()
                    state.update {
                        AppsUiState(
                            connected = false,
                            deviceName = "",
                            sessionId = null,
                            sessionToken = sessionCounter,
                            query = it.query,
                            filter = it.filter,
                            enabledFilter = it.enabledFilter,
                        )
                    }
                } else if (nextKey != lastConnectedKey || !state.value.connected) {
                    sessionCounter++
                    val nextToken = sessionCounter
                    lastConnectedKey = nextKey
                    inFlightLoadKey = null
                    loadedKey = null
                    loadJob?.cancel()
                    state.update {
                        AppsUiState(
                            connected = true,
                            deviceName = active.name,
                            sessionId = active.id,
                            sessionToken = nextToken,
                            query = it.query,
                            filter = it.filter,
                            enabledFilter = it.enabledFilter,
                        )
                    }
                    loadApps(force = true)
                }
            }
        }
    }

    fun clearFilters() {
        state.update { snapshot ->
            snapshot.copy(
                query = "",
                filter = AppFilter.All,
                enabledFilter = AppEnabledFilter.All,
            )
        }
    }

    fun onQueryChanged(value: String) {
        state.update { snapshot -> snapshot.copy(query = value) }
    }

    fun onFilterChanged(filter: AppFilter) {
        state.update { snapshot -> snapshot.copy(filter = filter) }
    }

    fun onEnabledFilterChanged(filter: AppEnabledFilter) {
        state.update { snapshot -> snapshot.copy(enabledFilter = filter) }
    }

    fun onUserSelected(userId: Int?) {
        if (state.value.selectedUserId == userId) return
        state.update { snapshot ->
            snapshot.copy(
                selectedUserId = userId,
                inspectApp = null,
                pendingAction = null,
                pendingExportPackage = null,
            )
        }
        loadApps(force = true)
    }

    fun onInspectApp(app: AppInfo?) {
        state.update { snapshot -> snapshot.copy(inspectApp = app) }
    }

    fun loadApps(force: Boolean = false) {
        val current = state.value
        if (!current.connected) return
        val targetUserId = current.selectedUserId
        val requestedToken = current.sessionToken
        val requestedSession = current.sessionId
        val loadKey = requestedToken to targetUserId
        if (!force) {
            if (loadJob?.isActive == true && inFlightLoadKey == loadKey) return
            if (loadedKey == loadKey) return
        }
        val previous = loadJob
        previous?.cancel()
        inFlightLoadKey = loadKey
        loadJob = workScope.launch {
            previous?.join()
            if (!state.value.connected ||
                state.value.sessionToken != requestedToken ||
                state.value.sessionId != requestedSession ||
                state.value.selectedUserId != targetUserId
            ) {
                return@launch
            }
            state.update { snapshot ->
                snapshot.copy(
                    loading = true,
                    operationStatus =
                        OperationStatus.Running(text(R.string.apps_loading_list)),
                )
            }
            val users = (adbRepository.listUsers() as? AdbOperationResult.Success)?.data.orEmpty()
            if (!isSameLoadContext(requestedToken, requestedSession, targetUserId)) return@launch
            if (targetUserId != null) {
                val perUser = adbRepository.listPackagesForUser(targetUserId)
                if (!isSameLoadContext(requestedToken, requestedSession, targetUserId)) return@launch
                if (inFlightLoadKey == loadKey) inFlightLoadKey = null
                loadedKey = loadKey
                state.update { snapshot ->
                    val probeMeta = snapshot.apps.associateBy { it.packageName }
                    val merged = (perUser as? AdbOperationResult.Success)?.data.orEmpty().map { item ->
                        val meta = probeMeta[item.packageName]
                        if (meta == null) item else item.copy(
                            label = if (item.label.isNotBlank() && item.label != item.packageName) item.label else meta.label,
                            apkSizeBytes = item.apkSizeBytes ?: meta.apkSizeBytes,
                            minSdkVersion = item.minSdkVersion ?: meta.minSdkVersion,
                            versionName = item.versionName ?: meta.versionName,
                        )
                    }
                    val keptInspect = snapshot.inspectApp?.let { sel -> merged.firstOrNull { it.packageName == sel.packageName } }
                    snapshot.copy(
                        users = users,
                        apps = merged,
                        inspectApp = keptInspect,
                        iconRevision = snapshot.iconRevision + 1,
                        loading = false,
                        operationStatus = when (perUser) {
                            is AdbOperationResult.Success -> OperationStatus.Success(text(R.string.apps_loaded_count, merged.size))
                            is AdbOperationResult.Failure -> OperationStatus.Failed(perUser.message, perUser.suggestion)
                        },
                    )
                }
                return@launch
            }
            if (!useDeviceProbe) {
                val listed = adbRepository.listPackages()
                if (!isSameLoadContext(requestedToken, requestedSession, targetUserId)) return@launch
                if (inFlightLoadKey == loadKey) inFlightLoadKey = null
                loadedKey = loadKey
                state.update { snapshot ->
                    val list = (listed as? AdbOperationResult.Success)?.data.orEmpty()
                    val keptInspect = snapshot.inspectApp?.let { sel -> list.firstOrNull { it.packageName == sel.packageName } }
                    snapshot.copy(
                        users = users,
                        apps = list,
                        inspectApp = keptInspect,
                        iconRevision = snapshot.iconRevision + 1,
                        loading = false,
                        operationStatus = when (listed) {
                            is AdbOperationResult.Success -> OperationStatus.Success(text(R.string.apps_loaded_count, list.size))
                            is AdbOperationResult.Failure -> OperationStatus.Failed(listed.message, listed.suggestion)
                        },
                    )
                }
                return@launch
            }
            try {
                val apps = withContext(Dispatchers.IO + NonCancellable) {
                    runCatching { probe?.close() }
                    probe = null
                    val opened = DeviceAppsProbe.open(AppServices.context, AppServices.kadbManager)
                    probe = opened
                    opened.list()
                }
                if (!isSameLoadContext(requestedToken, requestedSession, targetUserId)) return@launch
                if (inFlightLoadKey == loadKey) inFlightLoadKey = null
                loadedKey = loadKey
                state.update { snapshot ->
                    val keptInspect = snapshot.inspectApp?.let { sel -> apps.firstOrNull { it.packageName == sel.packageName } }
                    snapshot.copy(
                        users = users,
                        apps = apps,
                        inspectApp = keptInspect,
                        iconRevision = snapshot.iconRevision + 1,
                        loading = false,
                        operationStatus = OperationStatus.Success(text(R.string.apps_loaded_count, apps.size)),
                    )
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                withContext(Dispatchers.IO + NonCancellable) {
                    runCatching { probe?.close() }
                    probe = null
                }
                val fallback = adbRepository.listPackages()
                if (!isSameLoadContext(requestedToken, requestedSession, targetUserId)) return@launch
                if (inFlightLoadKey == loadKey) inFlightLoadKey = null
                loadedKey = loadKey
                state.update { snapshot ->
                    val list = (fallback as? AdbOperationResult.Success)?.data.orEmpty()
                    val keptInspect = snapshot.inspectApp?.let { sel -> list.firstOrNull { it.packageName == sel.packageName } }
                    snapshot.copy(
                        users = users,
                        apps = list,
                        inspectApp = keptInspect,
                        iconRevision = snapshot.iconRevision + 1,
                        loading = false,
                        operationStatus = when (fallback) {
                            is AdbOperationResult.Success -> OperationStatus.Failed(text(R.string.apps_probe_unavailable), text(R.string.apps_probe_unavailable_hint))
                            is AdbOperationResult.Failure -> OperationStatus.Failed(fallback.message, fallback.suggestion)
                        },
                    )
                }
            }
        }
    }

    private fun isSameLoadContext(
        requestedToken: Long,
        requestedSession: String?,
        targetUserId: Int?,
    ): Boolean {
        val snapshot = state.value
        return snapshot.connected &&
            snapshot.sessionToken == requestedToken &&
            snapshot.sessionId == requestedSession &&
            snapshot.selectedUserId == targetUserId
    }

    suspend fun loadIcon(packageName: String): Bitmap? =
        try { probe?.icon(packageName) }
        catch (_: java.io.IOException) { null }
        catch (_: IllegalStateException) { null }

    override fun onCleared() {
        val loading = loadJob
        cleanupScope.launch {
            loading?.join()
            runCatching { probe?.close() }
            probe = null
        }
        super.onCleared()
    }

    fun launchApp(packageName: String) {
        val snapshot = state.value
        val app = snapshot.apps.firstOrNull { it.packageName == packageName } ?: return
        if (!snapshot.actionCapabilities.launchEnabled || !app.enabled) {
            reportScopeBlocked(snapshot)
            return
        }
        runAppAction(
            runningText = text(R.string.apps_launching, packageName),
            expectedToken = snapshot.sessionToken,
            expectedSession = snapshot.sessionId,
            expectedUserId = snapshot.selectedUserId,
        ) {
            adbRepository.launchApp(packageName)
        }
    }

    fun forceStopApp(packageName: String) {
        val snapshot = state.value
        val app = snapshot.apps.firstOrNull { it.packageName == packageName } ?: return
        if (!snapshot.actionCapabilities.stopEnabled || !app.enabled) {
            reportScopeBlocked(snapshot)
            return
        }
        runAppAction(
            runningText = text(R.string.apps_stopping, packageName),
            expectedToken = snapshot.sessionToken,
            expectedSession = snapshot.sessionId,
            expectedUserId = snapshot.selectedUserId,
        ) {
            adbRepository.forceStopApp(packageName)
        }
    }

    fun uninstallApp(packageName: String) {
        val snapshot = state.value
        if (snapshot.apps.none { it.packageName == packageName }) return
        if (!snapshot.actionCapabilities.uninstallEnabled) {
            reportScopeBlocked(snapshot)
            return
        }
        state.update { current ->
            current.copy(
                pendingAction = AppPendingAction.Uninstall(
                    packageName = packageName,
                    sessionId = current.sessionId,
                    sessionToken = current.sessionToken,
                    deviceName = current.deviceName,
                    selectedUserId = current.selectedUserId,
                ),
            )
        }
    }

    fun setAppEnabled(app: AppInfo, enabled: Boolean) {
        val snapshot = state.value
        val currentApp = snapshot.apps.firstOrNull { it.packageName == app.packageName } ?: return
        val targetAction = if (enabled) AppTargetAction.Enable else AppTargetAction.Freeze
        if (!snapshot.actionCapabilities.isAllowed(targetAction)) {
            reportScopeBlocked(snapshot)
            return
        }
        state.update { current ->
            current.copy(
                pendingAction =
                    AppPendingAction.SetEnabled(
                        packageName = currentApp.packageName,
                        enabled = enabled,
                        isSystem = currentApp.isSystem,
                        sessionId = current.sessionId,
                        sessionToken = current.sessionToken,
                        deviceName = current.deviceName,
                        selectedUserId = current.selectedUserId,
                    ),
            )
        }
    }

    private fun reportScopeBlocked(snapshot: AppsUiState) {
        val reasonRes = snapshot.actionCapabilities.restrictionReasonRes ?: return
        val reason = if (snapshot.selectedUserId != null && snapshot.selectedUserId != 0) {
            text(reasonRes, snapshot.selectedUserId)
        } else {
            text(reasonRes)
        }
        state.update {
            it.copy(
                operationStatus = OperationStatus.Failed(
                    text = text(R.string.apps_target_blocked_title),
                    suggestion = reason,
                ),
            )
        }
    }

    fun requestExport(packageName: String) {
        if (!state.value.connected) return
        state.update { snapshot -> snapshot.copy(pendingExportPackage = packageName) }
    }

    fun exportPendingApp(uri: Uri?) {
        val snapshotBefore = state.value
        val packageName = snapshotBefore.pendingExportPackage ?: return
        state.update { snapshot -> snapshot.copy(pendingExportPackage = null) }
        if (uri == null || !snapshotBefore.connected) return

        val expectedToken = snapshotBefore.sessionToken
        state.update { snapshot ->
            snapshot.copy(
                operationStatus =
                    OperationStatus.Running(text(R.string.common_exporting_arg, packageName))
            )
        }
        workScope.launch(Dispatchers.IO) {
            if (state.value.sessionToken != expectedToken) return@launch
            val target = fileManagerProvider().createExportApkFile(packageName)
            try {
                when (val result = adbRepository.exportAppApk(packageName, target)) {
                    is AdbOperationResult.Success -> saveExportedApk(result.data, uri)
                    is AdbOperationResult.Failure -> {
                        state.update { snapshot ->
                            snapshot.copy(
                                operationStatus =
                                    OperationStatus.Failed(result.message, result.suggestion)
                            )
                        }
                    }
                }
            } finally {
                runCatching { target.delete() }
            }
        }
    }

    fun cancelPendingAction() {
        state.update { snapshot -> snapshot.copy(pendingAction = null) }
    }

    fun confirmPendingAction() {
        val snapshot = state.value
        val action = snapshot.pendingAction ?: return
        state.update { current -> current.copy(pendingAction = null) }

        val targetAction = when (action) {
            is AppPendingAction.Uninstall -> AppTargetAction.Uninstall
            is AppPendingAction.SetEnabled ->
                if (action.enabled) AppTargetAction.Enable else AppTargetAction.Freeze
        }
        val currentApp = snapshot.apps.firstOrNull { it.packageName == action.packageName }
        val sessionMatches = snapshot.connected &&
            snapshot.sessionId == action.sessionId &&
            snapshot.sessionToken == action.sessionToken
        val userMatches = snapshot.selectedUserId == action.selectedUserId
        val appMatches = currentApp != null && when (action) {
            is AppPendingAction.Uninstall -> true
            is AppPendingAction.SetEnabled ->
                currentApp.enabled != action.enabled && currentApp.isSystem == action.isSystem
        }
        if (!sessionMatches || !userMatches || !appMatches || !snapshot.actionCapabilities.isAllowed(targetAction)) {
            state.update { current ->
                current.copy(
                    operationStatus = OperationStatus.Failed(
                        text = text(R.string.apps_target_changed_title),
                        suggestion = text(R.string.apps_target_changed_hint),
                    ),
                )
            }
            return
        }

        when (action) {
            is AppPendingAction.Uninstall ->
                runAppAction(
                    runningText = text(R.string.apps_uninstalling, action.packageName),
                    refreshAfterSuccess = true,
                    expectedToken = action.sessionToken,
                    expectedSession = action.sessionId,
                    expectedUserId = action.selectedUserId,
                ) {
                    adbRepository.uninstall(action.packageName)
                }
            is AppPendingAction.SetEnabled ->
                runAppAction(
                    runningText =
                        if (action.enabled) {
                            text(R.string.apps_enabling, action.packageName)
                        } else {
                            text(R.string.apps_disabling, action.packageName)
                        },
                    refreshAfterSuccess = true,
                    expectedToken = action.sessionToken,
                    expectedSession = action.sessionId,
                    expectedUserId = action.selectedUserId,
                ) {
                    adbRepository.setAppEnabled(action.packageName, action.enabled)
                }
        }
    }

    private fun runAppAction(
        runningText: String,
        refreshAfterSuccess: Boolean = false,
        expectedToken: Long,
        expectedSession: String?,
        expectedUserId: Int?,
        action: suspend () -> AdbOperationResult<Unit>,
    ) {
        if (!isSameLoadContext(expectedToken, expectedSession, expectedUserId)) return
        state.update { snapshot ->
            snapshot.copy(operationStatus = OperationStatus.Running(runningText))
        }
        workScope.launch {
            if (!isSameLoadContext(expectedToken, expectedSession, expectedUserId)) return@launch
            when (val result = action()) {
                is AdbOperationResult.Success -> {
                    if (!isSameLoadContext(expectedToken, expectedSession, expectedUserId)) return@launch
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Success(text(R.string.apps_operation_complete))
                        )
                    }
                    if (refreshAfterSuccess) {
                        loadApps(force = true)
                    }
                }
                is AdbOperationResult.Failure -> {
                    if (!isSameLoadContext(expectedToken, expectedSession, expectedUserId)) return@launch
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Failed(result.message, result.suggestion)
                        )
                    }
                }
            }
        }
    }

    private fun saveExportedApk(file: File, uri: Uri) {
        runCatching {
                fileManagerProvider().copyToUri(file, uri)
            }
            .fold(
                onSuccess = {
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Success(text(R.string.apps_export_complete))
                        )
                    }
                },
                onFailure = { error ->
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Failed(
                                    text = text(R.string.apps_save_apk_failed),
                                    suggestion =
                                        error.message ?: text(R.string.apps_save_apk_hint),
                                )
                        )
                    }
                },
            )
    }
}
