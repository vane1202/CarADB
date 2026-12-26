package com.sky22333.skyadb.ui.vehicle.center

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.center.ClassifiedVehicleApp
import com.sky22333.skyadb.vehicle.center.VehicleAppFilter
import com.sky22333.skyadb.vehicle.center.VehicleAppProtection
import com.sky22333.skyadb.vehicle.center.VehicleCenterProber
import com.sky22333.skyadb.vehicle.center.VehicleCenterSnapshot
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VehicleCenterUiState(
    val connected: Boolean = false,
    val deviceName: String = "",
    val sessionId: String? = null,
    val loading: Boolean = false,
    val snapshot: VehicleCenterSnapshot? = null,
    val selectedTab: Int = 0,
    val appFilter: VehicleAppFilter = VehicleAppFilter.ALL,
    val appQuery: String = "",
    val actionMessage: String? = null,
    val errorMessage: String? = null,
) {
    val filteredApps: List<ClassifiedVehicleApp>
        get() {
            val apps = snapshot?.classifiedApps.orEmpty()
            val byFilter = when (appFilter) {
                VehicleAppFilter.ALL -> apps
                VehicleAppFilter.PROTECTED_CORE -> apps.filter { it.protection == VehicleAppProtection.PROTECTED_CORE }
                VehicleAppFilter.KNOWN_OPTIONAL -> apps.filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
                VehicleAppFilter.UNKNOWN_PROTECTED -> apps.filter { it.protection == VehicleAppProtection.UNKNOWN_PROTECTED }
            }
            val q = appQuery.trim().lowercase()
            if (q.isEmpty()) return byFilter
            return byFilter.filter {
                q in it.packageName.lowercase() ||
                    q in it.appName.lowercase() ||
                    q in it.purposeLabel.lowercase()
            }
        }
}

class VehicleCenterViewModel(
    private val adbRepository: AdbRepository = AppServices.adbRepository,
    private val libraryRepository: VehicleLibraryRepository = AppServices.vehicleLibraryRepository,
    private val prober: VehicleCenterProber = VehicleCenterProber(adbRepository),
) : ViewModel() {
    private val state = MutableStateFlow(VehicleCenterUiState())
    val uiState: StateFlow<VehicleCenterUiState> = state.asStateFlow()

    private var probeJob: Job? = null

    init {
        viewModelScope.launch {
            adbRepository.recentDevices.collect { devices ->
                val connected = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val prevSession = state.value.sessionId
                val nextSession = connected?.id
                if (connected == null) {
                    probeJob?.cancel()
                    state.value = VehicleCenterUiState()
                } else if (nextSession != prevSession || !state.value.connected) {
                    probeJob?.cancel()
                    state.value = state.value.copy(
                        connected = true,
                        deviceName = connected.name,
                        sessionId = nextSession,
                        snapshot = null,
                        errorMessage = null,
                        actionMessage = null,
                    )
                    refresh()
                }
            }
        }
    }

    fun selectTab(index: Int) {
        state.value = state.value.copy(selectedTab = index)
    }

    fun setAppFilter(filter: VehicleAppFilter) {
        state.value = state.value.copy(appFilter = filter)
    }

    fun setAppQuery(query: String) {
        state.value = state.value.copy(appQuery = query)
    }

    fun refresh() {
        val sessionId = state.value.sessionId ?: return
        if (!state.value.connected || state.value.loading) return
        probeJob?.cancel()
        probeJob = viewModelScope.launch {
            state.value = state.value.copy(loading = true, errorMessage = null, actionMessage = null)
            try {
                val profiles = libraryRepository.loadIfNeeded().profiles
                val snapshot = prober.probe(sessionId = sessionId, libraryProfiles = profiles)
                if (state.value.sessionId != sessionId || !state.value.connected) return@launch
                state.value = state.value.copy(loading = false, snapshot = snapshot)
            } catch (ce: CancellationException) {
                state.value = state.value.copy(loading = false)
                throw ce
            } catch (error: Exception) {
                state.value = state.value.copy(
                    loading = false,
                    errorMessage = error.message ?: "车机中心探测失败",
                )
            }
        }
    }

    fun launchVerifiedHelper(packageName: String) {
        val helper = state.value.snapshot?.permissionHelpers
            ?.firstOrNull { it.packageName == packageName }
            ?: return
        if (!helper.verifiedForManualEntry) return
        viewModelScope.launch {
            when (val res = adbRepository.launchApp(packageName)) {
                is AdbOperationResult.Success -> {
                    state.value = state.value.copy(actionMessage = "已手动启动：${helper.displayName}")
                }
                is AdbOperationResult.Failure -> {
                    state.value = state.value.copy(errorMessage = "启动失败：${res.message}")
                }
            }
        }
    }
}
