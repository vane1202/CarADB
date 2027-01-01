package com.sky22333.skyadb.ui.vehicle

import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.ProfileCompleteness
import com.sky22333.skyadb.vehicle.library.ResolvedStepProgress
import com.sky22333.skyadb.vehicle.library.VehicleBranchOption
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleQuickStep
import com.sky22333.skyadb.vehicle.library.VersionApplicabilityStatus

import java.util.Locale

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

enum class VehicleStepApplicability {
    APPLICABLE,
    RESTRICTED_REFERENCE_ONLY,
}

data class VehicleDetailReadingState(
    val expandedStageKey: String? = null,
    val activeStepId: String? = null,
    val expandedDetailStepIds: Set<String> = emptySet(),
    val recoveryExpanded: Boolean = false,
    val wirelessExpanded: Boolean = false,
    val commandsExpanded: Boolean = false,
    val sessionDetailsExpanded: Boolean = true,
    val tabScrollPositions: Map<Int, Pair<Int, Int>> = emptyMap(),
    val initialized: Boolean = false,
)

/**
 * In-memory unsaved draft for the Add Field Record dialog, isolated per profileId.
 * Kept strictly in RAM (never persisted to disk or logged) so unredacted edits survive
 * single/two-pane layout switches and rotations without leaking across profiles or to storage.
 */
data class FieldRecordDraftState(
    val isOpen: Boolean = false,
    val capabilityName: String = "",
    val status: CapabilityStatus = CapabilityStatus.OBSERVED,
    val toolVersion: String = "",
    val note: String = "",
) {
    val isEmpty: Boolean
        get() = capabilityName.isEmpty() &&
            status == CapabilityStatus.OBSERVED &&
            toolVersion.isEmpty() &&
            note.isEmpty()
}

/**
 * Localized prompt scaffolding for Stage 1 verification summaries and scope warnings.
 * Verbatim profile archive fields remain unmodified from the offline JSON assets while
 * added prompt chrome adapts to EN / zh-CN / zh-TW string resources.
 */
data class VehicleVerifySummaryCopy(
    val fallbackOs: String = "车机系统",
    val checkIncompleteFormat: String = "核对年款与 %1\$s 版本",
    val checkBranchSuffixFormat: String = "核对主版本尾号区分 %1\$s",
    val checkTargetFormat: String = "核对 %1\$s",
    val checkGeneric: String = "核对适用版本与配置",
    val sentenceWithMenuFormat: String = "在%1\$s%2\$s。",
    val sentencePlainFormat: String = "%1\$s。",
    val exclusionNotApplicableFormat: String = "%1\$s不适用。",
    val exclusionIncompletePrefixFormat: String = "资料不完整，%1\$s",
    val exclusionIncompleteDefault: String = "资料不完整，暂无已核实合规接入入口。",
    val exclusionAdbModeRequired: String = "须实车工程模式保留「ADB 模式」。",
    val thisModelLabel: String = "本车型",
    val stopDefault: String = "须停车并获车主授权；存在告警或版本不符时立即停止。",
    val stopWithParkingPrefixFormat: String = "须停车并获车主授权；%1\$s",
) {
    companion object {
        val ChineseDefault = VehicleVerifySummaryCopy()
    }
}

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
     * Returns the description of the active restricted branch (if any), used as the single source
     * of truth for restricted-path explanations in banners, stage headers, and step bodies.
     */
    fun activeRestrictedBranchReason(
        profile: VehicleLibraryProfile,
        resolvedProgress: ResolvedStepProgress,
    ): String? {
        if (!isSelectedBranchRestricted(profile, resolvedProgress)) return null
        val selectedOptions = profile.branchOptions.filter { option ->
            resolvedProgress.selectedBranches[option.groupId] == option.branchId
        }
        val restrictedOption = selectedOptions.firstOrNull { option ->
            option.branchId.equals("aptiv_403a", ignoreCase = true) ||
                restrictedBranchKeywords.any { kw ->
                    option.label.contains(kw, ignoreCase = true) ||
                        option.description.contains(kw, ignoreCase = true)
                }
        }
        return restrictedOption?.description?.takeIf(String::isNotBlank)
    }

    /**
     * Single source of truth for step applicability under the currently selected branch.
     * On a restricted host (e.g., CA-0010 Aptiv 403A), shared generic USB preparation and
     * USB connect/auth/verify steps are downgraded to [VehicleStepApplicability.RESTRICTED_REFERENCE_ONLY]
     * so they are never presented as recommended or required USB actions.
     */
    fun resolveStepApplicability(
        profile: VehicleLibraryProfile,
        resolvedProgress: ResolvedStepProgress,
        stage: VehicleGuideStage,
        step: VehicleQuickStep,
    ): VehicleStepApplicability {
        val restricted = isSelectedBranchRestricted(profile, resolvedProgress)
        if (!restricted) return VehicleStepApplicability.APPLICABLE
        val isGenericSharedUsbStep = step.branchGroup.isNullOrBlank() &&
            !step.isWireless &&
            (stage.kind == VehicleGuideStageKind.PREPARE_GEAR || stage.kind == VehicleGuideStageKind.CONNECT_AND_VERIFY)
        return if (isGenericSharedUsbStep) {
            VehicleStepApplicability.RESTRICTED_REFERENCE_ONLY
        } else {
            VehicleStepApplicability.APPLICABLE
        }
    }

    /**
     * Formats the step actor + menu path without duplicate prefixes like "车机 · 车机：..." or
     * "手机或平板 · 手机/平板：...".
     */
    fun formatStepLocation(actorLabel: String, menuPath: String): String {
        val trimmedPath = menuPath.trim()
        if (trimmedPath.isEmpty()) return actorLabel
        val cleaned = stripLeadingActorPrefix(trimmedPath, actorLabel)
        if (cleaned.isEmpty()) return actorLabel
        val lowerPath = cleaned.lowercase()
        val lowerActor = actorLabel.trim().lowercase()
        return if (lowerPath.startsWith(lowerActor)) cleaned else "$actorLabel · $cleaned"
    }

    private fun stripLeadingActorPrefix(menuPath: String, actorLabel: String): String {
        val prefixes = listOf(
            actorLabel.trim(),
            "车机",
            "車機",
            "手机/平板",
            "手機/平板",
            "手机或平板",
            "手機或平板",
            "两端",
            "兩端",
            "Head unit",
            "Phone / Tablet",
            "Both sides",
        ).filter { it.isNotBlank() }.distinct()
        for (prefix in prefixes) {
            for (sep in listOf("：", ":", " · ", " - ")) {
                val candidate = "$prefix$sep"
                if (menuPath.startsWith(candidate, ignoreCase = true)) {
                    return menuPath.substring(candidate.length).trim()
                }
            }
        }
        return menuPath
    }

    private fun cleanInlineMenuPath(menuPath: String): String {
        var cleaned = stripLeadingActorPrefix(menuPath.trim(), "")
        cleaned = cleaned
            .replace(Regex("[（(][^）)]*[）)]"), "")
            .replace(Regex("\\s*/\\s*[^→]+$"), "")
            .trim()
        return cleaned
    }

    /**
     * Builds a concise, profile-driven Stage 1 (VERIFY_VERSION) action + exclusion summary
     * dynamically from each profile's real fields. Never duplicates [profile.displayTitle]
     * (already shown in the header) and never hardcodes one vehicle's copy onto another.
     * Added prompt scaffolding is supplied via [copy] so EN / zh-CN / zh-TW stay localized
     * while built-in archive text remains verbatim.
     */
    fun buildConciseVerifySummary(
        profile: VehicleLibraryProfile,
        step: VehicleQuickStep,
        copy: VehicleVerifySummaryCopy = VehicleVerifySummaryCopy.ChineseDefault,
    ): String {
        val menu = cleanInlineMenuPath(step.menuPath)
        val isIncomplete = profile.completeness == ProfileCompleteness.INCOMPLETE
        val cleanPlatform = profile.platform
            ?.substringBefore("（")
            ?.substringBefore("(")
            ?.trim()
            ?.takeIf { it.isNotBlank() && !isUnconfirmedText(it) }
        val cleanAndroid = profile.androidRelease
            ?.trim()
            ?.takeIf { it.isNotBlank() && !isUnconfirmedText(it) }
            ?.let { if (it.startsWith("Android", ignoreCase = true)) it else "Android $it" }

        val checkTarget = when {
            isIncomplete -> {
                val sysName = cleanPlatform ?: copy.fallbackOs
                String.format(Locale.ROOT, copy.checkIncompleteFormat, sysName)
            }
            profile.branchOptions.size >= 2 && step.action.contains("尾号") -> {
                val branchNames = profile.branchOptions.map { opt ->
                    opt.label
                        .replace("主机", "")
                        .replace(Regex("[（(]如主版本尾号\\s*([^）)·]+).*?[）)]"), " $1")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                String.format(Locale.ROOT, copy.checkBranchSuffixFormat, branchNames.joinToString(" / "))
            }
            cleanAndroid != null -> {
                val extraTag = when {
                    profile.platform?.contains("OnStyle", ignoreCase = true) == true && cleanPlatform != null ->
                        "$cleanPlatform / $cleanAndroid"
                    profile.platform?.contains("全志 T7", ignoreCase = true) == true ->
                        "全志 T7 / $cleanAndroid"
                    else -> cleanAndroid
                }
                String.format(Locale.ROOT, copy.checkTargetFormat, extraTag)
            }
            else -> {
                val condition = extractApplicableVersionCondition(profile.applicableVersions)
                    ?: cleanPlatform
                if (!condition.isNullOrBlank()) {
                    String.format(Locale.ROOT, copy.checkTargetFormat, condition)
                } else {
                    copy.checkGeneric
                }
            }
        }

        val firstSentence = if (menu.isNotBlank()) {
            String.format(Locale.ROOT, copy.sentenceWithMenuFormat, menu, checkTarget)
        } else {
            val formatted = String.format(Locale.ROOT, copy.sentencePlainFormat, checkTarget)
            formatted.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
        val rawExclusion = extractConciseExclusion(profile, copy)
        val exclusion = rawExclusion?.takeUnless {
            it == copy.exclusionAdbModeRequired && firstSentence.contains("ADB 模式")
        }
        val joiner = if (firstSentence.endsWith("。")) "" else " "
        val combined = if (!exclusion.isNullOrBlank()) "$firstSentence$joiner$exclusion" else firstSentence
        return combined
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    /**
     * Preserves full version-range and switch preconditions from [applicableVersions]
     * (e.g. "银河 OS 2.0.0 及以上、2.0.5 以下且工程模式保留 ADB 开关") instead of truncating
     * a version range down to a single version number.
     */
    private fun extractApplicableVersionCondition(applicableVersions: String): String? {
        val raw = applicableVersions.trim()
        if (raw.isEmpty()) return null
        val galaxyCondition = Regex("银河\\s*OS[^；。()（）]+")
            .find(raw)
            ?.value
            ?.trim()
            ?.removeSuffix("的固件")
            ?.trim()
        if (!galaxyCondition.isNullOrBlank()) return galaxyCondition
        return Regex("1\\.6T\\s*臻/雅").find(raw)?.value?.trim()
    }

    /**
     * Extracts a concise exclusion / scope boundary sentence from the profile's own
     * [applicableVersions] or [generationNote] without repeating [profile.displayTitle].
     */
    fun extractConciseExclusion(
        profile: VehicleLibraryProfile,
        copy: VehicleVerifySummaryCopy = VehicleVerifySummaryCopy.ChineseDefault,
    ): String? {
        val rawApplicable = profile.applicableVersions.trim()
        val rawNote = profile.generationNote?.trim().orEmpty()

        // 1. Check parenthetical exclusion in applicableVersions first, e.g. "(不适用第三代 H6 Android 9)"
        val parenExclusion = Regex("[（(]((?:不适用|不保证|严禁|不可)[^）)]+)[）)]")
            .find(rawApplicable)?.groupValues?.getOrNull(1)?.trim()
        if (!parenExclusion.isNullOrBlank()) {
            val normalized = when {
                parenExclusion.startsWith("不适用") -> {
                    val excludedSubject = parenExclusion.removePrefix("不适用").trim()
                        .replace(Regex("(H6)\\s+(Android\\s*[0-9.]+)"), "$1（$2）")
                    String.format(Locale.ROOT, copy.exclusionNotApplicableFormat, excludedSubject)
                }
                parenExclusion.startsWith("不保证") -> {
                    val subject = parenExclusion.removePrefix("不保证").removeSuffix("通用").trim()
                    String.format(Locale.ROOT, copy.exclusionNotApplicableFormat, subject)
                }
                else -> ensureChinesePeriod(parenExclusion)
            }
            return stripFullTitleIfPresent(normalized, profile.displayTitle, copy.thisModelLabel)
        }

        // 2. Check semicolon/comma exclusion clauses in applicableVersions or generationNote
        val combinedSource = listOf(rawApplicable, rawNote).filter { it.isNotBlank() }.joinToString("；")
        val clauseRegex = Regex("((?:严禁|不得|不可|不适用|切勿)[^；。]+)")
        val clause = clauseRegex.find(combinedSource)?.groupValues?.getOrNull(1)?.trim()
        if (!clause.isNullOrBlank()) {
            var concise = clause
                .replace(Regex("（CA-\\d+[^）]*）"), "")
                .replace("技术方案", "")
                .replace("与本档案", "")
                .trim()
            if (profile.completeness == ProfileCompleteness.INCOMPLETE && !concise.contains("资料不完整")) {
                concise = String.format(Locale.ROOT, copy.exclusionIncompletePrefixFormat, concise)
            }
            return stripFullTitleIfPresent(ensureChinesePeriod(concise), profile.displayTitle, copy.thisModelLabel)
        }

        // 3. Incomplete profile fallback
        if (profile.completeness == ProfileCompleteness.INCOMPLETE) {
            return copy.exclusionIncompleteDefault
        }

        // 4. Single-source / precondition caveat (e.g. CA-0004)
        if (rawNote.contains("保留「ADB 模式」")) {
            return copy.exclusionAdbModeRequired
        }
        return null
    }

    /**
     * Builds a concise persistent scope reminder shown when user leaves Stage 1.
     */
    fun buildConciseScopeWarning(
        profile: VehicleLibraryProfile,
        copy: VehicleVerifySummaryCopy = VehicleVerifySummaryCopy.ChineseDefault,
    ): String? {
        val exclusion = extractConciseExclusion(profile, copy)
        if (!exclusion.isNullOrBlank()) return exclusion
        return profile.generationNote?.takeIf(String::isNotBlank)
    }

    /**
     * Ensures Stage 1 always displays parking, owner authorization, alert, and version mismatch
     * stop requirements concisely without hiding any profile-specific prohibitions.
     */
    fun buildConciseVerifyStopWarning(
        step: VehicleQuickStep,
        copy: VehicleVerifySummaryCopy = VehicleVerifySummaryCopy.ChineseDefault,
    ): String {
        val raw = step.stopConditions.trim()
        if (raw.isEmpty()) return copy.stopDefault
        val mentionsParking = raw.contains("停车") || raw.contains("行驶中") || raw.contains("P 档")
        val mentionsAuth = raw.contains("授权")
        return when {
            mentionsParking && mentionsAuth && raw.length <= 42 -> {
                if (raw.contains("停车")) {
                    raw
                } else {
                    val remainder = raw
                        .replace(Regex("^(?:行驶中[、，,]?)?(?:未(?:取得|获)车主授权(?:[、，,]|或)?)?"), "")
                        .trim()
                    if (remainder.isNotBlank()) {
                        String.format(Locale.ROOT, copy.stopWithParkingPrefixFormat, remainder)
                    } else {
                        raw
                    }
                }
            }
            else -> raw
        }
    }

    private fun ensureChinesePeriod(text: String): String {
        val trimmed = text.trim().trimEnd('，', ',', '；', ';')
        return if (trimmed.endsWith("。") || trimmed.endsWith(".")) trimmed else "$trimmed。"
    }

    private fun stripFullTitleIfPresent(
        text: String,
        displayTitle: String,
        replacement: String = "本车型",
    ): String {
        if (displayTitle.isBlank() || !text.contains(displayTitle)) return text
        return text.replace(displayTitle, replacement).trim()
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
