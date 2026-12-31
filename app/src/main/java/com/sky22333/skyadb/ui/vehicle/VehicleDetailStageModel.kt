package com.sky22333.skyadb.ui.vehicle

import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.ProfileCompleteness
import com.sky22333.skyadb.vehicle.library.ResolvedStepProgress
import com.sky22333.skyadb.vehicle.library.VehicleBranchOption
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleQuickStep
import com.sky22333.skyadb.vehicle.library.VersionApplicabilityStatus

/**
 * Pure presentation & stage-grouping model for the V2.1 Vehicle Detail screen.
 * Keeps stage mapping, branch restrictions, confirmed header subtitles, and return-anchor
 * resolution deterministic and independently unit-testable across all profiles.
 */
enum class VehicleGuideStageKind {
    VERIFY_VERSION,
    PREPARE_GEAR,
    CHOOSE_ENTRY,
    CONNECT_AND_VERIFY,
    RAW_STEP,
}

data class VehicleGuideStage(
    val key: String,
    val displayNumber: Int,
    val kind: VehicleGuideStageKind,
    val rawTitle: String? = null,
    val steps: List<VehicleQuickStep>,
    val branchGroupIds: List<String> = emptyList(),
)

enum class VehicleAccessEvidenceLevel {
    USB_VERIFIED,
    USB_OBSERVED,
    USB_COMMUNITY_REPORTED,
    WIRELESS_ONLY_REPORTED,
    INCOMPLETE_DATA,
    BRANCH_RESTRICTED,
    UNVERIFIED,
}

data class VehicleAccessBannerSummary(
    val level: VehicleAccessEvidenceLevel,
    val isRestrictedPath: Boolean,
    val isIncompleteProfile: Boolean,
    val hasVersionMismatchRisk: Boolean,
    val isOtaRestricted: Boolean,
    val hasConnectablePath: Boolean,
    val activeBranchLabel: String? = null,
)

data class VehicleGuideFocusTarget(
    val stageKey: String?,
    val stepId: String?,
    val focusWireless: Boolean = false,
    val allChecked: Boolean = false,
)

object VehicleDetailStageModel {
    private val unconfirmedHints = listOf(
        "待实车",
        "待實車",
        "待确认",
        "待確認",
        "待核实",
        "待核實",
        "待补",
        "待補",
        "未确认",
        "未確認",
        "unknown",
        "unconfirmed",
        "n/a",
    )

    private val restrictedBranchKeywords = listOf("受限", "无常规", "無常規", "restricted")

    /**
     * Groups [resolvedProgress.visibleSteps] into up to 4 reading stages while preserving exact
     * original step IDs and order. Every visible step ID appears strictly once.
     * Falls back to a flat raw-step stage list if a profile uses an unknown/non-monotonic numbering.
     */
    fun buildStages(
        profile: VehicleLibraryProfile,
        resolvedProgress: ResolvedStepProgress,
    ): List<VehicleGuideStage> {
        val visible = resolvedProgress.visibleSteps
        if (visible.isEmpty()) return emptyList()

        val branchGroups = profile.branchOptions.map { it.groupId }.distinct()

        fun stageKindFor(step: VehicleQuickStep): VehicleGuideStageKind? = when (step.stepNumber) {
            1 -> VehicleGuideStageKind.VERIFY_VERSION
            2 -> VehicleGuideStageKind.PREPARE_GEAR
            3, 4 -> VehicleGuideStageKind.CHOOSE_ENTRY
            5, 6, 7 -> VehicleGuideStageKind.CONNECT_AND_VERIFY
            else -> null
        }

        val mappedKinds = visible.map(::stageKindFor)
        val canGroupCleanly = mappedKinds.all { it != null } && run {
            val ordinals = mappedKinds.map { checkNotNull(it).ordinal }
            ordinals.zipWithNext().all { (a, b) -> a <= b }
        }

        if (!canGroupCleanly) {
            val groupStageIndex = branchGroups.associateWith { gid ->
                visible.indexOfFirst { it.branchGroup == gid }.takeIf { it >= 0 } ?: 0
            }
            return visible.mapIndexed { idx, step ->
                val attachedGroups = branchGroups.filter { groupStageIndex[it] == idx }
                VehicleGuideStage(
                    key = "raw-${step.id}",
                    displayNumber = step.stepNumber.takeIf { it > 0 } ?: (idx + 1),
                    kind = VehicleGuideStageKind.RAW_STEP,
                    rawTitle = step.title,
                    steps = listOf(step),
                    branchGroupIds = attachedGroups,
                )
            }
        }

        val grouped = linkedMapOf<VehicleGuideStageKind, MutableList<VehicleQuickStep>>()
        visible.forEach { step ->
            val kind = checkNotNull(stageKindFor(step))
            grouped.getOrPut(kind) { mutableListOf() }.add(step)
        }

        // Attach each branch group to the stage that actually holds its branched steps.
        val groupToKind = branchGroups.associateWith { gid ->
            val matchedStep = visible.firstOrNull { it.branchGroup == gid }
                ?: profile.quickSteps.firstOrNull { it.branchGroup == gid }
            matchedStep?.let(::stageKindFor) ?: grouped.keys.first()
        }

        return grouped.entries.mapIndexed { idx, (kind, steps) ->
            val attachedGroups = branchGroups.filter { groupToKind[it] == kind }
            VehicleGuideStage(
                key = kind.name.lowercase(),
                displayNumber = idx + 1,
                kind = kind,
                steps = steps.toList(),
                branchGroupIds = attachedGroups,
            )
        }
    }

    /**
     * Resolves whether the currently active branch is explicitly marked as restricted
     * (e.g., CA-0010 Aptiv 403A which has no standard USB ADB switch).
     */
    fun isSelectedBranchRestricted(
        profile: VehicleLibraryProfile,
        resolvedProgress: ResolvedStepProgress,
    ): Boolean {
        if (profile.branchOptions.isEmpty()) return false
        val selectedOptions = profile.branchOptions.filter { option ->
            resolvedProgress.selectedBranches[option.groupId] == option.branchId
        }
        val optionRestricted = selectedOptions.any { option ->
            option.branchId.equals("aptiv_403a", ignoreCase = true) ||
                restrictedBranchKeywords.any { kw ->
                    option.label.contains(kw, ignoreCase = true) ||
                        option.description.contains(kw, ignoreCase = true)
                }
        }
        if (optionRestricted) return true
        return resolvedProgress.visibleSteps.any { step ->
            !step.branchGroup.isNullOrBlank() &&
                restrictedBranchKeywords.any { kw -> step.title.contains(kw, ignoreCase = true) }
        }
    }

    /**
     * Computes the honest, single-line access evidence summary for the currently selected branch.
     */
    fun resolveAccessBanner(
        profile: VehicleLibraryProfile,
        resolvedProgress: ResolvedStepProgress,
    ): VehicleAccessBannerSummary {
        val restricted = isSelectedBranchRestricted(profile, resolvedProgress)
        val incomplete = profile.completeness == ProfileCompleteness.INCOMPLETE
        val activeBranchOption = profile.branchOptions.firstOrNull { option ->
            resolvedProgress.selectedBranches[option.groupId] == option.branchId
        }
        val activeBranchedSteps = resolvedProgress.visibleSteps.filter { !it.branchGroup.isNullOrBlank() }
        val activeBranchIsOnlyReported = activeBranchedSteps.isNotEmpty() &&
            activeBranchedSteps.all {
                it.evidenceStatus == CapabilityStatus.REPORTED || it.evidenceStatus == CapabilityStatus.UNKNOWN
            }

        val usbStatus = profile.usbEvidence.status
        val wirelessStatus = profile.wirelessEvidence.status
        val hasMismatchRisk = profile.usbEvidence.versionStatus == VersionApplicabilityStatus.VERSION_MISMATCH_RISK ||
            profile.wirelessEvidence.versionStatus == VersionApplicabilityStatus.VERSION_MISMATCH_RISK
        val isOtaRestricted = profile.usbEvidence.versionStatus == VersionApplicabilityStatus.OBSOLETE_OR_OTA_RESTRICTED ||
            profile.wirelessEvidence.versionStatus == VersionApplicabilityStatus.OBSOLETE_OR_OTA_RESTRICTED

        val level = when {
            restricted -> VehicleAccessEvidenceLevel.BRANCH_RESTRICTED
            incomplete -> VehicleAccessEvidenceLevel.INCOMPLETE_DATA
            usbStatus == CapabilityStatus.VERIFIED && !activeBranchIsOnlyReported ->
                VehicleAccessEvidenceLevel.USB_VERIFIED
            usbStatus == CapabilityStatus.VERIFIED && activeBranchIsOnlyReported ->
                VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED
            usbStatus == CapabilityStatus.OBSERVED -> VehicleAccessEvidenceLevel.USB_OBSERVED
            usbStatus == CapabilityStatus.REPORTED -> VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED
            wirelessStatus == CapabilityStatus.REPORTED || wirelessStatus == CapabilityStatus.OBSERVED ->
                VehicleAccessEvidenceLevel.WIRELESS_ONLY_REPORTED
            else -> VehicleAccessEvidenceLevel.UNVERIFIED
        }

        val hasConnectablePath = !incomplete && !restricted && resolvedProgress.visibleSteps.isNotEmpty()

        return VehicleAccessBannerSummary(
            level = level,
            isRestrictedPath = restricted,
            isIncompleteProfile = incomplete,
            hasVersionMismatchRisk = hasMismatchRisk,
            isOtaRestricted = isOtaRestricted,
            hasConnectablePath = hasConnectablePath,
            activeBranchLabel = activeBranchOption?.label,
        )
    }

    /**
     * Resolves which stage and step should be expanded/focused in priority order:
     * 1. Valid return anchor (step ID in visibleSteps, or "wireless" when wirelessGuide exists)
     * 2. First visible step marked for review (content updated)
     * 3. First visible unchecked step
     * 4. All checked -> stage 1 reviewable, allChecked = true
     */
    fun resolveFocusTarget(
        profile: VehicleLibraryProfile,
        stages: List<VehicleGuideStage>,
        resolvedProgress: ResolvedStepProgress,
        returnAnchorStepId: String?,
    ): VehicleGuideFocusTarget {
        val visibleSteps = resolvedProgress.visibleSteps
        if (stages.isEmpty() || visibleSteps.isEmpty()) {
            return VehicleGuideFocusTarget(
                stageKey = null,
                stepId = null,
                focusWireless = returnAnchorStepId == "wireless" && profile.wirelessGuide != null,
                allChecked = false,
            )
        }

        if (returnAnchorStepId == "wireless" && profile.wirelessGuide != null) {
            return VehicleGuideFocusTarget(
                stageKey = null,
                stepId = null,
                focusWireless = true,
                allChecked = visibleSteps.all { it.id in resolvedProgress.activeCheckedIds },
            )
        }

        val stageByStepId = buildMap {
            stages.forEach { stage ->
                stage.steps.forEach { step -> put(step.id, stage.key) }
            }
        }

        if (!returnAnchorStepId.isNullOrBlank()) {
            val anchoredStage = stageByStepId[returnAnchorStepId]
            if (anchoredStage != null) {
                return VehicleGuideFocusTarget(
                    stageKey = anchoredStage,
                    stepId = returnAnchorStepId,
                    allChecked = visibleSteps.all { it.id in resolvedProgress.activeCheckedIds },
                )
            }
        }

        val reviewStep = visibleSteps.firstOrNull { it.id in resolvedProgress.reviewNeededStepIds }
        if (reviewStep != null) {
            return VehicleGuideFocusTarget(
                stageKey = stageByStepId[reviewStep.id],
                stepId = reviewStep.id,
                allChecked = visibleSteps.all { it.id in resolvedProgress.activeCheckedIds },
            )
        }

        val nextUnchecked = visibleSteps.firstOrNull { it.id !in resolvedProgress.activeCheckedIds }
        if (nextUnchecked != null) {
            return VehicleGuideFocusTarget(
                stageKey = stageByStepId[nextUnchecked.id],
                stepId = nextUnchecked.id,
                allChecked = false,
            )
        }

        return VehicleGuideFocusTarget(
            stageKey = stages.first().key,
            stepId = stages.first().steps.first().id,
            allChecked = true,
        )
    }

    /**
     * Resolves the next step to focus after checking [toggledStepId].
     * Only advances when transitioning unchecked -> checked; unchecking stays on current step.
     */
    fun resolveTargetAfterCheck(
        stages: List<VehicleGuideStage>,
        visibleSteps: List<VehicleQuickStep>,
        checkedIdsAfterToggle: Set<String>,
        toggledStepId: String,
        becameChecked: Boolean,
    ): VehicleGuideFocusTarget {
        val stageByStepId = buildMap {
            stages.forEach { stage ->
                stage.steps.forEach { step -> put(step.id, stage.key) }
            }
        }
        if (!becameChecked) {
            return VehicleGuideFocusTarget(
                stageKey = stageByStepId[toggledStepId],
                stepId = toggledStepId,
                allChecked = false,
            )
        }
        val currentIdx = visibleSteps.indexOfFirst { it.id == toggledStepId }
        val nextAfterCurrent = if (currentIdx >= 0) {
            visibleSteps.drop(currentIdx + 1).firstOrNull { it.id !in checkedIdsAfterToggle }
        } else {
            null
        }
        val fallbackUnchecked = visibleSteps.firstOrNull { it.id !in checkedIdsAfterToggle }
        val target = nextAfterCurrent ?: fallbackUnchecked
        return if (target != null) {
            VehicleGuideFocusTarget(
                stageKey = stageByStepId[target.id],
                stepId = target.id,
                allChecked = false,
            )
        } else {
            VehicleGuideFocusTarget(
                stageKey = stageByStepId[toggledStepId],
                stepId = toggledStepId,
                allChecked = visibleSteps.isNotEmpty(),
            )
        }
    }

    /**
     * Builds the compact header subtitle showing only confirmed system info (never unconfirmed
     * placeholders, profile IDs, or update dates — those live in the Technical Archive tab).
     */
    fun buildConfirmedSystemSubtitle(profile: VehicleLibraryProfile): String {
        val parts = mutableListOf<String>()

        val cleanPlatform = profile.platform
            ?.substringBefore("（")
            ?.substringBefore("(")
            ?.trim()
            ?.takeIf { it.isNotBlank() && !isUnconfirmedText(it) }
        if (cleanPlatform != null) {
            parts += cleanPlatform
        }

        val cleanAndroid = profile.androidRelease
            ?.trim()
            ?.takeIf { it.isNotBlank() && !isUnconfirmedText(it) }
        if (cleanAndroid != null) {
            val formatted = if (cleanAndroid.startsWith("Android", ignoreCase = true)) {
                cleanAndroid
            } else {
                "Android $cleanAndroid"
            }
            parts += formatted
        }

        profile.sdk?.let { sdk ->
            parts += "SDK $sdk"
        }

        if (parts.size < 2) {
            profile.screenInches?.takeIf { it.isNotBlank() && !isUnconfirmedText(it) }?.let { inches ->
                parts += "${inches}\""
            }
        }

        if (parts.isEmpty()) {
            val year = profile.year.trim().takeIf { it.isNotBlank() && !isUnconfirmedText(it) }
            if (year != null) parts += year
        }

        return parts.distinct().joinToString(" · ")
    }

    /**
     * Filters out redundant entries in [profile.firmwareIdentifiers] that duplicate the canonical
     * device identifier row (`manufacturer / productModel / device`), ensuring Device ID appears once.
     */
    fun deduplicatedFirmwareIdentifiers(profile: VehicleLibraryProfile): List<Pair<String, String>> {
        val canonicalIds = listOfNotNull(
            profile.manufacturer,
            profile.productModel,
            profile.device,
        ).joinToString(" / ").trim()

        return profile.firmwareIdentifiers.entries.mapNotNull { (key, value) ->
            val trimmedKey = key.trim()
            val trimmedValue = value.trim()
            val duplicatesCanonical = canonicalIds.isNotBlank() &&
                trimmedValue.equals(canonicalIds, ignoreCase = true) &&
                (trimmedKey == "设备标识" || trimmedKey == "裝置識別" || trimmedKey.equals("Device IDs", ignoreCase = true))
            if (duplicatesCanonical) null else trimmedKey to trimmedValue
        }
    }

    fun isUnconfirmedText(text: String): Boolean {
        val lower = text.trim().lowercase()
        if (lower.isEmpty()) return true
        return unconfirmedHints.any { lower.contains(it) }
    }

    fun currentStepIdForGoConnect(
        stages: List<VehicleGuideStage>,
        expandedStageKey: String?,
        activeStepId: String?,
        visibleSteps: List<VehicleQuickStep>,
    ): String? {
        if (!activeStepId.isNullOrBlank() && visibleSteps.any { it.id == activeStepId }) {
            return activeStepId
        }
        val expandedStage = stages.firstOrNull { it.key == expandedStageKey }
        return expandedStage?.steps?.firstOrNull()?.id ?: visibleSteps.firstOrNull()?.id
    }

    /**
     * Selects the active step within [stage]: prioritizes [preferredStepId] if it belongs to [stage],
     * then review-needed, then first unchecked, then first step in [stage].
     */
    fun activeStepInStage(
        stage: VehicleGuideStage,
        preferredStepId: String?,
        resolvedProgress: ResolvedStepProgress,
    ): VehicleQuickStep {
        if (!preferredStepId.isNullOrBlank()) {
            stage.steps.firstOrNull { it.id == preferredStepId }?.let { return it }
        }
        stage.steps.firstOrNull { it.id in resolvedProgress.reviewNeededStepIds }?.let { return it }
        stage.steps.firstOrNull { it.id !in resolvedProgress.activeCheckedIds }?.let { return it }
        return stage.steps.first()
    }
}
