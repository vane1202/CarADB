package com.sky22333.skyadb.vehicle.library

import android.content.res.AssetManager
import kotlinx.serialization.json.Json

interface AssetTextSource {
    fun openText(relativePath: String): String?
    fun exists(relativePath: String): Boolean
}

class AndroidAssetTextSource(
    private val assetManager: AssetManager,
    private val baseDir: String = "vehicle_library",
) : AssetTextSource {
    override fun openText(relativePath: String): String? {
        return try {
            assetManager.open("$baseDir/$relativePath").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

    override fun exists(relativePath: String): Boolean {
        val full = "$baseDir/$relativePath"
        return try {
            assetManager.open(full).use { true }
        } catch (_: Exception) {
            false
        }
    }
}

class VehicleLibraryLoader(
    private val source: AssetTextSource,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        coerceInputValues = true
    }

    fun load(): VehicleLibraryLoadResult {
        val warnings = mutableListOf<String>()
        val manifestRaw = source.openText("manifest.json")
        if (manifestRaw.isNullOrBlank()) {
            return VehicleLibraryLoadResult(
                warnings = listOf("未能读取车型技术库索引 manifest.json"),
            )
        }

        val manifest = try {
            json.decodeFromString(VehicleLibraryManifest.serializer(), manifestRaw)
        } catch (error: Exception) {
            return VehicleLibraryLoadResult(
                warnings = listOf("车型技术库索引解析失败：${error.message?.take(80).orEmpty()}"),
            )
        }

        val profiles = mutableListOf<VehicleLibraryProfile>()
        val guides = mutableMapOf<String, VehicleGuideDocument>()
        val seenIds = mutableSetOf<String>()

        manifest.profiles.forEach { profilePath ->
            if (!VehicleLibraryValidator.isSafeRelativeAssetPath(profilePath, "profiles/", ".json")) {
                warnings += "已忽略非法车型档案路径：$profilePath"
                return@forEach
            }
            val rawProfile = source.openText(profilePath)
            if (rawProfile.isNullOrBlank()) {
                warnings += "车型档案缺失或为空：$profilePath"
                return@forEach
            }
            val decoded = try {
                json.decodeFromString(VehicleLibraryProfile.serializer(), rawProfile)
            } catch (error: Exception) {
                warnings += "车型档案解析失败（$profilePath）：${error.message?.take(80).orEmpty()}"
                return@forEach
            }

            if (decoded.id.isBlank() || decoded.displayTitle.isBlank()) {
                warnings += "车型档案缺少必需标识字段：$profilePath"
                return@forEach
            }
            if (!seenIds.add(decoded.id)) {
                warnings += "忽略重复车型编号：${decoded.id}"
                return@forEach
            }

            val sanitizedSources = decoded.sources.map { ref ->
                val rawUrl = ref.url?.trim()?.takeIf(String::isNotEmpty)
                val safeUrl = if (rawUrl == null) {
                    null
                } else if (VehicleLibraryValidator.isSafeExternalHttpsUrl(rawUrl)) {
                    rawUrl
                } else {
                    warnings += "已过滤不安全来源链接（${decoded.id}）：${ref.title}"
                    null
                }
                val cleanedRef = ref.copy(
                    title = VehicleLibraryValidator.sanitizeText(ref.title),
                    url = safeUrl,
                    applicableFirmware = ref.applicableFirmware?.let(VehicleLibraryValidator::sanitizeText),
                    provenSteps = ref.provenSteps?.let(VehicleLibraryValidator::sanitizeText),
                    conflictNote = ref.conflictNote?.let(VehicleLibraryValidator::sanitizeText),
                    licenseNote = ref.licenseNote?.let(VehicleLibraryValidator::sanitizeText),
                )
                if (VehicleLibraryValidator.isMisattributedGenericDocSource(cleanedRef)) {
                    warnings += "检测到通用 Android 文档充当车型专属证据（${decoded.id}）：${cleanedRef.title}"
                }
                cleanedRef
            }

            val seenStepIds = mutableSetOf<String>()

            fun sanitizeStepList(steps: List<VehicleQuickStep>): List<VehicleQuickStep> {
                val result = mutableListOf<VehicleQuickStep>()
                steps.sortedBy { it.stepNumber }.forEach { step ->
                    val stepId = step.id.trim()
                    if (stepId.isEmpty()) {
                        warnings += "忽略缺少步骤编号的条目（${decoded.id}）：${step.title}"
                        return@forEach
                    }
                    if (!seenStepIds.add(stepId)) {
                        warnings += "忽略重复步骤 ID（${decoded.id}）：$stepId"
                        return@forEach
                    }
                    val rawImage = step.imageAssetPath?.trim()?.takeIf(String::isNotEmpty)
                    val safeImage = if (rawImage == null) {
                        null
                    } else if (
                        VehicleLibraryValidator.isSafeRelativeAssetPath(rawImage, "images/", ".png") ||
                        VehicleLibraryValidator.isSafeRelativeAssetPath(rawImage, "images/", ".jpg") ||
                        VehicleLibraryValidator.isSafeRelativeAssetPath(rawImage, "images/", ".webp")
                    ) {
                        if (source.exists(rawImage)) rawImage else {
                            warnings += "步骤配图缺失（${decoded.id}/$stepId）：$rawImage"
                            null
                        }
                    } else {
                        warnings += "已忽略非法配图路径（${decoded.id}/$stepId）"
                        null
                    }
                    result += step.copy(
                        id = stepId,
                        title = VehicleLibraryValidator.sanitizeText(step.title),
                        menuPath = VehicleLibraryValidator.sanitizeText(step.menuPath),
                        preconditions = VehicleLibraryValidator.sanitizeText(step.preconditions),
                        action = VehicleLibraryValidator.sanitizeText(step.action),
                        expectedResult = VehicleLibraryValidator.sanitizeText(step.expectedResult),
                        onFailure = VehicleLibraryValidator.sanitizeText(step.onFailure),
                        stopConditions = VehicleLibraryValidator.sanitizeText(step.stopConditions),
                        sourceRef = VehicleLibraryValidator.sanitizeText(step.sourceRef),
                        authorizationNote = step.authorizationNote?.let(VehicleLibraryValidator::sanitizeText),
                        branchLabel = step.branchLabel?.let(VehicleLibraryValidator::sanitizeText),
                        imageAssetPath = safeImage,
                    )
                }
                return result
            }

            val sanitizedSteps = sanitizeStepList(decoded.quickSteps)
            val sanitizedWireless = decoded.wirelessGuide?.let { wg ->
                wg.copy(
                    pairingPortNote = VehicleLibraryValidator.sanitizeText(wg.pairingPortNote),
                    connectPortNote = VehicleLibraryValidator.sanitizeText(wg.connectPortNote),
                    note = VehicleLibraryValidator.sanitizeText(wg.note),
                    steps = sanitizeStepList(wg.steps.map { it.copy(isWireless = true) }),
                )
            }
            val sanitizedRecovery = decoded.recoveryGuide?.let { rg ->
                rg.copy(
                    steps = rg.steps.map(VehicleLibraryValidator::sanitizeText).filter(String::isNotEmpty),
                    verificationNote = VehicleLibraryValidator.sanitizeText(rg.verificationNote),
                )
            }
            val sanitizedTroubleshoot = decoded.troubleshootItems.map { item ->
                item.copy(
                    title = VehicleLibraryValidator.sanitizeText(item.title),
                    symptom = VehicleLibraryValidator.sanitizeText(item.symptom),
                    firstChecks = item.firstChecks.map(VehicleLibraryValidator::sanitizeText).filter(String::isNotEmpty),
                    nextSteps = item.nextSteps.map(VehicleLibraryValidator::sanitizeText).filter(String::isNotEmpty),
                    stopConditions = VehicleLibraryValidator.sanitizeText(item.stopConditions),
                )
            }

            val allowedCommands = ReadOnlyCommandAllowlist.filterAllowed(decoded.readOnlyQueryCommands)
            if (allowedCommands.size < decoded.readOnlyQueryCommands.size) {
                warnings += "已过滤非白名单查询命令（${decoded.id}）"
            }

            val guidePath = decoded.guidePath?.trim()?.takeIf(String::isNotEmpty)
            val safeGuidePath = if (guidePath == null) {
                null
            } else if (VehicleLibraryValidator.isSafeRelativeAssetPath(guidePath, "guides/", ".md")) {
                val guideRaw = source.openText(guidePath)
                if (guideRaw.isNullOrBlank()) {
                    warnings += "技术文档缺失（${decoded.id}）：$guidePath"
                    guides[decoded.id] = VehicleGuideDocument()
                } else {
                    guides[decoded.id] = VehicleGuideParser.parse(guideRaw)
                }
                guidePath
            } else {
                warnings += "已忽略非法技术文档路径（${decoded.id}）：$guidePath"
                guides[decoded.id] = VehicleGuideDocument()
                null
            }

            // Backfill usbEvidence / wirelessEvidence if a legacy profile omitted them.
            val resolvedUsb = if (decoded.usbEvidence.summary.isBlank() && decoded.usbEvidence.status == CapabilityStatus.UNKNOWN) {
                val usbCap = decoded.capabilities.firstOrNull {
                    it.id.contains("usb", ignoreCase = true) && it.id.contains("adb", ignoreCase = true)
                }
                if (usbCap != null) {
                    ChannelEvidence(status = usbCap.status, summary = usbCap.source)
                } else {
                    decoded.usbEvidence
                }
            } else {
                decoded.usbEvidence
            }
            val resolvedWireless = if (decoded.wirelessEvidence.summary.isBlank() && decoded.wirelessEvidence.status == CapabilityStatus.UNKNOWN) {
                val wifiCap = decoded.capabilities.firstOrNull { it.id.contains("wireless", ignoreCase = true) }
                if (wifiCap != null) {
                    ChannelEvidence(status = wifiCap.status, summary = wifiCap.note ?: wifiCap.source)
                } else {
                    decoded.wirelessEvidence
                }
            } else {
                decoded.wirelessEvidence
            }

            val sanitizedProfile = decoded.copy(
                displayTitle = VehicleLibraryValidator.sanitizeText(decoded.displayTitle),
                applicableVersions = VehicleLibraryValidator.sanitizeText(decoded.applicableVersions),
                evidenceSummary = VehicleLibraryValidator.sanitizeText(decoded.evidenceSummary),
                missingGaps = decoded.missingGaps.map(VehicleLibraryValidator::sanitizeText).filter(String::isNotEmpty),
                usbEvidence = resolvedUsb.copy(summary = VehicleLibraryValidator.sanitizeText(resolvedUsb.summary)),
                wirelessEvidence = resolvedWireless.copy(summary = VehicleLibraryValidator.sanitizeText(resolvedWireless.summary)),
                guidePath = safeGuidePath,
                quickSteps = sanitizedSteps,
                recoveryGuide = sanitizedRecovery,
                wirelessGuide = sanitizedWireless,
                troubleshootItems = sanitizedTroubleshoot,
                readOnlyQueryCommands = allowedCommands,
                sources = sanitizedSources,
            )
            profiles += sanitizedProfile
        }

        return VehicleLibraryLoadResult(
            profiles = profiles,
            guides = guides,
            warnings = warnings,
        )
    }
}
