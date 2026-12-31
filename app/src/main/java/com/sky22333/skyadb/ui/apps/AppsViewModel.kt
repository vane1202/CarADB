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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppsUiState(
    val connected: Boolean = true,
    val deviceName: String = "",
    val sessionId: String? = null,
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

    data class Uninstall(override val packageName: String) : AppPendingAction

    data class SetEnabled(
        override val packageName: String,
        val enabled: Boolean,
        val isSystem: Boolean,
    ) : AppPendingAction
}

class AppsViewModel(
    private val fileManager: LocalFileManager = AppServices.localFileManager,
    private val adbRepository: AdbRepository = AppServices.adbRepository,
) : ViewModel() {
    private val state = MutableStateFlow(
        AppsUiState(
            connected = adbRepository.sessionKind() != AdbSessionKind.None &&
                adbRepository.sessionKind() != AdbSessionKind.UsbFastboot,
        ),
    )
    val uiState: StateFlow<AppsUiState> = state.asStateFlow()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loadJob: Job? = null
    @Volatile private var probe: DeviceAppsProbe? = null

    init {
        viewModelScope.launch {
            adbRepository.recentDevices.collect { devices ->
                val active = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val kind = adbRepository.sessionKind()
                val isAdbConnected = active != null && kind != AdbSessionKind.None && kind != AdbSessionKind.UsbFastboot
                val nextSession = if (isAdbConnected) active.id else null
                val prevSession = state.value.sessionId
                if (!isAdbConnected) {
                    loadJob?.cancel()
                    state.update {
                        AppsUiState(
                            connected = false,
                            deviceName = "",
                            sessionId = null,
                            query = it.query,
                            filter = it.filter,
                            enabledFilter = it.enabledFilter,
                        )
                    }
                } else if (nextSession != prevSession || !state.value.connected) {
                    loadJob?.cancel()
                    state.update {
                        AppsUiState(
                            connected = true,
                            deviceName = active.name,
                            sessionId = nextSession,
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
        state.update { snapshot -> snapshot.copy(selectedUserId = userId) }
        loadApps(force = true)
    }

    fun onInspectApp(app: AppInfo?) {
        state.update { snapshot -> snapshot.copy(inspectApp = app) }
    }

    fun loadApps(force: Boolean = false) {
        if (!state.value.connected) return
        if (!force && state.value.apps.isNotEmpty()) return
        val previous = loadJob
        previous?.cancel()
        val targetUserId = state.value.selectedUserId
        val requestedSession = state.value.sessionId
        loadJob = viewModelScope.launch {
            previous?.join()
            if (!state.value.connected || state.value.sessionId != requestedSession) return@launch
            state.update { snapshot ->
                snapshot.copy(
                    loading = true,
                    operationStatus =
                        OperationStatus.Running(appString(R.string.apps_loading_list)),
                )
            }
            val users = (adbRepository.listUsers() as? AdbOperationResult.Success)?.data.orEmpty()
            if (state.value.sessionId != requestedSession) return@launch
            if (targetUserId != null) {
                val perUser = adbRepository.listPackagesForUser(targetUserId)
                if (state.value.sessionId != requestedSession) return@launch
                state.update { snapshot ->
                    val probeMeta = snapshot.apps.associateBy { it.packageName }
                    val merged = (perUser as? AdbOperationResult.Success)?.data.orEmpty().map { item ->
                        val meta = probeMeta[item.packageName]
                        if (meta == null) item else item.copy(
                            label = meta.label,
                            apkSizeBytes = meta.apkSizeBytes,
                            minSdkVersion = meta.minSdkVersion,
                            versionName = meta.versionName,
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
                            is AdbOperationResult.Success -> OperationStatus.Success(appString(R.string.apps_loaded_count, merged.size))
                            is AdbOperationResult.Failure -> OperationStatus.Failed(perUser.message, perUser.suggestion)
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
                if (state.value.sessionId != requestedSession) return@launch
                state.update { snapshot ->
                    val keptInspect = snapshot.inspectApp?.let { sel -> apps.firstOrNull { it.packageName == sel.packageName } }
                    snapshot.copy(
                        users = users,
                        apps = apps,
                        inspectApp = keptInspect,
                        iconRevision = snapshot.iconRevision + 1,
                        loading = false,
                        operationStatus = OperationStatus.Success(appString(R.string.apps_loaded_count, apps.size)),
                    )
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                withContext(Dispatchers.IO + NonCancellable) {
                    runCatching { probe?.close() }
                    probe = null
                }
                val fallback = adbRepository.listPackages()
                if (state.value.sessionId != requestedSession) return@launch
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
                            is AdbOperationResult.Success -> OperationStatus.Failed(appString(R.string.apps_probe_unavailable), appString(R.string.apps_probe_unavailable_hint))
                            is AdbOperationResult.Failure -> OperationStatus.Failed(fallback.message, fallback.suggestion)
                        },
                    )
                }
            }
        }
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
        runAppAction(appString(R.string.apps_launching, packageName)) {
            adbRepository.launchApp(packageName)
        }
    }

    fun forceStopApp(packageName: String) {
        runAppAction(appString(R.string.apps_stopping, packageName)) {
            adbRepository.forceStopApp(packageName)
        }
    }

    fun uninstallApp(packageName: String) {
        state.update { snapshot ->
            snapshot.copy(pendingAction = AppPendingAction.Uninstall(packageName))
        }
    }

    fun setAppEnabled(app: AppInfo, enabled: Boolean) {
        state.update { snapshot ->
            snapshot.copy(
                pendingAction =
                    AppPendingAction.SetEnabled(
                        packageName = app.packageName,
                        enabled = enabled,
                        isSystem = app.isSystem,
                    )
            )
        }
    }

    fun requestExport(packageName: String) {
        state.update { snapshot -> snapshot.copy(pendingExportPackage = packageName) }
    }

    fun exportPendingApp(uri: Uri?) {
        val packageName = state.value.pendingExportPackage ?: return
        state.update { snapshot -> snapshot.copy(pendingExportPackage = null) }
        if (uri == null) return

        state.update { snapshot ->
            snapshot.copy(
                operationStatus =
                    OperationStatus.Running(appString(R.string.common_exporting_arg, packageName))
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val target = fileManager.createExportApkFile(packageName)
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
        val action = state.value.pendingAction ?: return
        state.update { snapshot -> snapshot.copy(pendingAction = null) }
        when (action) {
            is AppPendingAction.Uninstall ->
                runAppAction(
                    runningText = appString(R.string.apps_uninstalling, action.packageName),
                    refreshAfterSuccess = true,
                ) {
                    adbRepository.uninstall(action.packageName)
                }
            is AppPendingAction.SetEnabled ->
                runAppAction(
                    runningText =
                        if (action.enabled) {
                            appString(R.string.apps_enabling, action.packageName)
                        } else {
                            appString(R.string.apps_disabling, action.packageName)
                        },
                    refreshAfterSuccess = true,
                ) {
                    adbRepository.setAppEnabled(action.packageName, action.enabled)
                }
        }
    }

    private fun runAppAction(
        runningText: String,
        refreshAfterSuccess: Boolean = false,
        action: suspend () -> AdbOperationResult<Unit>,
    ) {
        state.update { snapshot ->
            snapshot.copy(operationStatus = OperationStatus.Running(runningText))
        }
        viewModelScope.launch {
            when (val result = action()) {
                is AdbOperationResult.Success -> {
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Success(appString(R.string.apps_operation_complete))
                        )
                    }
                    if (refreshAfterSuccess) {
                        loadApps(force = true)
                    }
                }
                is AdbOperationResult.Failure -> {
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
                fileManager.copyToUri(file, uri)
            }
            .fold(
                onSuccess = {
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Success(appString(R.string.apps_export_complete))
                        )
                    }
                },
                onFailure = { error ->
                    state.update { snapshot ->
                        snapshot.copy(
                            operationStatus =
                                OperationStatus.Failed(
                                    text = appString(R.string.apps_save_apk_failed),
                                    suggestion =
                                        error.message ?: appString(R.string.apps_save_apk_hint),
                                )
                        )
                    }
                },
            )
    }
}
