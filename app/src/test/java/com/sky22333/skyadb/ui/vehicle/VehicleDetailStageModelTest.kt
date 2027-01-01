package com.sky22333.skyadb.ui.vehicle

import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.model.AdbDevice
import com.sky22333.skyadb.model.AdbLinkKind
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.AppInfo
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.model.DeviceInfo
import com.sky22333.skyadb.model.FastbootDeviceSummary
import com.sky22333.skyadb.model.RebootMode
import com.sky22333.skyadb.model.RemoteFileEntry
import com.sky22333.skyadb.model.ShellCommandResult
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.VehicleReadState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import com.sky22333.skyadb.vehicle.library.AssetTextSource
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.CurrentSessionReadStatus
import com.sky22333.skyadb.vehicle.library.ProfileCompleteness
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalStore
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLoader
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import com.sky22333.skyadb.vehicle.library.VehicleLibraryStateCodec
import com.sky22333.skyadb.vehicle.library.VehicleQuickStep
import com.sky22333.skyadb.vehicle.library.VehicleStepProgress
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDetailStageModelTest {
    private class DirAssetTextSource(private val root: File) : AssetTextSource {
        override fun openText(relativePath: String): String? {
            val file = File(root, relativePath)
            return if (file.isFile) file.readText(Charsets.UTF_8) else null
        }

        override fun exists(relativePath: String): Boolean = File(root, relativePath).isFile
    }

    private fun loadAllBuiltInProfiles(): List<VehicleLibraryProfile> {
        val root = listOf(
            File("src/main/assets/vehicle_library"),
            File("app/src/main/assets/vehicle_library"),
        ).first { it.isDirectory }
        val loaded = VehicleLibraryLoader(DirAssetTextSource(root)).load()
        assertEquals(11, loaded.profiles.size)
        return loaded.profiles
    }

    private fun branchCombinations(profile: VehicleLibraryProfile): List<Map<String, String>> {
        val groups = profile.branchOptions.groupBy { it.groupId }
        if (groups.isEmpty()) return listOf(emptyMap())
        var combos = listOf(emptyMap<String, String>())
        groups.forEach { (groupId, options) ->
            combos = combos.flatMap { base ->
                options.map { opt -> base + (groupId to opt.branchId) }
            }
        }
        return combos
    }

    @Test
    fun allElevenBuiltInProfilesAndBranchesPreserveExactStepIdsOrderAndCounts() {
        val profiles = loadAllBuiltInProfiles()

        profiles.forEach { profile ->
            val combos = branchCombinations(profile)
            assertTrue("Expected at least 1 branch combination for ${profile.id}", combos.isNotEmpty())

            combos.forEach { branchSelection ->
                val progress = VehicleStepProgress(
                    contentVersion = profile.contentVersion,
                    selectedBranches = branchSelection,
                )
                val resolved = VehicleLibraryStateCodec.resolveStepProgress(progress, profile)
                val stages = VehicleDetailStageModel.buildStages(profile, resolved)

                // Invariant 1: Every visible step ID appears strictly once in exact original order.
                val flattenedIds = stages.flatMap { it.steps }.map { it.id }
                val expectedIds = resolved.visibleSteps.map { it.id }
                assertEquals("Step order/ID mismatch for ${profile.id} branches=$branchSelection", expectedIds, flattenedIds)
                assertEquals("Duplicate step IDs for ${profile.id}", flattenedIds.size, flattenedIds.toSet().size)

                // Invariant 2: No empty stages are ever emitted.
                assertTrue("Empty stage emitted for ${profile.id}", stages.all { it.steps.isNotEmpty() })

                // Invariant 3: Incomplete profiles (CA-0005/0007/0009/0011) only emit stages 1-2, never fake 3-4.
                if (profile.completeness == ProfileCompleteness.INCOMPLETE) {
                    assertEquals("Incomplete ${profile.id} should have 2 stages", 2, stages.size)
                    assertEquals(2, flattenedIds.size)
                    val banner = VehicleDetailStageModel.resolveAccessBanner(profile, resolved)
                    assertEquals(VehicleAccessEvidenceLevel.INCOMPLETE_DATA, banner.level)
                    assertFalse("${profile.id} must not claim connectable path", banner.hasConnectablePath)
                } else {
                    assertEquals("Actionable ${profile.id} should have 4 stages", 4, stages.size)
                    assertEquals(7, flattenedIds.size)
                }

                // Invariant 4: Header subtitle never exposes unconfirmed placeholders, profile IDs, or update dates.
                val subtitle = VehicleDetailStageModel.buildConfirmedSystemSubtitle(profile)
                assertFalse("Subtitle leaked profile ID for ${profile.id}: $subtitle", subtitle.contains(profile.id))
                if (profile.lastUpdated.isNotBlank()) {
                    assertFalse("Subtitle leaked date for ${profile.id}: $subtitle", subtitle.contains(profile.lastUpdated))
                }
                assertFalse("Subtitle leaked placeholder for ${profile.id}: $subtitle", subtitle.contains("待实车"))
                assertFalse("Subtitle leaked unconfirmed for ${profile.id}: $subtitle", subtitle.contains("未确认"))
            }
        }
    }

    @Test
    fun ca0001BranchesCa0002AndCa0010RestrictedHostEvidenceRulesAreHonest() {
        val profiles = loadAllBuiltInProfiles().associateBy { it.id }

        // CA-0001: dudu_installed = USB_VERIFIED; stock_authorized = community/authorized (not verified)
        val h6 = profiles.getValue("CA-0001")
        val h6Dudu = VehicleLibraryStateCodec.resolveStepProgress(
            VehicleStepProgress(contentVersion = h6.contentVersion, selectedBranches = mapOf("entry_path" to "dudu_installed")),
            h6,
        )
        assertEquals(VehicleAccessEvidenceLevel.USB_VERIFIED, VehicleDetailStageModel.resolveAccessBanner(h6, h6Dudu).level)
        assertTrue(VehicleDetailStageModel.deduplicatedFirmwareIdentifiers(h6).isEmpty())

        val h6Stock = VehicleLibraryStateCodec.resolveStepProgress(
            VehicleStepProgress(contentVersion = h6.contentVersion, selectedBranches = mapOf("entry_path" to "stock_authorized")),
            h6,
        )
        assertEquals(VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED, VehicleDetailStageModel.resolveAccessBanner(h6, h6Stock).level)

        // Checking step on dudu_installed does NOT count on stock_authorized!
        val h6CheckedDudu = VehicleLibraryStateCodec.toggleStepChecked(VehicleLibraryLocalState(), h6, "ca0001-step-3-dudu")
        val h6Switched = VehicleLibraryStateCodec.selectBranch(h6CheckedDudu, "CA-0001", "entry_path", "stock_authorized")
        val resolvedStock = VehicleLibraryStateCodec.resolveStepProgress(h6Switched.stepProgress["CA-0001"], h6)
        assertEquals(0, resolvedStock.visibleSteps.count { it.id in resolvedStock.activeCheckedIds })
        assertFalse("ca0001-step-3-stock" in resolvedStock.activeCheckedIds)

        // CA-0002: branchless complete guide, USB verified
        val x5 = profiles.getValue("CA-0002")
        val x5Resolved = VehicleLibraryStateCodec.resolveStepProgress(null, x5)
        assertEquals(VehicleAccessEvidenceLevel.USB_VERIFIED, VehicleDetailStageModel.resolveAccessBanner(x5, x5Resolved).level)
        assertEquals(4, VehicleDetailStageModel.buildStages(x5, x5Resolved).size)

        // CA-0010: adayo_100a = community reported; aptiv_403a = restricted & not USB connectable
        val h6Gen3 = profiles.getValue("CA-0010")
        val adayoResolved = VehicleLibraryStateCodec.resolveStepProgress(
            VehicleStepProgress(contentVersion = h6Gen3.contentVersion, selectedBranches = mapOf("vendor_unit" to "adayo_100a")),
            h6Gen3,
        )
        val adayoBanner = VehicleDetailStageModel.resolveAccessBanner(h6Gen3, adayoResolved)
        assertEquals(VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED, adayoBanner.level)
        assertFalse(adayoBanner.isRestrictedPath)
        assertTrue(adayoBanner.hasConnectablePath)

        val aptivResolved = VehicleLibraryStateCodec.resolveStepProgress(
            VehicleStepProgress(contentVersion = h6Gen3.contentVersion, selectedBranches = mapOf("vendor_unit" to "aptiv_403a")),
            h6Gen3,
        )
        val aptivBanner = VehicleDetailStageModel.resolveAccessBanner(h6Gen3, aptivResolved)
        assertEquals(VehicleAccessEvidenceLevel.BRANCH_RESTRICTED, aptivBanner.level)
        assertTrue(aptivBanner.isRestrictedPath)
        assertFalse("Aptiv 403A must not claim standard USB connect path", aptivBanner.hasConnectablePath)
        assertNotNull(VehicleDetailStageModel.activeRestrictedBranchReason(h6Gen3, aptivResolved))

        // Unified step applicability: on Aptiv 403A, shared USB prep & connect/auth/verify steps are RESTRICTED_REFERENCE_ONLY;
        // on Adayo 100A, all 7 steps are APPLICABLE.
        val aptivStages = VehicleDetailStageModel.buildStages(h6Gen3, aptivResolved)
        aptivStages.forEach { stage ->
            stage.steps.forEach { step ->
                val applicability = VehicleDetailStageModel.resolveStepApplicability(h6Gen3, aptivResolved, stage, step)
                val expected = when (stage.kind) {
                    VehicleGuideStageKind.PREPARE_GEAR,
                    VehicleGuideStageKind.CONNECT_AND_VERIFY -> VehicleStepApplicability.RESTRICTED_REFERENCE_ONLY
                    else -> VehicleStepApplicability.APPLICABLE
                }
                assertEquals("Unexpected Aptiv applicability for ${step.id}", expected, applicability)
            }
        }
        val adayoStages = VehicleDetailStageModel.buildStages(h6Gen3, adayoResolved)
        adayoStages.forEach { stage ->
            stage.steps.forEach { step ->
                assertEquals(
                    "All Adayo 100A steps must be APPLICABLE (${step.id})",
                    VehicleStepApplicability.APPLICABLE,
                    VehicleDetailStageModel.resolveStepApplicability(h6Gen3, adayoResolved, stage, step),
                )
            }
        }
    }

    @Test
    fun conciseVerifySummaryAndActorDeduplicationWorkAcrossAllElevenProfiles() {
        val profiles = loadAllBuiltInProfiles()
        val summaries = mutableSetOf<String>()

        profiles.forEach { profile ->
            val resolved = VehicleLibraryStateCodec.resolveStepProgress(null, profile)
            val step1 = resolved.visibleSteps.first()
            val summary = VehicleDetailStageModel.buildConciseVerifySummary(profile, step1)
            assertTrue("Summary must be non-blank for ${profile.id}", summary.isNotBlank())
            assertFalse(
                "Summary must not repeat full displayTitle for ${profile.id}: $summary",
                summary.contains(profile.displayTitle),
            )
            summaries += summary

            val stop = VehicleDetailStageModel.buildConciseVerifyStopWarning(step1)
            assertTrue("Stop warning must be non-blank for ${profile.id}", stop.isNotBlank())

            // Every step across all 11 profiles must never produce duplicated actor prefix like "车机 · 车机"
            profile.quickSteps.forEach { step ->
                val loc = VehicleDetailStageModel.formatStepLocation("车机", step.menuPath)
                assertFalse("Duplicate actor prefix in ${profile.id}/${step.id}: $loc", loc.contains("车机 · 车机"))
            }
        }

        // Every one of the 11 built-in profiles must produce a distinct, profile-specific summary (never hardcoded!).
        assertEquals("All 11 profiles must produce distinct profile-driven summaries", 11, summaries.size)

        // Verify CA-0001 concise summary and safety stop contain expected essentials
        val ca0001 = profiles.first { it.id == "CA-0001" }
        val ca0001Step1 = ca0001.quickSteps.first()
        val ca0001Summary = VehicleDetailStageModel.buildConciseVerifySummary(ca0001, ca0001Step1)
        assertTrue(ca0001Summary.contains("设置 → 系统信息"))
        assertTrue(ca0001Summary.contains("Android 8.1.0"))
        assertTrue(ca0001Summary.contains("第三代 H6"))
        assertTrue(ca0001Summary.contains("不适用"))
        val ca0001Stop = VehicleDetailStageModel.buildConciseVerifyStopWarning(ca0001Step1)
        assertTrue(ca0001Stop.contains("停车"))
        assertTrue(ca0001Stop.contains("授权"))
        assertTrue(ca0001Stop.contains("告警"))
        assertTrue(ca0001Stop.contains("版本不符"))

        // Verify CA-0003 preserves full applicableVersions range (>= 2.0.0, < 2.0.5) & ADB switch precondition
        // instead of truncating down to a single "银河 OS 2.0.0" version.
        val ca0003 = profiles.first { it.id == "CA-0003" }
        val ca0003Step1 = ca0003.quickSteps.first()
        val ca0003Summary = VehicleDetailStageModel.buildConciseVerifySummary(ca0003, ca0003Step1)
        assertTrue("CA-0003 summary must keep 2.0.0 lower bound: $ca0003Summary", ca0003Summary.contains("银河 OS 2.0.0 及以上"))
        assertTrue("CA-0003 summary must keep 2.0.5 upper bound: $ca0003Summary", ca0003Summary.contains("2.0.5 以下"))
        assertTrue("CA-0003 summary must keep ADB switch precondition: $ca0003Summary", ca0003Summary.contains("保留 ADB 开关"))
        assertFalse(
            "CA-0003 summary must not collapse range into single '核对 银河 OS 2.0.0。': $ca0003Summary",
            ca0003Summary.contains("核对 银河 OS 2.0.0。"),
        )

        // Verify localized scaffolding adapts cleanly for EN & zh-TW while preserving verbatim archive text
        val englishCopy = VehicleVerifySummaryCopy(
            fallbackOs = "head-unit OS",
            checkIncompleteFormat = "verify model year & %1\$s version",
            checkBranchSuffixFormat = "check version suffix to distinguish %1\$s",
            checkTargetFormat = "verify %1\$s",
            checkGeneric = "verify applicable version & trim",
            sentenceWithMenuFormat = "At %1\$s, %2\$s.",
            sentencePlainFormat = "%1\$s.",
            exclusionNotApplicableFormat = "Not applicable to %1\$s.",
            exclusionIncompletePrefixFormat = "Incomplete data: %1\$s",
            exclusionIncompleteDefault = "Incomplete data: no verified compliant access path yet.",
            exclusionAdbModeRequired = "Requires engineering mode to retain \"ADB Mode\".",
            thisModelLabel = "this model",
            stopDefault = "Park safely with owner authorization; stop immediately on warnings or version mismatch.",
            stopWithParkingPrefixFormat = "Park safely with owner authorization; %1\$s",
        )
        val enCa0001 = VehicleDetailStageModel.buildConciseVerifySummary(ca0001, ca0001Step1, englishCopy)
        assertTrue("EN summary must use English prompt chrome: $enCa0001", enCa0001.startsWith("At ") && enCa0001.contains("verify Android 8.1.0."))
        assertTrue("EN summary must use English exclusion chrome: $enCa0001", enCa0001.contains("Not applicable to "))
        assertFalse("EN summary must not inject Simplified Chinese '核对': $enCa0001", enCa0001.contains("核对"))

        val enCa0003 = VehicleDetailStageModel.buildConciseVerifySummary(ca0003, ca0003Step1, englishCopy)
        assertTrue("EN CA-0003 must keep verbatim range & switch condition: $enCa0003", enCa0003.contains("银河 OS 2.0.0 及以上、2.0.5 以下且工程模式保留 ADB 开关"))
        assertFalse("EN CA-0003 must not inject Simplified Chinese '核对': $enCa0003", enCa0003.contains("核对"))

        val tradCopy = VehicleVerifySummaryCopy(
            fallbackOs = "車機系統",
            checkIncompleteFormat = "核對年款與 %1\$s 版本",
            checkBranchSuffixFormat = "核對主版本尾號區分 %1\$s",
            checkTargetFormat = "核對 %1\$s",
            checkGeneric = "核對適用版本與配置",
            sentenceWithMenuFormat = "在%1\$s%2\$s。",
            sentencePlainFormat = "%1\$s。",
            exclusionNotApplicableFormat = "%1\$s不適用。",
            exclusionIncompletePrefixFormat = "資料不完整，%1\$s",
            exclusionIncompleteDefault = "資料不完整，暫無已核實合規接入入口。",
            exclusionAdbModeRequired = "須實車工程模式保留「ADB 模式」。",
            thisModelLabel = "本車型",
            stopDefault = "須停車並獲車主授權；存在告警或版本不符時立即停止。",
            stopWithParkingPrefixFormat = "須停車並獲車主授權；%1\$s",
        )
        val twCa0001 = VehicleDetailStageModel.buildConciseVerifySummary(ca0001, ca0001Step1, tradCopy)
        assertTrue("zh-TW summary must use Traditional Chinese chrome: $twCa0001", twCa0001.contains("核對 Android 8.1.0") && twCa0001.contains("不適用。"))
        val twCa0001Stop = VehicleDetailStageModel.buildConciseVerifyStopWarning(ca0001Step1, tradCopy)
        assertTrue("zh-TW stop prefix must use Traditional Chinese: $twCa0001Stop", twCa0001Stop.startsWith("須停車並獲車主授權；"))
    }

    @Test
    fun syntheticEmptyUnknownNumberingReviewPriorityAllCheckedAndCheckAdvanceWork() {
        // 1. Empty guide profile -> empty stages, no 0/0 completion, not connectable
        val emptyProfile = VehicleLibraryProfile(
            id = "CA-TEST-EMPTY",
            displayTitle = "Test Empty Vehicle",
            quickSteps = emptyList(),
        )
        val emptyResolved = VehicleLibraryStateCodec.resolveStepProgress(null, emptyProfile)
        assertTrue(VehicleDetailStageModel.buildStages(emptyProfile, emptyResolved).isEmpty())
        assertFalse(VehicleDetailStageModel.resolveAccessBanner(emptyProfile, emptyResolved).hasConnectablePath)

        // 2. Non-standard step numbering falls back safely to RAW_STEP in exact order
        val oddProfile = VehicleLibraryProfile(
            id = "CA-TEST-ODD",
            displayTitle = "Test Non-standard Vehicle",
            quickSteps = listOf(
                VehicleQuickStep(id = "odd-a", stepNumber = 10, title = "Alpha"),
                VehicleQuickStep(id = "odd-b", stepNumber = 20, title = "Beta"),
            ),
        )
        val oddResolved = VehicleLibraryStateCodec.resolveStepProgress(null, oddProfile)
        val oddStages = VehicleDetailStageModel.buildStages(oddProfile, oddResolved)
        assertEquals(2, oddStages.size)
        assertTrue(oddStages.all { it.kind == VehicleGuideStageKind.RAW_STEP })
        assertEquals(listOf("odd-a", "odd-b"), oddStages.flatMap { it.steps }.map { it.id })

        // 3. Focus priority: valid return anchor > reviewNeeded > first unchecked > allChecked
        val h6 = loadAllBuiltInProfiles().first { it.id == "CA-0001" }
        val reviewProgress = VehicleStepProgress(
            contentVersion = "old-version",
            checkedStepIds = setOf("ca0001-step-1", "ca0001-step-2-host"),
            stepVersions = mapOf("ca0001-step-1" to "1", "ca0001-step-2-host" to "1"),
        )
        val reviewResolved = VehicleLibraryStateCodec.resolveStepProgress(reviewProgress, h6)
        val stages = VehicleDetailStageModel.buildStages(h6, reviewResolved)

        val anchorFocus = VehicleDetailStageModel.resolveFocusTarget(h6, stages, reviewResolved, "ca0001-step-5-connect")
        assertEquals("connect_and_verify", anchorFocus.stageKey)
        assertEquals("ca0001-step-5-connect", anchorFocus.stepId)

        val invalidAnchorFocus = VehicleDetailStageModel.resolveFocusTarget(h6, stages, reviewResolved, "ca0001-step-3-stock")
        assertEquals("verify_version", invalidAnchorFocus.stageKey)
        assertEquals("ca0001-step-1", invalidAnchorFocus.stepId)

        // All checked -> allChecked = true, stage 1 reviewable
        val allVisibleIds = reviewResolved.visibleSteps.mapTo(mutableSetOf()) { it.id }
        val allCheckedResolved = VehicleLibraryStateCodec.resolveStepProgress(
            VehicleStepProgress(
                contentVersion = h6.contentVersion,
                checkedStepIds = allVisibleIds,
                stepVersions = reviewResolved.visibleSteps.associate { it.id to it.stepContentVersion },
            ),
            h6,
        )
        val allCheckedFocus = VehicleDetailStageModel.resolveFocusTarget(h6, stages, allCheckedResolved, null)
        assertTrue(allCheckedFocus.allChecked)
        assertEquals("verify_version", allCheckedFocus.stageKey)

        // Checking advances to next unchecked; unchecking stays on current step
        val afterCheck = VehicleDetailStageModel.resolveTargetAfterCheck(
            stages = stages,
            visibleSteps = reviewResolved.visibleSteps,
            checkedIdsAfterToggle = setOf("ca0001-step-1"),
            toggledStepId = "ca0001-step-1",
            becameChecked = true,
        )
        assertEquals("prepare_gear", afterCheck.stageKey)
        assertEquals("ca0001-step-2-host", afterCheck.stepId)

        val afterUncheck = VehicleDetailStageModel.resolveTargetAfterCheck(
            stages = stages,
            visibleSteps = reviewResolved.visibleSteps,
            checkedIdsAfterToggle = emptySet(),
            toggledStepId = "ca0001-step-1",
            becameChecked = false,
        )
        assertEquals("verify_version", afterUncheck.stageKey)
        assertEquals("ca0001-step-1", afterUncheck.stepId)
    }

    @Test
    fun passiveViewingTriggersZeroAdbCallsAndFastbootIsNotAdbReady() = runBlocking {
        val activeCalls = AtomicInteger(0)
        val recentDevicesFlow = MutableStateFlow<List<AdbDevice>>(emptyList())
        val sessionIdFlow = MutableStateFlow<Long?>(null)
        var currentSessionKind = AdbSessionKind.None

        val fakeAdb = object : AdbRepository {
            override val recentDevices: Flow<List<AdbDevice>> = recentDevicesFlow
            override val selectedDeviceInfo: Flow<DeviceInfo> = MutableStateFlow(
                DeviceInfo(
                    brand = "",
                    manufacturer = "",
                    model = "",
                    device = "",
                    androidVersion = "",
                    sdk = "",
                    abi = "",
                    buildId = "",
                    securityPatch = "",
                    resolution = "",
                    battery = "",
                ),
            )
            override val vehicleSessionId: StateFlow<Long?> = sessionIdFlow.asStateFlow()
            override val currentVehicleSnapshot: StateFlow<VehicleSnapshot?> = MutableStateFlow(null)
            override val currentVehicleReadState: StateFlow<VehicleReadState> = MutableStateFlow(VehicleReadState())
            override suspend fun readVehicle(sessionId: Long): VehicleSnapshot {
                activeCalls.incrementAndGet()
                return VehicleSnapshot(sessionId = sessionId)
            }
            override suspend fun connect(host: String, port: Int): AdbOperationResult<String> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun connectUsbOtg(deviceName: String): AdbOperationResult<String> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun runFastbootCommand(command: String): AdbOperationResult<String> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun reboot(mode: RebootMode, deviceId: String): AdbOperationResult<String> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun fastbootSummary(): AdbOperationResult<FastbootDeviceSummary> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun pair(host: String, port: Int, pairingCode: String): AdbOperationResult<Unit> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun refreshDeviceInfo(): AdbOperationResult<DeviceInfo> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun runShell(command: String, timeoutMillis: Long?): AdbOperationResult<ShellCommandResult> {
                activeCalls.incrementAndGet()
                return AdbOperationResult.Failure("unused", "")
            }
            override suspend fun install(apkFile: File, onProgress: ((Long, Long) -> Unit)?) = AdbOperationResult.Failure("unused", "")
            override suspend fun listPackages() = AdbOperationResult.Failure("unused", "")
            override suspend fun launchApp(packageName: String) = AdbOperationResult.Failure("unused", "")
            override suspend fun forceStopApp(packageName: String) = AdbOperationResult.Failure("unused", "")
            override suspend fun setAppEnabled(packageName: String, enabled: Boolean) = AdbOperationResult.Failure("unused", "")
            override suspend fun exportAppApk(packageName: String, localFile: File) = AdbOperationResult.Failure("unused", "")
            override suspend fun uninstall(packageName: String) = AdbOperationResult.Failure("unused", "")
            override suspend fun listFiles(remotePath: String) = AdbOperationResult.Failure("unused", "")
            override suspend fun makeDirectory(remotePath: String) = AdbOperationResult.Failure("unused", "")
            override suspend fun deleteFile(remotePath: String, isDirectory: Boolean) = AdbOperationResult.Failure("unused", "")
            override suspend fun renameFile(remotePath: String, newName: String) = AdbOperationResult.Failure("unused", "")
            override suspend fun push(localFile: File, remotePath: String, onProgress: ((Long, Long) -> Unit)?) = AdbOperationResult.Failure("unused", "")
            override suspend fun pull(remotePath: String, localFile: File) = AdbOperationResult.Failure("unused", "")
            override suspend fun captureScreenshot(localFile: File) = AdbOperationResult.Failure("unused", "")
            override suspend fun disconnect() = Unit
            override suspend fun disconnectUsbIfActive(deviceName: String) = false
            override fun sessionKind(): AdbSessionKind = currentSessionKind
            override fun isActiveUsbDevice(deviceName: String) = false
        }

        val localStore = object : VehicleLibraryLocalStore {
            private val flow = MutableStateFlow(VehicleLibraryLocalState())
            override val state: Flow<VehicleLibraryLocalState> = flow.asStateFlow()
            override suspend fun toggleFavorite(profileId: String) {
                flow.value = VehicleLibraryStateCodec.toggleFavorite(flow.value, profileId)
            }
            override suspend fun recordView(profileId: String, nowMillis: Long) = Unit
            override suspend fun toggleStepChecked(profile: VehicleLibraryProfile, stepId: String) {
                flow.value = VehicleLibraryStateCodec.toggleStepChecked(flow.value, profile, stepId)
            }
            override suspend fun selectBranch(profileId: String, groupId: String, branchId: String) {
                flow.value = VehicleLibraryStateCodec.selectBranch(flow.value, profileId, groupId, branchId)
            }
            override suspend fun acknowledgeStepsReviewed(profile: VehicleLibraryProfile) = Unit
            override suspend fun resetStepChecks(profile: VehicleLibraryProfile) = Unit
            override suspend fun addFieldRecord(profileId: String, capabilityName: String, status: CapabilityStatus, toolVersion: String, note: String, nowMillis: Long) = Unit
            override suspend fun deleteFieldRecord(recordId: String) = Unit
        }

        val root = listOf(
            File("src/main/assets/vehicle_library"),
            File("app/src/main/assets/vehicle_library"),
        ).first { it.isDirectory }
        val repo = VehicleLibraryRepository(VehicleLibraryLoader(DirAssetTextSource(root)), localStore)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = VehicleLibraryViewModel(repo, fakeAdb, workScopeOverride = scope)
            withTimeout(2_000) { vm.uiState.first { !it.loading } }

            // Browse, switch tabs, switch branches, toggle favorite, check step -> ZERO ADB calls.
            assertTrue(vm.selectProfile("CA-0001"))
            assertFalse("Missing profile returns false", vm.selectProfile("CA-9999"))
            vm.onDetailTabSelected(1)
            vm.onDetailTabSelected(2)
            vm.onDetailTabSelected(3)
            vm.onDetailTabSelected(0)
            vm.toggleFavorite("CA-0001")
            vm.selectBranch("CA-0001", "entry_path", "stock_authorized")
            vm.toggleStepChecked(vm.uiState.value.selectedProfile!!, "ca0001-step-1")
            assertEquals("Passive browsing must never trigger ADB calls", 0, activeCalls.get())

            // Simulate USB Fastboot connection -> must expose UsbFastboot and NOT report ADB ready.
            currentSessionKind = AdbSessionKind.UsbFastboot
            sessionIdFlow.value = 55L
            recentDevicesFlow.value = listOf(
                AdbDevice(
                    id = "fastboot:usb1",
                    name = "g6sa fastboot",
                    host = "fastboot",
                    port = 0,
                    connectionState = ConnectionState.Connected,
                    linkKind = AdbLinkKind.UsbOtg,
                ),
            )
            val fbState = withTimeout(2_000) {
                vm.uiState.first { it.sessionKind == AdbSessionKind.UsbFastboot }
            }
            assertEquals(CurrentSessionReadStatus.Disconnected, fbState.sessionReadStatus)
            assertEquals(0, activeCalls.get())
        } finally {
            scope.cancel()
        }
    }
}
