package com.sky22333.skyadb.vehicle.center

import com.sky22333.skyadb.command.CommandRegistry

enum class PolicyKeyPresence {
    PRESENT,
    MISSING,
    UNKNOWN,
}

data class PolicySegment(
    val mode: String,
    val filters: List<String>,
)

sealed interface ParsedPolicyControl {
    data object KeyMissing : ParsedPolicyControl
    data object Empty : ParsedPolicyControl
    data object LiteralNull : ParsedPolicyControl
    data class Structured(
        val rawValue: String,
        val segments: List<PolicySegment>,
        val hasWildcardOrExclusion: Boolean,
    ) : ParsedPolicyControl
    data class Unparseable(
        val rawValue: String,
        val reason: String,
    ) : ParsedPolicyControl
}

data class PolicyControlSnapshot(
    val sessionId: String,
    val deviceKey: String,
    val rawValue: String?,
    val keyPresence: PolicyKeyPresence,
    val parsed: ParsedPolicyControl,
    val capturedAtMillis: Long,
)

data class PolicyWritePreview(
    val canApply: Boolean,
    val targetPackage: String,
    val beforeRaw: String?,
    val afterRaw: String?,
    val blockReason: String? = null,
    val disclaimer: String = "可能仅隐藏 Android 标准导航栏，厂商悬浮界面（如 SystemUI 悬浮条）可能保持不变。",
)

data class PolicyRollbackPlan(
    val canRollback: Boolean,
    val commandId: String,
    val restoreValue: String?,
    val conflictReason: String? = null,
)

data class PolicyVerificationResult(
    val writeSuccess: Boolean,
    val readbackMatched: Boolean,
    val windowChanged: Boolean?,
    val visualConfirmed: Boolean = false,
    val exitRestored: Boolean = false,
    val rebootPersisted: Boolean? = null,
    val summary: String,
)

object PolicyControlEngine {
    private val validModeRegex = Regex("""^immersive\.(full|status|navigation|preconfirms)$""")

    fun hasPolicyControlKey(settingsListGlobalOutput: String?): PolicyKeyPresence {
        if (settingsListGlobalOutput == null) return PolicyKeyPresence.UNKNOWN
        val exists = settingsListGlobalOutput.lineSequence()
            .map(String::trim)
            .any { it == "policy_control" || it.startsWith("policy_control=") }
        return if (exists) PolicyKeyPresence.PRESENT else PolicyKeyPresence.MISSING
    }

    fun parse(getOutput: String?, keyPresence: PolicyKeyPresence): ParsedPolicyControl {
        val trimmed = getOutput?.trim()
        if (trimmed == null) {
            return if (keyPresence == PolicyKeyPresence.MISSING) ParsedPolicyControl.KeyMissing else ParsedPolicyControl.Unparseable("", "读取失败或权限受限")
        }
        if (trimmed.equals("null", ignoreCase = true)) {
            return when (keyPresence) {
                PolicyKeyPresence.MISSING -> ParsedPolicyControl.KeyMissing
                PolicyKeyPresence.PRESENT -> ParsedPolicyControl.LiteralNull
                PolicyKeyPresence.UNKNOWN -> ParsedPolicyControl.Unparseable(trimmed, "无法区分键缺失与字面 null，只读展示")
            }
        }
        if (trimmed.isEmpty()) return ParsedPolicyControl.Empty

        val parts = trimmed.split(':')
        val segments = mutableListOf<PolicySegment>()
        var hasWildcardOrExclusion = false
        for (part in parts) {
            val eqIdx = part.indexOf('=')
            if (eqIdx <= 0) {
                return ParsedPolicyControl.Unparseable(trimmed, "存在无法解析的策略片段：$part")
            }
            val mode = part.substring(0, eqIdx).trim()
            if (!validModeRegex.matches(mode)) {
                return ParsedPolicyControl.Unparseable(trimmed, "包含未知策略模式：$mode")
            }
            val rawFilters = part.substring(eqIdx + 1).trim()
            if (rawFilters.isEmpty()) {
                return ParsedPolicyControl.Unparseable(trimmed, "策略模式 $mode 缺少过滤目标")
            }
            val filters = rawFilters.split(',').map(String::trim).filter(String::isNotEmpty)
            if (filters.any { it == "*" || it.equals("apps", ignoreCase = true) || it.startsWith("-") }) {
                hasWildcardOrExclusion = true
            }
            segments += PolicySegment(mode = mode, filters = filters)
        }
        return ParsedPolicyControl.Structured(
            rawValue = trimmed,
            segments = segments,
            hasWildcardOrExclusion = hasWildcardOrExclusion,
        )
    }

    fun previewAddNavigationPackage(
        snapshot: PolicyControlSnapshot,
        packageName: String,
        protection: VehicleAppProtection,
    ): PolicyWritePreview {
        val pkg = packageName.trim()
        if (!CommandRegistry.isValidAndroidPackage(pkg)) {
            return PolicyWritePreview(
                canApply = false,
                targetPackage = pkg,
                beforeRaw = snapshot.rawValue,
                afterRaw = null,
                blockReason = "包名不合法或包含通配符（禁止使用 * 或 apps）",
            )
        }
        if (protection != VehicleAppProtection.KNOWN_OPTIONAL) {
            return PolicyWritePreview(
                canApply = false,
                targetPackage = pkg,
                beforeRaw = snapshot.rawValue,
                afterRaw = null,
                blockReason = "目标属于核心保护或依赖不明组件，禁止修改显示策略",
            )
        }
        return when (val parsed = snapshot.parsed) {
            is ParsedPolicyControl.Unparseable -> PolicyWritePreview(
                canApply = false,
                targetPackage = pkg,
                beforeRaw = snapshot.rawValue,
                afterRaw = null,
                blockReason = "当前策略不可安全解析（${parsed.reason}），已阻断写入以防止覆盖原厂规则",
            )
            ParsedPolicyControl.KeyMissing,
            ParsedPolicyControl.Empty,
            ParsedPolicyControl.LiteralNull -> PolicyWritePreview(
                canApply = true,
                targetPackage = pkg,
                beforeRaw = snapshot.rawValue,
                afterRaw = "immersive.navigation=$pkg",
            )
            is ParsedPolicyControl.Structured -> {
                if (parsed.hasWildcardOrExclusion) {
                    return PolicyWritePreview(
                        canApply = false,
                        targetPackage = pkg,
                        beforeRaw = snapshot.rawValue,
                        afterRaw = null,
                        blockReason = "当前策略含通配范围或排除项（如 * / apps / -pkg），语义重叠风险高，已阻断修改",
                    )
                }
                val existingNav = parsed.segments.firstOrNull { it.mode == "immersive.navigation" }
                val updatedSegments = if (existingNav != null) {
                    val mergedFilters = (existingNav.filters + pkg).distinct()
                    parsed.segments.map {
                        if (it.mode == "immersive.navigation") it.copy(filters = mergedFilters) else it
                    }
                } else {
                    parsed.segments + PolicySegment("immersive.navigation", listOf(pkg))
                }
                val after = updatedSegments.joinToString(":") { "${it.mode}=${it.filters.joinToString(",")}" }
                PolicyWritePreview(
                    canApply = true,
                    targetPackage = pkg,
                    beforeRaw = snapshot.rawValue,
                    afterRaw = after,
                )
            }
        }
    }

    fun previewBatchNavigationPackages(
        snapshot: PolicyControlSnapshot,
        selectedPackages: Set<String>,
        appProtections: Map<String, VehicleAppProtection>,
    ): PolicyWritePreview {
        val validSelected = selectedPackages.map(String::trim).filter(String::isNotEmpty).toSet()
        if (validSelected.isEmpty()) {
            return PolicyWritePreview(
                canApply = false,
                targetPackage = "批量选择",
                beforeRaw = snapshot.rawValue,
                afterRaw = null,
                blockReason = "请至少勾选一个已确认的普通第三方应用。",
            )
        }
        for (pkg in validSelected) {
            if (!CommandRegistry.isValidAndroidPackage(pkg)) {
                return PolicyWritePreview(
                    canApply = false,
                    targetPackage = pkg,
                    beforeRaw = snapshot.rawValue,
                    afterRaw = null,
                    blockReason = "包含非法包名或通配符：$pkg",
                )
            }
            if (appProtections[pkg] != VehicleAppProtection.KNOWN_OPTIONAL) {
                return PolicyWritePreview(
                    canApply = false,
                    targetPackage = pkg,
                    beforeRaw = snapshot.rawValue,
                    afterRaw = null,
                    blockReason = "$pkg 属于受保护或依赖不明组件，已阻断批量写入。",
                )
            }
        }
        return when (val parsed = snapshot.parsed) {
            is ParsedPolicyControl.Unparseable -> PolicyWritePreview(
                canApply = false,
                targetPackage = validSelected.joinToString(","),
                beforeRaw = snapshot.rawValue,
                afterRaw = null,
                blockReason = "当前策略不可安全解析（${parsed.reason}），已阻断写入。",
            )
            ParsedPolicyControl.KeyMissing,
            ParsedPolicyControl.Empty,
            ParsedPolicyControl.LiteralNull -> PolicyWritePreview(
                canApply = true,
                targetPackage = validSelected.joinToString(","),
                beforeRaw = snapshot.rawValue,
                afterRaw = "immersive.navigation=${validSelected.sorted().joinToString(",")}",
            )
            is ParsedPolicyControl.Structured -> {
                if (parsed.hasWildcardOrExclusion) {
                    return PolicyWritePreview(
                        canApply = false,
                        targetPackage = validSelected.joinToString(","),
                        beforeRaw = snapshot.rawValue,
                        afterRaw = null,
                        blockReason = "当前策略含通配范围或排除项，已阻断修改。",
                    )
                }
                val existingNav = parsed.segments.firstOrNull { it.mode == "immersive.navigation" }
                val updatedSegments = if (existingNav != null) {
                    val merged = (existingNav.filters + validSelected).distinct()
                    parsed.segments.map {
                        if (it.mode == "immersive.navigation") it.copy(filters = merged) else it
                    }
                } else {
                    parsed.segments + PolicySegment("immersive.navigation", validSelected.sorted())
                }
                PolicyWritePreview(
                    canApply = true,
                    targetPackage = validSelected.joinToString(","),
                    beforeRaw = snapshot.rawValue,
                    afterRaw = updatedSegments.joinToString(":") { "${it.mode}=${it.filters.joinToString(",")}" },
                )
            }
        }
    }

    fun extractNavigationPackages(parsed: ParsedPolicyControl): Set<String> {
        if (parsed !is ParsedPolicyControl.Structured) return emptySet()
        return parsed.segments
            .firstOrNull { it.mode == "immersive.navigation" }
            ?.filters
            ?.filter { CommandRegistry.isValidAndroidPackage(it) }
            ?.toSet()
            .orEmpty()
    }

    fun extractAllPackages(parsed: ParsedPolicyControl): Set<String> {
        if (parsed !is ParsedPolicyControl.Structured) return emptySet()
        return parsed.segments
            .flatMap { it.filters }
            .filter { CommandRegistry.isValidAndroidPackage(it) }
            .toSet()
    }

    /**
     * Builds a preview for the target operable package set [selectedOperablePackages] while strictly
     * preserving any unlisted packages in `immersive.navigation` and any other policy segments.
     */
    fun previewTargetNavigationPackages(
        snapshot: PolicyControlSnapshot,
        selectedOperablePackages: Set<String>,
        operablePackages: Set<String>,
        appProtections: Map<String, VehicleAppProtection>,
    ): PolicyWritePreview {
        val validSelected = selectedOperablePackages.map(String::trim).filter(String::isNotEmpty).toSet()
        for (pkg in validSelected) {
            if (!CommandRegistry.isValidAndroidPackage(pkg)) {
                return PolicyWritePreview(
                    canApply = false,
                    targetPackage = pkg,
                    beforeRaw = snapshot.rawValue,
                    afterRaw = null,
                    blockReason = "包含非法包名或通配符：$pkg",
                )
            }
            if (appProtections[pkg] != VehicleAppProtection.KNOWN_OPTIONAL) {
                return PolicyWritePreview(
                    canApply = false,
                    targetPackage = pkg,
                    beforeRaw = snapshot.rawValue,
                    afterRaw = null,
                    blockReason = "$pkg 属于受保护或依赖不明组件，已阻断写入。",
                )
            }
        }
        return when (val parsed = snapshot.parsed) {
            is ParsedPolicyControl.Unparseable -> PolicyWritePreview(
                canApply = false,
                targetPackage = validSelected.joinToString(",").ifEmpty { "policy_control" },
                beforeRaw = snapshot.rawValue,
                afterRaw = null,
                blockReason = "当前策略不可安全解析（${parsed.reason}），已阻断写入以防覆盖原厂规则。",
            )
            ParsedPolicyControl.KeyMissing,
            ParsedPolicyControl.Empty,
            ParsedPolicyControl.LiteralNull -> {
                if (validSelected.isEmpty()) {
                    PolicyWritePreview(
                        canApply = false,
                        targetPackage = "policy_control",
                        beforeRaw = snapshot.rawValue,
                        afterRaw = null,
                        blockReason = "当前策略与待提交选择均为空，无需写入。",
                    )
                } else {
                    PolicyWritePreview(
                        canApply = true,
                        targetPackage = validSelected.sorted().joinToString(","),
                        beforeRaw = snapshot.rawValue,
                        afterRaw = "immersive.navigation=${validSelected.sorted().joinToString(",")}",
                    )
                }
            }
            is ParsedPolicyControl.Structured -> {
                if (parsed.hasWildcardOrExclusion) {
                    return PolicyWritePreview(
                        canApply = false,
                        targetPackage = validSelected.joinToString(",").ifEmpty { "policy_control" },
                        beforeRaw = snapshot.rawValue,
                        afterRaw = null,
                        blockReason = "当前策略含通配范围或排除项，已阻断修改。",
                    )
                }
                val existingNav = parsed.segments.firstOrNull { it.mode == "immersive.navigation" }
                val unlistedNav = existingNav?.filters?.filterNot { it in operablePackages }.orEmpty()
                val mergedNav = (unlistedNav + validSelected.sorted()).distinct()
                val updatedSegments = buildList {
                    parsed.segments.forEach { seg ->
                        if (seg.mode == "immersive.navigation") {
                            if (mergedNav.isNotEmpty()) add(seg.copy(filters = mergedNav))
                        } else {
                            add(seg)
                        }
                    }
                    if (existingNav == null && mergedNav.isNotEmpty()) {
                        add(PolicySegment("immersive.navigation", mergedNav))
                    }
                }
                val afterRaw = if (updatedSegments.isEmpty()) "null" else {
                    updatedSegments.joinToString(":") { "${it.mode}=${it.filters.joinToString(",")}" }
                }
                PolicyWritePreview(
                    canApply = true,
                    targetPackage = validSelected.sorted().joinToString(",").ifEmpty { "清空可操作全屏项" },
                    beforeRaw = snapshot.rawValue,
                    afterRaw = afterRaw,
                )
            }
        }
    }

    fun planRollback(
        originalSnapshot: PolicyControlSnapshot,
        expectedAppliedRaw: String?,
        liveRawValue: String?,
        liveKeyPresence: PolicyKeyPresence,
    ): PolicyRollbackPlan {
        val currentMatchesApplied = when {
            expectedAppliedRaw == null -> false
            liveRawValue?.trim() == expectedAppliedRaw -> true
            else -> false
        }
        if (!currentMatchesApplied) {
            return PolicyRollbackPlan(
                canRollback = false,
                commandId = "",
                restoreValue = null,
                conflictReason = "检测到 policy_control 已被外部工具修改（当前：${liveRawValue ?: liveKeyPresence.name}），禁止盲目覆盖。",
            )
        }
        return when (originalSnapshot.keyPresence) {
            PolicyKeyPresence.MISSING -> PolicyRollbackPlan(
                canRollback = true,
                commandId = "DISP-08",
                restoreValue = null,
            )
            PolicyKeyPresence.PRESENT -> PolicyRollbackPlan(
                canRollback = true,
                commandId = "DISP-07",
                restoreValue = originalSnapshot.rawValue ?: "",
            )
            PolicyKeyPresence.UNKNOWN -> PolicyRollbackPlan(
                canRollback = false,
                commandId = "",
                restoreValue = null,
                conflictReason = "原始键存在性未知，禁用自动回滚。",
            )
        }
    }
}
