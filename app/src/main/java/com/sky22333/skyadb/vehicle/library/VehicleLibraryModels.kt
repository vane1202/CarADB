package com.sky22333.skyadb.vehicle.library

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
data class VehicleLibraryManifest(
    val schemaVersion: Int = 1,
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
data class VehicleQuickStep(
    val id: String = "",
    val stepNumber: Int = 0,
    val title: String = "",
    val menuPath: String = "",
    val preconditions: String = "",
    val expectedResult: String = "",
    val stopConditions: String = "",
    val evidenceStatus: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val requiresAuthorization: Boolean = false,
    val authorizationNote: String? = null,
    val imageAssetPath: String? = null,
)

@Serializable
data class VehicleSourceRef(
    val type: String = "",
    val title: String = "",
    val url: String? = null,
    val date: String? = null,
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
    val schemaVersion: Int = 1,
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
    val storageLabel: String? = null,
    val cpu: String? = null,
    val ram: String? = null,
    val firmwareIdentifiers: Map<String, String> = emptyMap(),
    val evidenceSummary: String = "",
    val accessSummaryBadge: String = "",
    val wallpaperSummaryBadge: String = "",
    val guidePath: String? = null,
    val lastUpdated: String = "",
    val quickSteps: List<VehicleQuickStep> = emptyList(),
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

enum class VehicleBrandFilter {
    ALL,
    HAVAL,
    CHANGAN,
    OTHER_UNLISTED,
}

enum class VehicleStatusFilter {
    ALL,
    VERIFIED_ACCESS,
    DOCUMENTED,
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
)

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
