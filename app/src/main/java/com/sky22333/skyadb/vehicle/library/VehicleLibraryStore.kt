package com.sky22333.skyadb.vehicle.library

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sky22333.skyadb.data.StorageReadErrors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.serialization.json.Json

private val Context.vehicleLibraryDataStore by preferencesDataStore(name = "vehicle_library_state")

interface VehicleLibraryLocalStore {
    val state: Flow<VehicleLibraryLocalState>
    suspend fun toggleFavorite(profileId: String)
    suspend fun recordView(profileId: String, nowMillis: Long = System.currentTimeMillis())
    suspend fun toggleStepChecked(profile: VehicleLibraryProfile, stepId: String)
    suspend fun selectBranch(profileId: String, groupId: String, branchId: String)
    suspend fun acknowledgeStepsReviewed(profile: VehicleLibraryProfile)
    suspend fun resetStepChecks(profile: VehicleLibraryProfile)
    suspend fun addFieldRecord(
        profileId: String,
        capabilityName: String,
        status: CapabilityStatus,
        toolVersion: String,
        note: String,
        nowMillis: Long = System.currentTimeMillis(),
    )
    suspend fun deleteFieldRecord(recordId: String)
}

internal object VehicleLibraryStateCodec {
    private const val MaxRecentViews = 20
    private const val MaxFieldRecords = 100

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun decode(raw: String?): VehicleLibraryLocalState {
        if (raw.isNullOrBlank()) return VehicleLibraryLocalState()
        return try {
            json.decodeFromString(VehicleLibraryLocalState.serializer(), raw)
        } catch (_: Exception) {
            VehicleLibraryLocalState()
        }
    }

    fun encode(state: VehicleLibraryLocalState): String =
        json.encodeToString(VehicleLibraryLocalState.serializer(), state)

    fun toggleFavorite(state: VehicleLibraryLocalState, profileId: String): VehicleLibraryLocalState {
        val next = if (profileId in state.favoriteIds) {
            state.favoriteIds - profileId
        } else {
            state.favoriteIds + profileId
        }
        return state.copy(favoriteIds = next)
    }

    fun recordView(
        state: VehicleLibraryLocalState,
        profileId: String,
        nowMillis: Long,
    ): VehicleLibraryLocalState {
        val next = (listOf(RecentVehicleEntry(profileId, nowMillis)) +
            state.recentViews.filterNot { it.profileId == profileId })
            .take(MaxRecentViews)
        return state.copy(recentViews = next)
    }

    fun defaultBranches(profile: VehicleLibraryProfile): Map<String, String> {
        val grouped = profile.branchOptions.groupBy { it.groupId }
        return grouped.mapValues { (_, options) ->
            options.firstOrNull { it.defaultSelected }?.branchId ?: options.first().branchId
        }
    }

    fun visibleSteps(
        profile: VehicleLibraryProfile,
        selectedBranches: Map<String, String>,
    ): List<VehicleQuickStep> {
        val effectiveBranches = defaultBranches(profile) + selectedBranches
        return profile.quickSteps.filter { step ->
            val group = step.branchGroup
            val branch = step.branchId
            if (group.isNullOrBlank() || branch.isNullOrBlank()) {
                true
            } else {
                effectiveBranches[group] == branch
            }
        }
    }

    /**
     * Migrates checked step state strictly by stable step ID and step content version.
     * - Steps whose concept changed (new step ID) NEVER inherit old checks by ordinal number.
     * - Unchanged steps keep their checkmarks without prompting for review.
     * - Existing steps whose stepContentVersion changed (or legacy checks from an older contentVersion)
     *   preserve the checkmark AND flag those steps for operator review.
     * - Removed/obsolete step IDs are tracked separately and never silently wiped or mapped onto other steps.
     */
    fun resolveStepProgress(
        progress: VehicleStepProgress?,
        profile: VehicleLibraryProfile,
    ): ResolvedStepProgress {
        val effectiveBranches = defaultBranches(profile) + progress?.selectedBranches.orEmpty()
        val visible = visibleSteps(profile, effectiveBranches)
        val allStepsById = buildMap {
            profile.quickSteps.forEach { put(it.id, it) }
            profile.wirelessGuide?.steps?.forEach { put(it.id, it) }
        }
        val visibleIds = visible.mapTo(mutableSetOf()) { it.id }
        val checkedRaw = progress?.checkedStepIds.orEmpty()
        if (checkedRaw.isEmpty()) {
            return ResolvedStepProgress(
                visibleSteps = visible,
                activeCheckedIds = emptySet(),
                reviewNeededStepIds = emptySet(),
                obsoleteCheckedStepIds = emptySet(),
                selectedBranches = effectiveBranches,
            )
        }

        val activeChecked = mutableSetOf<String>()
        val reviewNeeded = mutableSetOf<String>()
        val obsoleteChecked = mutableSetOf<String>()
        val storedVersions = progress?.stepVersions.orEmpty()
        val legacyVersionChanged = progress != null &&
            progress.contentVersion.isNotBlank() &&
            progress.contentVersion != profile.contentVersion

        checkedRaw.forEach { stepId ->
            val step = allStepsById[stepId]
            if (step == null) {
                obsoleteChecked += stepId
            } else {
                if (stepId in visibleIds || step.isWireless) {
                    activeChecked += stepId
                }
                val recordedStepVersion = storedVersions[stepId]
                val changed = when {
                    stepId in progress?.pendingReviewStepIds.orEmpty() -> true
                    recordedStepVersion != null -> recordedStepVersion != step.stepContentVersion
                    legacyVersionChanged -> true
                    else -> false
                }
                if (changed) {
                    reviewNeeded += stepId
                }
            }
        }

        return ResolvedStepProgress(
            visibleSteps = visible,
            activeCheckedIds = activeChecked,
            reviewNeededStepIds = reviewNeeded,
            obsoleteCheckedStepIds = obsoleteChecked,
            selectedBranches = effectiveBranches,
        )
    }

    fun selectBranch(
        state: VehicleLibraryLocalState,
        profileId: String,
        groupId: String,
        branchId: String,
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profileId] ?: VehicleStepProgress()
        val updated = current.copy(
            selectedBranches = current.selectedBranches + (groupId to branchId),
        )
        return state.copy(stepProgress = state.stepProgress + (profileId to updated))
    }

    fun toggleStepChecked(
        state: VehicleLibraryLocalState,
        profile: VehicleLibraryProfile,
        stepId: String,
    ): VehicleLibraryLocalState {
        val step = profile.quickSteps.firstOrNull { it.id == stepId }
            ?: profile.wirelessGuide?.steps?.firstOrNull { it.id == stepId }
        val stepVersion = step?.stepContentVersion ?: "1"
        val current = state.stepProgress[profile.id] ?: VehicleStepProgress(contentVersion = profile.contentVersion)
        // Materialize pending-review flags for all currently unreviewed legacy/updated steps BEFORE
        // advancing contentVersion, so toggling one step never silently clears review alerts on others.
        val previouslyResolved = resolveStepProgress(current, profile)
        val wasChecked = stepId in current.checkedStepIds
        val nextIds = if (wasChecked) current.checkedStepIds - stepId else current.checkedStepIds + stepId
        val nextStepVersions = if (wasChecked) {
            current.stepVersions - stepId
        } else {
            current.stepVersions + (stepId to stepVersion)
        }
        val nextPendingReview = (current.pendingReviewStepIds + previouslyResolved.reviewNeededStepIds) - stepId
        val updated = current.copy(
            contentVersion = profile.contentVersion,
            checkedStepIds = nextIds,
            stepVersions = nextStepVersions,
            pendingReviewStepIds = nextPendingReview,
        )
        return state.copy(stepProgress = state.stepProgress + (profile.id to updated))
    }

    fun toggleStepChecked(
        state: VehicleLibraryLocalState,
        profileId: String,
        contentVersion: String,
        stepId: String,
        stepContentVersion: String = "1",
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profileId] ?: VehicleStepProgress(contentVersion = contentVersion)
        val legacyVersionChanged = current.contentVersion.isNotBlank() && current.contentVersion != contentVersion
        val legacyPending = if (legacyVersionChanged) {
            current.checkedStepIds.filterTo(mutableSetOf()) { id ->
                id != stepId && current.stepVersions[id] == null
            }
        } else {
            emptySet()
        }
        val wasChecked = stepId in current.checkedStepIds
        val nextIds = if (wasChecked) current.checkedStepIds - stepId else current.checkedStepIds + stepId
        val nextVersions = if (wasChecked) {
            current.stepVersions - stepId
        } else {
            current.stepVersions + (stepId to stepContentVersion)
        }
        val updated = current.copy(
            contentVersion = contentVersion,
            checkedStepIds = nextIds,
            stepVersions = nextVersions,
            pendingReviewStepIds = (current.pendingReviewStepIds + legacyPending) - stepId,
        )
        return state.copy(stepProgress = state.stepProgress + (profileId to updated))
    }

    fun needsReview(progress: VehicleStepProgress?, currentVersion: String): Boolean {
        if (progress == null || progress.checkedStepIds.isEmpty()) return false
        return progress.contentVersion != currentVersion || progress.pendingReviewStepIds.isNotEmpty()
    }

    fun acknowledgeReviewed(
        state: VehicleLibraryLocalState,
        profile: VehicleLibraryProfile,
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profile.id] ?: return state
        val allStepsById = buildMap {
            profile.quickSteps.forEach { put(it.id, it) }
            profile.wirelessGuide?.steps?.forEach { put(it.id, it) }
        }
        val validChecked = current.checkedStepIds.filterTo(mutableSetOf()) { it in allStepsById }
        val refreshedVersions = validChecked.associateWith { id -> allStepsById[id]?.stepContentVersion ?: "1" }
        val updated = current.copy(
            contentVersion = profile.contentVersion,
            checkedStepIds = validChecked,
            stepVersions = refreshedVersions,
            pendingReviewStepIds = emptySet(),
        )
        return state.copy(stepProgress = state.stepProgress + (profile.id to updated))
    }

    fun acknowledgeReviewed(
        state: VehicleLibraryLocalState,
        profileId: String,
        contentVersion: String,
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profileId] ?: return state
        return state.copy(
            stepProgress = state.stepProgress + (
                profileId to current.copy(contentVersion = contentVersion, pendingReviewStepIds = emptySet())
                ),
        )
    }

    fun resetStepChecks(
        state: VehicleLibraryLocalState,
        profileId: String,
        contentVersion: String,
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profileId]
        return state.copy(
            stepProgress = state.stepProgress + (
                profileId to VehicleStepProgress(
                    contentVersion = contentVersion,
                    checkedStepIds = emptySet(),
                    stepVersions = emptyMap(),
                    selectedBranches = current?.selectedBranches.orEmpty(),
                    pendingReviewStepIds = emptySet(),
                )
                ),
        )
    }

    fun addFieldRecord(
        state: VehicleLibraryLocalState,
        profileId: String,
        capabilityName: String,
        status: CapabilityStatus,
        toolVersion: String,
        note: String,
        nowMillis: Long,
        recordId: String = UUID.randomUUID().toString(),
    ): VehicleLibraryLocalState {
        val safeCap = VehicleLibraryValidator.redactFeedbackNote(capabilityName, 48).ifBlank { "未命名项目" }
        val safeTool = VehicleLibraryValidator.redactFeedbackNote(toolVersion, 48)
        val safeNote = VehicleLibraryValidator.redactFeedbackNote(note, 200)
        val dateText = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val entry = LocalFieldTestRecord(
            id = recordId,
            profileId = profileId,
            capabilityName = safeCap,
            status = status,
            toolVersion = safeTool,
            date = dateText,
            note = safeNote,
            createdAtMillis = nowMillis,
        )
        return state.copy(
            fieldTestRecords = (listOf(entry) + state.fieldTestRecords).take(MaxFieldRecords),
        )
    }

    fun deleteFieldRecord(
        state: VehicleLibraryLocalState,
        recordId: String,
    ): VehicleLibraryLocalState {
        return state.copy(fieldTestRecords = state.fieldTestRecords.filterNot { it.id == recordId })
    }
}

class DataStoreVehicleLibraryStore(
    context: Context,
) : VehicleLibraryLocalStore {
    private val dataStore = context.applicationContext.vehicleLibraryDataStore

    override val state: Flow<VehicleLibraryLocalState> = dataStore.data
        .retryWhen { throwable, _ -> StorageReadErrors.awaitRetry("vehicle_library", throwable) }
        .onEach { StorageReadErrors.recovered("vehicle_library") }
        .map { preferences -> VehicleLibraryStateCodec.decode(preferences[Keys.StateJson]) }

    private suspend fun update(transform: (VehicleLibraryLocalState) -> VehicleLibraryLocalState) {
        dataStore.edit { preferences ->
            val current = VehicleLibraryStateCodec.decode(preferences[Keys.StateJson])
            preferences[Keys.StateJson] = VehicleLibraryStateCodec.encode(transform(current))
        }
    }

    override suspend fun toggleFavorite(profileId: String) =
        update { VehicleLibraryStateCodec.toggleFavorite(it, profileId) }

    override suspend fun recordView(profileId: String, nowMillis: Long) =
        update { VehicleLibraryStateCodec.recordView(it, profileId, nowMillis) }

    override suspend fun toggleStepChecked(profile: VehicleLibraryProfile, stepId: String) =
        update { VehicleLibraryStateCodec.toggleStepChecked(it, profile, stepId) }

    override suspend fun selectBranch(profileId: String, groupId: String, branchId: String) =
        update { VehicleLibraryStateCodec.selectBranch(it, profileId, groupId, branchId) }

    override suspend fun acknowledgeStepsReviewed(profile: VehicleLibraryProfile) =
        update { VehicleLibraryStateCodec.acknowledgeReviewed(it, profile) }

    override suspend fun resetStepChecks(profile: VehicleLibraryProfile) =
        update { VehicleLibraryStateCodec.resetStepChecks(it, profile.id, profile.contentVersion) }

    override suspend fun addFieldRecord(
        profileId: String,
        capabilityName: String,
        status: CapabilityStatus,
        toolVersion: String,
        note: String,
        nowMillis: Long,
    ) = update {
        VehicleLibraryStateCodec.addFieldRecord(it, profileId, capabilityName, status, toolVersion, note, nowMillis)
    }

    override suspend fun deleteFieldRecord(recordId: String) =
        update { VehicleLibraryStateCodec.deleteFieldRecord(it, recordId) }

    private object Keys {
        val StateJson = stringPreferencesKey("state_json")
    }
}
