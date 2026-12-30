package com.sky22333.skyadb.vehicle.library

import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class CapabilityStatus {
    @SerialName("unknown")
    UNKNOWN,

    @SerialName("reported")
    REPORTED,

    @SerialName("observed")
    OBSERVED,

    @SerialName("verified")
    VERIFIED,

    @SerialName("failed")
    FAILED,
}

@Serializable
enum class ProfileCompleteness {
    @SerialName("actionable")
    ACTIONABLE,

    @SerialName("incomplete")
    INCOMPLETE,
}

@Serializable
enum class VersionApplicabilityStatus {
    @SerialName("applicable")
    APPLICABLE,

    @SerialName("version_mismatch_risk")
    VERSION_MISMATCH_RISK,

    @SerialName("obsolete_or_ota_restricted")
    OBSOLETE_OR_OTA_RESTRICTED,
}

@Serializable
enum class StepActor {
    @SerialName("vehicle")
    VEHICLE,

    @SerialName("phone_or_tablet")
    PHONE_OR_TABLET,

    @SerialName("both")
    BOTH,

    @SerialName("caradb")
    CARADB,
}

@Serializable
data class ChannelEvidence(
    val status: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val versionStatus: VersionApplicabilityStatus = VersionApplicabilityStatus.APPLICABLE,
    val summary: String = "",
)

@Serializable
data class VehicleLibraryManifest(
    val schemaVersion: Int = 2,
    val contentVersion: String = "",
    val generatedAt: String = "",
    val profiles: List<String> = emptyList(),
)

@Serializable
data class VehicleCapability(
    val id: String = "",
    val name: String = "",
    val status: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val source: String = "",
    val tool: String? = null,
    val date: String? = null,
    val note: String? = null,
)

@Serializable
data class VehicleBranchOption(
    val groupId: String = "",
    val groupTitle: String = "",
    val branchId: String = "",
    val label: String = "",
    val description: String = "",
    val defaultSelected: Boolean = false,
)

@Serializable
data class VehicleQuickStep(
    val id: String = "",
    val stepNumber: Int = 0,
    val actor: StepActor = StepActor.VEHICLE,
    val title: String = "",
    val menuPath: String = "",
    val preconditions: String = "",
    val action: String = "",
    val expectedResult: String = "",
    val onFailure: String = "",
    val stopConditions: String = "",
    val sourceRef: String = "",
    val evidenceStatus: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val requiresAuthorization: Boolean = false,
    val authorizationNote: String? = null,
    val imageAssetPath: String? = null,
    val branchGroup: String? = null,
    val branchId: String? = null,
    val branchLabel: String? = null,
    val stepContentVersion: String = "1",
    val isWireless: Boolean = false,
)

@Serializable
data class VehicleRecoveryGuide(
    val steps: List<String> = emptyList(),
    val verificationStatus: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val verificationNote: String = "",
)

@Serializable
data class VehicleWirelessGuide(
    val supportedEvidence: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val versionStatus: VersionApplicabilityStatus = VersionApplicabilityStatus.APPLICABLE,
    val pairingPortNote: String = "",
    val connectPortNote: String = "",
    val note: String = "",
    val steps: List<VehicleQuickStep> = emptyList(),
)

@Serializable
data class VehicleTroubleshootItem(
    val id: String = "",
    val title: String = "",
    val symptom: String = "",
    val firstChecks: List<String> = emptyList(),
    val nextSteps: List<String> = emptyList(),
    val stopConditions: String = "",
    val errorCategory: String? = null,
    val showRedactedLogEntry: Boolean = true,
)

@Serializable
data class VehicleSourceRef(
    val type: String = "",
    val title: String = "",
    val url: String? = null,
    val date: String? = null,
    val checkedDate: String? = null,
    val applicableFirmware: String? = null,
    val provenSteps: String? = null,
    val isSingleSource: Boolean = false,
    val conflictNote: String? = null,
    val licenseNote: String? = null,
)

@Serializable
enum class VehicleSolutionStatus {
    @SerialName("verified_success")
    VERIFIED_SUCCESS,

    @SerialName("verified_failed")
    VERIFIED_FAILED,

    @SerialName("pending")
    PENDING,

    @SerialName("not_applicable")
    NOT_APPLICABLE,

    @SerialName("historical")
    HISTORICAL,
}

@Serializable
data class VehicleSolutionItem(
    val title: String = "",
    val status: VehicleSolutionStatus = VehicleSolutionStatus.PENDING,
    val verifiedDate: String? = null,
    val note: String = "",
)

@Serializable
data class VehicleLibraryProfile(
    val schemaVersion: Int = 2,
    val contentVersion: String = "",
    val id: String = "",
    val brand: String = "",
    val brandEn: String? = null,
    val model: String = "",
    val year: String = "",
    val trim: String = "",
    val displayTitle: String = "",
    val aliases: List<String> = emptyList(),
    val platform: String? = null,
    val applicableVersions: String = "",
    val androidRelease: String? = null,
    val sdk: Int? = null,
    val sdkNote: String? = null,
    val abi: String? = null,
    val manufacturer: String? = null,
    val productModel: String? = null,
    val device: String? = null,
    val buildFingerprint: String? = null,
    val usbHintName: String? = null,
    val displayWidth: Int? = null,
    val displayHeight: Int? = null,
    val aspectRatio: String? = null,
    val densityDpi: Int? = null,
    val screenInches: String? = null,
    val totalStorageLabel: String? = null,
    val dataPartitionLabel: String? = null,
    val storageLabel: String? = null,
    val cpu: String? = null,
    val ram: String? = null,
    val firmwareIdentifiers: Map<String, String> = emptyMap(),
    val completeness: ProfileCompleteness = ProfileCompleteness.ACTIONABLE,
    val missingGaps: List<String> = emptyList(),
    val usbEvidence: ChannelEvidence = ChannelEvidence(),
    val wirelessEvidence: ChannelEvidence = ChannelEvidence(),
    val evidenceSummary: String = "",
    val accessSummaryBadge: String = "",
    val wallpaperSummaryBadge: String = "",
    val guidePath: String? = null,
    val lastUpdated: String = "",
    val branchOptions: List<VehicleBranchOption> = emptyList(),
    val quickSteps: List<VehicleQuickStep> = emptyList(),
    val recoveryGuide: VehicleRecoveryGuide? = null,
    val wirelessGuide: VehicleWirelessGuide? = null,
    val troubleshootItems: List<VehicleTroubleshootItem> = emptyList(),
    val capabilities: List<VehicleCapability> = emptyList(),
    val readOnlyQueryCommands: List<String> = emptyList(),
    val sources: List<VehicleSourceRef> = emptyList(),
    val generationNote: String? = null,
    val solutionItems: List<VehicleSolutionItem> = emptyList(),
    val faultRecords: List<String> = emptyList(),
    val recoveryPlan: String? = null,
)

sealed interface VehicleGuideBlock {
    data class Paragraph(val text: String) : VehicleGuideBlock
    data class Bullet(val text: String) : VehicleGuideBlock
    data class Callout(val text: String) : VehicleGuideBlock
}

data class VehicleGuideSection(
    val title: String,
    val blocks: List<VehicleGuideBlock>,
)

data class VehicleGuideDocument(
    val sections: List<VehicleGuideSection> = emptyList(),
)

sealed interface VehicleBrandSelection {
    data object All : VehicleBrandSelection
    data class Brand(val name: String) : VehicleBrandSelection
    data object Unlisted : VehicleBrandSelection
}

enum class VehicleStatusFilter {
    ALL,
    VERIFIED_ACCESS,
    DOCUMENTED,
    INCOMPLETE,
    PENDING_VERIFICATION,
}

data class VehicleLibraryLoadResult(
    val profiles: List<VehicleLibraryProfile> = emptyList(),
    val guides: Map<String, VehicleGuideDocument> = emptyMap(),
    val warnings: List<String> = emptyList(),
)

@Serializable
data class RecentVehicleEntry(
    val profileId: String,
    val viewedAtMillis: Long,
)

@Serializable
data class VehicleStepProgress(
    val contentVersion: String = "",
    val checkedStepIds: Set<String> = emptySet(),
    val stepVersions: Map<String, String> = emptyMap(),
    val selectedBranches: Map<String, String> = emptyMap(),
    val pendingReviewStepIds: Set<String> = emptySet(),
)

data class ResolvedStepProgress(
    val visibleSteps: List<VehicleQuickStep>,
    val activeCheckedIds: Set<String>,
    val reviewNeededStepIds: Set<String>,
    val obsoleteCheckedStepIds: Set<String>,
    val selectedBranches: Map<String, String>,
) {
    val needsReview: Boolean
        get() = reviewNeededStepIds.isNotEmpty() || obsoleteCheckedStepIds.isNotEmpty()
}

@Serializable
data class LocalFieldTestRecord(
    val id: String,
    val profileId: String,
    val capabilityName: String,
    val status: CapabilityStatus,
    val toolVersion: String = "",
    val date: String = "",
    val note: String = "",
    val createdAtMillis: Long = 0L,
)

@Serializable
data class VehicleLibraryLocalState(
    val favoriteIds: Set<String> = emptySet(),
    val recentViews: List<RecentVehicleEntry> = emptyList(),
    val stepProgress: Map<String, VehicleStepProgress> = emptyMap(),
    val fieldTestRecords: List<LocalFieldTestRecord> = emptyList(),
)

data class ConnectedDeviceIdentity(
    val brand: String? = null,
    val manufacturer: String? = null,
    val model: String? = null,
    val device: String? = null,
    val androidRelease: String? = null,
    val sdk: Int? = null,
)

enum class VehicleMatchKind {
    EXACT,
    EXACT_FIRMWARE_UNVERIFIED,
    POSSIBLE,
}

data class VehicleMatchCandidate(
    val profile: VehicleLibraryProfile,
    val kind: VehicleMatchKind,
    val matchedFields: List<String>,
)

sealed interface VehicleMatchResult {
    data object Disconnected : VehicleMatchResult
    data class Matched(val candidate: VehicleMatchCandidate) : VehicleMatchResult
    data class PossibleMatches(val candidates: List<VehicleMatchCandidate>) : VehicleMatchResult
    data object UnknownDevice : VehicleMatchResult
}

data class SessionReadFieldItem(
    val label: String,
    val value: String,
)

data class SessionReadFailedItem(
    val query: VehicleQuery,
    val label: String,
    val error: VehicleError,
)

enum class SessionReadOutcome {
    SUCCESS,
    PARTIAL,
    FAILED,
}

enum class SessionProfileRelation {
    EXACT_MATCH,
    FIRMWARE_UNVERIFIED_MATCH,
    POSSIBLE_MATCH,
    DIFFERENT_OR_UNKNOWN_DEVICE,
}

data class HistoricalReadSnapshot(
    val snapshot: VehicleSnapshot,
    val capturedAtMillis: Long,
    val outcome: SessionReadOutcome,
    val succeededFields: List<SessionReadFieldItem>,
    val failedFields: List<SessionReadFailedItem>,
)

sealed interface CurrentSessionReadStatus {
    data object Disconnected : CurrentSessionReadStatus
    data class WaitingForRead(
        val sessionId: Long,
        val deviceLabel: String,
    ) : CurrentSessionReadStatus

    data class Refreshing(
        val sessionId: Long,
        val deviceLabel: String,
        val previousSnapshot: HistoricalReadSnapshot? = null,
    ) : CurrentSessionReadStatus

    data class RefreshFailed(
        val sessionId: Long,
        val deviceLabel: String,
        val failedAtMillis: Long? = null,
        val reason: String? = null,
        val previousSnapshot: HistoricalReadSnapshot? = null,
    ) : CurrentSessionReadStatus

    data class Available(
        val sessionId: Long,
        val deviceLabel: String,
        val outcome: SessionReadOutcome,
        val relationToSelectedProfile: SessionProfileRelation,
        val succeededFields: List<SessionReadFieldItem>,
        val failedFields: List<SessionReadFailedItem>,
        val snapshot: VehicleSnapshot,
    ) : CurrentSessionReadStatus
}
