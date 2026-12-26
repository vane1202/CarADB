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
    suspend fun toggleStepChecked(profileId: String, contentVersion: String, stepId: String)
    suspend fun acknowledgeStepsReviewed(profileId: String, contentVersion: String)
    suspend fun resetStepChecks(profileId: String, contentVersion: String)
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

    fun toggleStepChecked(
        state: VehicleLibraryLocalState,
        profileId: String,
        contentVersion: String,
        stepId: String,
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profileId] ?: VehicleStepProgress(contentVersion = contentVersion)
        val nextIds = if (stepId in current.checkedStepIds) {
            current.checkedStepIds - stepId
        } else {
            current.checkedStepIds + stepId
        }
        val updated = current.copy(contentVersion = contentVersion, checkedStepIds = nextIds)
        return state.copy(stepProgress = state.stepProgress + (profileId to updated))
    }

    fun needsReview(progress: VehicleStepProgress?, currentVersion: String): Boolean {
        if (progress == null || progress.checkedStepIds.isEmpty()) return false
        return progress.contentVersion != currentVersion
    }

    fun acknowledgeReviewed(
        state: VehicleLibraryLocalState,
        profileId: String,
        contentVersion: String,
    ): VehicleLibraryLocalState {
        val current = state.stepProgress[profileId] ?: return state
        return state.copy(
            stepProgress = state.stepProgress + (profileId to current.copy(contentVersion = contentVersion)),
        )
    }

    fun resetStepChecks(
        state: VehicleLibraryLocalState,
        profileId: String,
        contentVersion: String,
    ): VehicleLibraryLocalState {
        return state.copy(
            stepProgress = state.stepProgress + (
                profileId to VehicleStepProgress(contentVersion = contentVersion, checkedStepIds = emptySet())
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

    override suspend fun toggleStepChecked(profileId: String, contentVersion: String, stepId: String) =
        update { VehicleLibraryStateCodec.toggleStepChecked(it, profileId, contentVersion, stepId) }

    override suspend fun acknowledgeStepsReviewed(profileId: String, contentVersion: String) =
        update { VehicleLibraryStateCodec.acknowledgeReviewed(it, profileId, contentVersion) }

    override suspend fun resetStepChecks(profileId: String, contentVersion: String) =
        update { VehicleLibraryStateCodec.resetStepChecks(it, profileId, contentVersion) }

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
