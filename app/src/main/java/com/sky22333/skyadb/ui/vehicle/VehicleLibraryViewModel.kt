package com.sky22333.skyadb.ui.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.CurrentSessionReadStatus
import com.sky22333.skyadb.vehicle.library.SessionReadResultEvaluator
import com.sky22333.skyadb.vehicle.library.VehicleBrandSelection
import com.sky22333.skyadb.vehicle.library.VehicleGuideDocument
import com.sky22333.skyadb.vehicle.library.VehicleLibraryFilterEngine
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import com.sky22333.skyadb.vehicle.library.VehicleStatusFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VehicleLibraryUiState(
    val loading: Boolean = true,
    val profiles: List<VehicleLibraryProfile> = emptyList(),
    val availableBrands: List<String> = emptyList(),
    val filteredProfiles: List<VehicleLibraryProfile> = emptyList(),
    val guides: Map<String, VehicleGuideDocument> = emptyMap(),
    val loadWarnings: List<String> = emptyList(),
    val query: String = "",
    val brandSelection: VehicleBrandSelection = VehicleBrandSelection.All,
    val statusFilter: VehicleStatusFilter = VehicleStatusFilter.ALL,
    val favoritesOnly: Boolean = false,
    val selectedProfileId: String? = null,
    val selectedDetailTab: Int = 0,
    val detailReadingStates: Map<String, VehicleDetailReadingState> = emptyMap(),
    val detailFieldRecordDrafts: Map<String, FieldRecordDraftState> = emptyMap(),
    val localState: VehicleLibraryLocalState = VehicleLibraryLocalState(),
    val deviceMatch: VehicleMatchResult = VehicleMatchResult.Disconnected,
    val sessionReadStatus: CurrentSessionReadStatus = CurrentSessionReadStatus.Disconnected,
    val sessionKind: AdbSessionKind = AdbSessionKind.None,
) {
    val selectedProfile: VehicleLibraryProfile?
        get() = profiles.firstOrNull { it.id == selectedProfileId }

    val selectedGuide: VehicleGuideDocument?
        get() = selectedProfileId?.let { guides[it] }

    val hasActiveFilter: Boolean
        get() = query.isNotBlank() ||
            brandSelection != VehicleBrandSelection.All ||
            statusFilter != VehicleStatusFilter.ALL ||
            favoritesOnly
}

class VehicleLibraryViewModel(
    private val libraryRepository: VehicleLibraryRepository = AppServices.vehicleLibraryRepository,
    private val adbRepository: AdbRepository = AppServices.adbRepository,
    workScopeOverride: CoroutineScope? = null,
) : ViewModel() {
    private val workScope: CoroutineScope = workScopeOverride ?: viewModelScope
    private val mutableState = MutableStateFlow(VehicleLibraryUiState())
    val uiState: StateFlow<VehicleLibraryUiState> = mutableState.asStateFlow()

    private data class LiveConnectionSnapshot(
        val connected: Boolean = false,
        val deviceLabel: String? = null,
        val sessionId: Long? = null,
        val sessionKind: AdbSessionKind = AdbSessionKind.None,
        val identity: ConnectedDeviceIdentity? = null,
        val snapshot: VehicleSnapshot? = null,
        val readState: VehicleReadState? = null,
    )

    private var latestConnection = LiveConnectionSnapshot()

    init {
        workScope.launch {
            val loaded = libraryRepository.loadIfNeeded()
            mutableState.update { current ->
                applyDerived(
                    current.copy(
                        loading = false,
                        profiles = loaded.profiles,
                        availableBrands = VehicleLibraryFilterEngine.availableBrands(loaded.profiles),
                        guides = loaded.guides,
                        loadWarnings = loaded.warnings,
                        selectedProfileId = current.selectedProfileId ?: loaded.profiles.firstOrNull()?.id,
                    ),
                )
            }
        }

        workScope.launch {
            libraryRepository.localState.collect { local ->
                mutableState.update { current ->
                    applyDerived(current.copy(localState = local))
                }
            }
        }

        // Passive read-only observation: never initiates connect, refresh, shell, network, or AI calls.
        workScope.launch {
            combine(
                adbRepository.recentDevices,
                adbRepository.selectedDeviceInfo,
                adbRepository.vehicleSessionId,
                adbRepository.currentVehicleSnapshot,
                adbRepository.currentVehicleReadState,
            ) { devices, info, sessionId, snapshot, readState ->
                val connectedDevice = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val activeKind = if (connectedDevice != null) adbRepository.sessionKind() else AdbSessionKind.None
                val isAdbConnected = connectedDevice != null && sessionId != null && activeKind != AdbSessionKind.UsbFastboot
                if (!isAdbConnected) {
                    LiveConnectionSnapshot(
                        connected = false,
                        deviceLabel = connectedDevice?.name,
                        sessionKind = activeKind,
                    )
                } else {
                    LiveConnectionSnapshot(
                        connected = true,
                        deviceLabel = connectedDevice.name,
                        sessionId = sessionId,
                        sessionKind = activeKind,
                        identity = info.toConnectedIdentity(),
                        snapshot = snapshot,
                        readState = readState,
                    )
                }
            }.collect { live ->
                latestConnection = live
                mutableState.update { current -> applyDerived(current) }
            }
        }
    }

    fun onQueryChanged(query: String) {
        mutableState.update { current -> applyDerived(current.copy(query = query)) }
    }

    fun onBrandSelectionChanged(selection: VehicleBrandSelection) {
        mutableState.update { current -> applyDerived(current.copy(brandSelection = selection)) }
    }

    fun onStatusFilterChanged(filter: VehicleStatusFilter) {
        mutableState.update { current -> applyDerived(current.copy(statusFilter = filter)) }
    }

    fun onFavoritesOnlyChanged(enabled: Boolean) {
        mutableState.update { current -> applyDerived(current.copy(favoritesOnly = enabled)) }
    }

    fun clearFilters() {
        mutableState.update { current ->
            applyDerived(
                current.copy(
                    query = "",
                    brandSelection = VehicleBrandSelection.All,
                    statusFilter = VehicleStatusFilter.ALL,
                    favoritesOnly = false,
                ),
            )
        }
    }

    fun selectProfile(
        profileId: String,
        recordRecent: Boolean = true,
        targetTab: Int? = null,
    ): Boolean {
        if (mutableState.value.profiles.none { it.id == profileId }) return false
        mutableState.update { current ->
            val nextTab = when {
                targetTab != null -> targetTab.coerceIn(0, 3)
                current.selectedProfileId == profileId -> current.selectedDetailTab
                else -> 0
            }
            applyDerived(current.copy(selectedProfileId = profileId, selectedDetailTab = nextTab))
        }
        if (recordRecent) {
            workScope.launch { libraryRepository.localStore.recordView(profileId) }
        }
        return true
    }

    fun onDetailTabSelected(tabIndex: Int) {
        mutableState.update { it.copy(selectedDetailTab = tabIndex.coerceIn(0, 3)) }
    }

    fun onDetailReadingStateChanged(profileId: String, state: VehicleDetailReadingState) {
        mutableState.update { current ->
            if (current.detailReadingStates[profileId] == state) current
            else current.copy(detailReadingStates = current.detailReadingStates + (profileId to state))
        }
    }

    fun onFieldRecordDraftChanged(profileId: String, draft: FieldRecordDraftState?) {
        mutableState.update { current ->
            val nextDrafts = if (draft == null || (!draft.isOpen && draft.isEmpty)) {
                current.detailFieldRecordDrafts - profileId
            } else {
                current.detailFieldRecordDrafts + (profileId to draft)
            }
            if (nextDrafts == current.detailFieldRecordDrafts) current
            else current.copy(detailFieldRecordDrafts = nextDrafts)
        }
    }

    fun toggleFavorite(profileId: String) {
        workScope.launch { libraryRepository.localStore.toggleFavorite(profileId) }
    }

    fun toggleStepChecked(profile: VehicleLibraryProfile, stepId: String) {
        workScope.launch {
            libraryRepository.localStore.toggleStepChecked(profile, stepId)
        }
    }

    fun selectBranch(profileId: String, groupId: String, branchId: String) {
        workScope.launch {
            libraryRepository.localStore.selectBranch(profileId, groupId, branchId)
        }
    }

    fun acknowledgeStepsReviewed(profile: VehicleLibraryProfile) {
        workScope.launch {
            libraryRepository.localStore.acknowledgeStepsReviewed(profile)
        }
    }

    fun resetStepChecks(profile: VehicleLibraryProfile) {
        workScope.launch {
            libraryRepository.localStore.resetStepChecks(profile)
        }
    }

    fun addFieldRecord(
        profileId: String,
        capabilityName: String,
        status: CapabilityStatus,
        toolVersion: String,
        note: String,
    ) {
        mutableState.update { current ->
            if (profileId in current.detailFieldRecordDrafts) {
                current.copy(detailFieldRecordDrafts = current.detailFieldRecordDrafts - profileId)
            } else {
                current
            }
        }
        workScope.launch {
            libraryRepository.localStore.addFieldRecord(
                profileId = profileId,
                capabilityName = capabilityName,
                status = status,
                toolVersion = toolVersion,
                note = note,
            )
        }
    }

    fun deleteFieldRecord(recordId: String) {
        workScope.launch { libraryRepository.localStore.deleteFieldRecord(recordId) }
    }

    private fun applyDerived(state: VehicleLibraryUiState): VehicleLibraryUiState {
        val filtered = VehicleLibraryFilterEngine.filter(
            profiles = state.profiles,
            query = state.query,
            brandSelection = state.brandSelection,
            statusFilter = state.statusFilter,
            favoritesOnly = state.favoritesOnly,
            favoriteIds = state.localState.favoriteIds,
        )
        val match = VehicleLibraryMatcher.match(
            if (latestConnection.connected) latestConnection.identity else null,
            state.profiles,
        )
        val sessionRead = SessionReadResultEvaluator.evaluate(
            activeSessionId = latestConnection.sessionId,
            isConnected = latestConnection.connected,
            connectedDeviceLabel = latestConnection.deviceLabel,
            connectedIdentity = latestConnection.identity,
            snapshot = latestConnection.snapshot,
            selectedProfile = state.selectedProfile,
            allProfiles = state.profiles,
            readState = latestConnection.readState,
        )
        return state.copy(
            filteredProfiles = filtered,
            deviceMatch = match,
            sessionReadStatus = sessionRead,
            sessionKind = latestConnection.sessionKind,
        )
    }

    private fun DeviceInfo.toConnectedIdentity(): ConnectedDeviceIdentity = ConnectedDeviceIdentity(
        brand = brand,
        manufacturer = manufacturer,
        model = model,
        device = device,
        androidRelease = androidVersion,
        sdk = sdk.toIntOrNull(),
    )
}
