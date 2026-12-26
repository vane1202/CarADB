package com.sky22333.skyadb.ui.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.VehicleBrandFilter
import com.sky22333.skyadb.vehicle.library.VehicleGuideDocument
import com.sky22333.skyadb.vehicle.library.VehicleLibraryFilterEngine
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import com.sky22333.skyadb.vehicle.library.VehicleStatusFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VehicleLibraryUiState(
    val loading: Boolean = true,
    val profiles: List<VehicleLibraryProfile> = emptyList(),
    val filteredProfiles: List<VehicleLibraryProfile> = emptyList(),
    val guides: Map<String, VehicleGuideDocument> = emptyMap(),
    val loadWarnings: List<String> = emptyList(),
    val query: String = "",
    val brandFilter: VehicleBrandFilter = VehicleBrandFilter.ALL,
    val statusFilter: VehicleStatusFilter = VehicleStatusFilter.ALL,
    val favoritesOnly: Boolean = false,
    val selectedProfileId: String? = null,
    val localState: VehicleLibraryLocalState = VehicleLibraryLocalState(),
    val deviceMatch: VehicleMatchResult = VehicleMatchResult.Disconnected,
) {
    val selectedProfile: VehicleLibraryProfile?
        get() = profiles.firstOrNull { it.id == selectedProfileId }

    val selectedGuide: VehicleGuideDocument?
        get() = selectedProfileId?.let { guides[it] }

    val hasActiveFilter: Boolean
        get() = query.isNotBlank() ||
            brandFilter != VehicleBrandFilter.ALL ||
            statusFilter != VehicleStatusFilter.ALL ||
            favoritesOnly
}

class VehicleLibraryViewModel(
    private val libraryRepository: VehicleLibraryRepository = AppServices.vehicleLibraryRepository,
    private val adbRepository: AdbRepository = AppServices.adbRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(VehicleLibraryUiState())
    val uiState: StateFlow<VehicleLibraryUiState> = mutableState.asStateFlow()

    private var latestConnectedIdentity: ConnectedDeviceIdentity? = null

    init {
        viewModelScope.launch {
            val loaded = libraryRepository.loadIfNeeded()
            mutableState.update { current ->
                applyDerived(
                    current.copy(
                        loading = false,
                        profiles = loaded.profiles,
                        guides = loaded.guides,
                        loadWarnings = loaded.warnings,
                        selectedProfileId = current.selectedProfileId ?: loaded.profiles.firstOrNull()?.id,
                    ),
                )
            }
        }

        viewModelScope.launch {
            libraryRepository.localState.collect { local ->
                mutableState.update { current ->
                    applyDerived(current.copy(localState = local))
                }
            }
        }

        // Passive read-only observation: never initiates connect, refresh, shell, or AI calls.
        viewModelScope.launch {
            combine(
                adbRepository.recentDevices,
                adbRepository.selectedDeviceInfo,
                adbRepository.vehicleSessionId,
            ) { devices, info, sessionId ->
                val connected = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                if (connected == null && sessionId == null) {
                    null
                } else {
                    info.toConnectedIdentity()
                }
            }.collect { identity ->
                latestConnectedIdentity = identity
                mutableState.update { current ->
                    current.copy(
                        deviceMatch = VehicleLibraryMatcher.match(identity, current.profiles),
                    )
                }
            }
        }
    }

    fun onQueryChanged(query: String) {
        mutableState.update { current -> applyDerived(current.copy(query = query)) }
    }

    fun onBrandFilterChanged(filter: VehicleBrandFilter) {
        mutableState.update { current -> applyDerived(current.copy(brandFilter = filter)) }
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
                    brandFilter = VehicleBrandFilter.ALL,
                    statusFilter = VehicleStatusFilter.ALL,
                    favoritesOnly = false,
                ),
            )
        }
    }

    fun selectProfile(profileId: String, recordRecent: Boolean = true) {
        if (mutableState.value.profiles.none { it.id == profileId }) return
        mutableState.update { it.copy(selectedProfileId = profileId) }
        if (recordRecent) {
            viewModelScope.launch { libraryRepository.localStore.recordView(profileId) }
        }
    }

    fun toggleFavorite(profileId: String) {
        viewModelScope.launch { libraryRepository.localStore.toggleFavorite(profileId) }
    }

    fun toggleStepChecked(profile: VehicleLibraryProfile, stepId: String) {
        viewModelScope.launch {
            libraryRepository.localStore.toggleStepChecked(profile.id, profile.contentVersion, stepId)
        }
    }

    fun acknowledgeStepsReviewed(profile: VehicleLibraryProfile) {
        viewModelScope.launch {
            libraryRepository.localStore.acknowledgeStepsReviewed(profile.id, profile.contentVersion)
        }
    }

    fun resetStepChecks(profile: VehicleLibraryProfile) {
        viewModelScope.launch {
            libraryRepository.localStore.resetStepChecks(profile.id, profile.contentVersion)
        }
    }

    fun addFieldRecord(
        profileId: String,
        capabilityName: String,
        status: CapabilityStatus,
        toolVersion: String,
        note: String,
    ) {
        viewModelScope.launch {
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
        viewModelScope.launch { libraryRepository.localStore.deleteFieldRecord(recordId) }
    }

    private fun applyDerived(state: VehicleLibraryUiState): VehicleLibraryUiState {
        val filtered = VehicleLibraryFilterEngine.filter(
            profiles = state.profiles,
            query = state.query,
            brandFilter = state.brandFilter,
            statusFilter = state.statusFilter,
            favoritesOnly = state.favoritesOnly,
            favoriteIds = state.localState.favoriteIds,
        )
        val match = VehicleLibraryMatcher.match(latestConnectedIdentity, state.profiles)
        return state.copy(filteredProfiles = filtered, deviceMatch = match)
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
