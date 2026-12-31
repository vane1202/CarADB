package com.sky22333.skyadb.ui.vehicle.center

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.command.CommandRegistry
import com.sky22333.skyadb.command.CommandRisk
import com.sky22333.skyadb.command.OperationJournalEntry
import com.sky22333.skyadb.command.VerificationStatus
import com.sky22333.skyadb.diagnostics.LogCategory
import com.sky22333.skyadb.diagnostics.LogLevel
import com.sky22333.skyadb.diagnostics.StructuredLogEntry
import com.sky22333.skyadb.diagnostics.StructuredLogStore
import com.sky22333.skyadb.model.AdbOperationResult
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.repository.AdbRepository
import com.sky22333.skyadb.vehicle.center.AnimationScaleSnapshot
import com.sky22333.skyadb.vehicle.center.AnimationTransactionEngine
import com.sky22333.skyadb.vehicle.center.ClassifiedVehicleApp
import com.sky22333.skyadb.vehicle.center.HardwareExtendedProber
import com.sky22333.skyadb.vehicle.center.LargeFileEntry
import com.sky22333.skyadb.vehicle.center.PolicyControlEngine
import com.sky22333.skyadb.vehicle.center.PolicyControlSnapshot
import com.sky22333.skyadb.vehicle.center.PolicyVerificationResult
import com.sky22333.skyadb.vehicle.center.PolicyWritePreview
import com.sky22333.skyadb.vehicle.center.VehicleAppFilter
import com.sky22333.skyadb.vehicle.center.VehicleAppProtection
import com.sky22333.skyadb.vehicle.center.VehicleCenterProber
import com.sky22333.skyadb.vehicle.center.VehicleCenterSnapshot
import com.sky22333.skyadb.vehicle.library.VehicleLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VehicleCenterUiState(
    val connected: Boolean = false,
    val deviceName: String = "",
    val sessionId: String? = null,
    val loading: Boolean = false,
    val writing: Boolean = false,
    val snapshot: VehicleCenterSnapshot? = null,
    val selectedTab: Int = 0,
    val appFilter: VehicleAppFilter = VehicleAppFilter.ALL,
    val appQuery: String = "",
    val controlledWriteMode: Boolean = false,
    val parkedConfirmed: Boolean = false,
    val activeFullscreenPackages: Set<String> = emptySet(),
    val selectedFullscreenPackages: Set<String> = emptySet(),
    val largeFiles: List<LargeFileEntry> = emptyList(),
    val scanningLargeFiles: Boolean = false,
    val policyPreview: PolicyWritePreview? = null,
    val policyBackupSnapshot: PolicyControlSnapshot? = null,
    val appliedPolicyOriginal: PolicyControlSnapshot? = null,
    val appliedPolicyExpectedRaw: String? = null,
    val policyVerification: PolicyVerificationResult? = null,
    val policyRestored: Boolean = false,
    val savedAnimationOriginal: AnimationScaleSnapshot? = null,
    val journal: List<OperationJournalEntry> = emptyList(),
    val actionMessage: String? = null,
    val errorMessage: String? = null,
) {
    val filteredApps: List<ClassifiedVehicleApp>
        get() {
            val apps = snapshot?.classifiedApps.orEmpty()
            val byFilter = when (appFilter) {
                VehicleAppFilter.ALL -> apps
                VehicleAppFilter.PROTECTED_CORE -> apps.filter { it.protection == VehicleAppProtection.PROTECTED_CORE }
                VehicleAppFilter.KNOWN_OPTIONAL -> apps.filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
                VehicleAppFilter.UNKNOWN_PROTECTED -> apps.filter { it.protection == VehicleAppProtection.UNKNOWN_PROTECTED }
            }
            val q = appQuery.trim().lowercase()
            if (q.isEmpty()) return byFilter
            return byFilter.filter {
                q in it.packageName.lowercase() ||
                    q in it.labelLower() ||
                    q in it.purposeLabel.lowercase()
            }
        }
}

private fun ClassifiedVehicleApp.labelLower(): String = appName.lowercase()

class VehicleCenterViewModel(
    private val adbRepository: AdbRepository = AppServices.adbRepository,
    private val libraryRepository: VehicleLibraryRepository = AppServices.vehicleLibraryRepository,
    private val prober: VehicleCenterProber = VehicleCenterProber(adbRepository),
    private val hardwareProber: HardwareExtendedProber = HardwareExtendedProber(adbRepository),
) : ViewModel() {
    private val state = MutableStateFlow(VehicleCenterUiState())
    val uiState: StateFlow<VehicleCenterUiState> = state.asStateFlow()

    private var probeJob: Job? = null

    init {
        viewModelScope.launch {
            adbRepository.recentDevices.collect { devices ->
                val connected = devices.firstOrNull { it.connectionState == ConnectionState.Connected }
                val prevSession = state.value.sessionId
                val nextSession = connected?.id
                if (connected == null) {
                    probeJob?.cancel()
                    state.value = VehicleCenterUiState()
                } else if (nextSession != prevSession || !state.value.connected) {
                    probeJob?.cancel()
                    state.value = VehicleCenterUiState(
                        connected = true,
                        deviceName = connected.name,
                        sessionId = nextSession,
                    )
                    refresh()
                }
            }
        }
    }

    fun selectTab(index: Int) {
        state.value = state.value.copy(selectedTab = index)
    }

    fun setAppFilter(filter: VehicleAppFilter) {
        state.value = state.value.copy(appFilter = filter)
    }

    fun setAppQuery(query: String) {
        state.value = state.value.copy(appQuery = query)
    }

    fun toggleControlledWriteMode() {
        val next = !state.value.controlledWriteMode
        state.value = state.value.copy(
            controlledWriteMode = next,
            parkedConfirmed = if (!next) false else state.value.parkedConfirmed,
            policyPreview = null,
        )
    }

    fun toggleParkedConfirmed() {
        if (!state.value.controlledWriteMode) return
        state.value = state.value.copy(parkedConfirmed = !state.value.parkedConfirmed)
    }

    fun toggleFullscreenPackage(packageName: String) {
        val current = state.value.selectedFullscreenPackages
        val next = if (packageName in current) current - packageName else current + packageName
        state.value = state.value.copy(selectedFullscreenPackages = next)
    }

    fun setFullscreenPackage(packageName: String, enabled: Boolean) {
        val current = state.value.selectedFullscreenPackages
        val next = if (enabled) current + packageName else current - packageName
        state.value = state.value.copy(selectedFullscreenPackages = next)
    }

    fun previewBatchNavigationPolicy() {
        val snap = state.value.snapshot ?: return
        val protections = snap.classifiedApps.associate { it.packageName to it.protection }
        val operable = snap.classifiedApps
            .filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
            .map { it.packageName }
            .toSet()
        val preview = PolicyControlEngine.previewTargetNavigationPackages(
            snapshot = snap.policySnapshot,
            selectedOperablePackages = state.value.selectedFullscreenPackages,
            operablePackages = operable,
            appProtections = protections,
        )
        state.value = state.value.copy(
            policyPreview = preview,
            errorMessage = if (!preview.canApply) preview.blockReason else null,
        )
    }

    fun backupCurrentPolicy() {
        val policySnap = state.value.snapshot?.policySnapshot ?: return
        val now = System.currentTimeMillis()
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "policy-backup-$now",
                sessionId = state.value.sessionId ?: "local",
                vehicleProfile = policySnap.deviceKey,
                category = LogCategory.POLICY,
                level = LogLevel.INFO,
                operation = "POLICY_BACKUP",
                startedAtMillis = now,
                endedAtMillis = now,
                durationMs = 0L,
                status = "SUCCESS",
                reason = "keyPresence=${policySnap.keyPresence.name}",
                clientVersion = BuildConfig.VERSION_NAME,
            ),
        )
        state.value = state.value.copy(
            policyBackupSnapshot = policySnap,
            actionMessage = "已备份当前 policy_control 快照（${policySnap.rawValue ?: "未设置"}）。",
            errorMessage = null,
        )
    }

    fun scanLargeFiles() {
        if (!state.value.connected || state.value.scanningLargeFiles) return
        viewModelScope.launch {
            state.value = state.value.copy(scanningLargeFiles = true)
            val files = hardwareProber.scanLargeFilesOnDemand()
            state.value = state.value.copy(
                scanningLargeFiles = false,
                largeFiles = files,
                actionMessage = if (files.isEmpty()) "未在 /sdcard 发现 >50MB 大文件" else "扫描到 ${files.size} 个 >50MB 文件",
            )
        }
    }

    fun previewNavigationPolicy(app: ClassifiedVehicleApp) {
        val snapshot = state.value.snapshot?.policySnapshot ?: return
        val preview = PolicyControlEngine.previewAddNavigationPackage(
            snapshot = snapshot,
            packageName = app.packageName,
            protection = app.protection,
        )
        state.value = state.value.copy(
            policyPreview = preview,
            selectedTab = 0,
            errorMessage = if (!preview.canApply) preview.blockReason else null,
        )
    }

    fun dismissPolicyPreview() {
        state.value = state.value.copy(policyPreview = null)
    }

    fun applyPreviewedPolicy() {
        val currentState = state.value
        if (currentState.writing) return
        val snap = currentState.snapshot ?: return
        val preview = currentState.policyPreview ?: return
        val sessionId = currentState.sessionId ?: return
        val targetValue = preview.afterRaw ?: return
        if (!currentState.controlledWriteMode || !currentState.parkedConfirmed || !preview.canApply) return

        state.value = currentState.copy(writing = true)
        viewModelScope.launch {
            try {
            val startedAt = System.currentTimeMillis()
            val startNanos = System.nanoTime()
            // Re-read live policy_control before writing to prevent overwriting external modifications.
            val liveRaw = readShell("settings get global policy_control")?.trim()
            val liveList = readShell("settings list global")
            val livePresence = PolicyControlEngine.hasPolicyControlKey(liveList)
            if (liveRaw != snap.policySnapshot.rawValue) {
                StructuredLogStore.record(
                    StructuredLogEntry(
                        id = "policy-write-$startedAt",
                        sessionId = sessionId,
                        vehicleProfile = snap.policySnapshot.deviceKey,
                        category = LogCategory.POLICY,
                        level = LogLevel.WARN,
                        operation = "POLICY_WRITE",
                        startedAtMillis = startedAt,
                        endedAtMillis = System.currentTimeMillis(),
                        durationMs = (System.nanoTime() - startNanos) / 1_000_000,
                        status = "ABORTED_CONFLICT",
                        reason = "external policy_control modification detected before write",
                        clientVersion = BuildConfig.VERSION_NAME,
                    ),
                )
                state.value = state.value.copy(
                    policyPreview = null,
                    errorMessage = "检测到预览期间 policy_control 已被外部修改，已中止写入，请刷新后重新预览。",
                )
                return@launch
            }

            val writeRes = adbRepository.runShell("settings put global policy_control $targetValue", timeoutMillis = 4_000)
            val exitCode = (writeRes as? AdbOperationResult.Success)?.data?.exitCode
            val writeOk = writeRes is AdbOperationResult.Success && exitCode == 0
            val readback = if (writeOk) readShell("settings get global policy_control")?.trim() else null
            val readbackMatched = writeOk && readback == targetValue
            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000
            val endedAt = System.currentTimeMillis()

            StructuredLogStore.record(
                StructuredLogEntry(
                    id = "policy-write-$startedAt",
                    sessionId = sessionId,
                    vehicleProfile = snap.policySnapshot.deviceKey,
                    category = LogCategory.POLICY,
                    level = if (writeOk) LogLevel.INFO else LogLevel.ERROR,
                    operation = "POLICY_WRITE",
                    startedAtMillis = startedAt,
                    endedAtMillis = endedAt,
                    durationMs = elapsedMs,
                    status = if (writeOk) "SUCCESS" else "FAILED",
                    reason = "cmd=DISP-06, exit=$exitCode, keyPresence=${livePresence.name}",
                    clientVersion = BuildConfig.VERSION_NAME,
                ),
            )
            StructuredLogStore.record(
                StructuredLogEntry(
                    id = "policy-readback-$endedAt",
                    sessionId = sessionId,
                    vehicleProfile = snap.policySnapshot.deviceKey,
                    category = LogCategory.POLICY,
                    level = if (readbackMatched) LogLevel.INFO else LogLevel.ERROR,
                    operation = "POLICY_READBACK",
                    startedAtMillis = startedAt,
                    endedAtMillis = endedAt,
                    durationMs = elapsedMs,
                    status = if (readbackMatched) "MATCHED" else "MISMATCH",
                    reason = "writeOk=$writeOk, readbackMatched=$readbackMatched",
                    clientVersion = BuildConfig.VERSION_NAME,
                ),
            )

            val verification = PolicyVerificationResult(
                writeSuccess = writeOk,
                readbackMatched = readbackMatched,
                windowChanged = null,
                visualConfirmed = false,
                exitRestored = false,
                rebootPersisted = null,
                summary = if (readbackMatched) {
                    "命令写入与值回读均一致；窗口变化与视觉无遮挡仍需停车打开目标应用后人工确认。"
                } else {
                    "写入未生效或回读不一致（exit=$exitCode, readback=$readback）。"
                },
            )

            appendJournal(
                OperationJournalEntry(
                    id = "disp-${System.currentTimeMillis()}",
                    timestampMillis = System.currentTimeMillis(),
                    commandId = "DISP-06",
                    risk = CommandRisk.R2,
                    sessionId = sessionId,
                    deviceKey = snap.policySnapshot.deviceKey,
                    targetSummary = preview.targetPackage,
                    previousValue = snap.policySnapshot.rawValue,
                    expectedValue = targetValue,
                    actualValue = readback,
                    exitCode = exitCode,
                    verificationStatus = if (readbackMatched) VerificationStatus.PASSED else VerificationStatus.FAILED,
                    note = "keyPresence=${livePresence.name}",
                ),
            )

            state.value = state.value.copy(
                policyPreview = null,
                policyBackupSnapshot = if (writeOk && currentState.policyBackupSnapshot == null) snap.policySnapshot else currentState.policyBackupSnapshot,
                appliedPolicyOriginal = if (writeOk) snap.policySnapshot else currentState.appliedPolicyOriginal,
                appliedPolicyExpectedRaw = if (writeOk) targetValue else currentState.appliedPolicyExpectedRaw,
                policyVerification = verification,
                policyRestored = false,
                actionMessage = if (readbackMatched) "已写入并保存原值快照，可随时恢复。" else null,
                errorMessage = if (!readbackMatched) verification.summary else null,
            )
            refresh()
            } finally {
                state.value = state.value.copy(writing = false)
            }
        }
    }

    fun rollbackPolicy() {
        val currentState = state.value
        if (currentState.writing) return
        val original = currentState.appliedPolicyOriginal ?: return
        val sessionId = currentState.sessionId ?: return
        if (original.sessionId != sessionId) {
            state.value = state.value.copy(errorMessage = "当前会话已变更，禁止跨会话自动回滚。")
            return
        }

        state.value = currentState.copy(writing = true)
        viewModelScope.launch {
            try {
            val startedAt = System.currentTimeMillis()
            val startNanos = System.nanoTime()
            val liveRaw = readShell("settings get global policy_control")?.trim()
            val livePresence = PolicyControlEngine.hasPolicyControlKey(readShell("settings list global"))
            val plan = PolicyControlEngine.planRollback(
                originalSnapshot = original,
                expectedAppliedRaw = currentState.appliedPolicyExpectedRaw,
                liveRawValue = liveRaw,
                liveKeyPresence = livePresence,
            )
            if (!plan.canRollback) {
                StructuredLogStore.record(
                    StructuredLogEntry(
                        id = "policy-restore-$startedAt",
                        sessionId = sessionId,
                        vehicleProfile = original.deviceKey,
                        category = LogCategory.POLICY,
                        level = LogLevel.WARN,
                        operation = "POLICY_RESTORE",
                        startedAtMillis = startedAt,
                        endedAtMillis = System.currentTimeMillis(),
                        durationMs = (System.nanoTime() - startNanos) / 1_000_000,
                        status = "BLOCKED_CONFLICT",
                        reason = plan.conflictReason,
                        clientVersion = BuildConfig.VERSION_NAME,
                    ),
                )
                state.value = state.value.copy(errorMessage = plan.conflictReason)
                return@launch
            }
            val cmd = if (plan.commandId == "DISP-08") {
                "settings delete global policy_control"
            } else {
                "settings put global policy_control ${plan.restoreValue}"
            }
            val res = adbRepository.runShell(cmd, timeoutMillis = 4_000)
            val exitCode = (res as? AdbOperationResult.Success)?.data?.exitCode
            val ok = res is AdbOperationResult.Success && exitCode == 0
            val readback = readShell("settings get global policy_control")?.trim()
            StructuredLogStore.record(
                StructuredLogEntry(
                    id = "policy-restore-$startedAt",
                    sessionId = sessionId,
                    vehicleProfile = original.deviceKey,
                    category = LogCategory.POLICY,
                    level = if (ok) LogLevel.INFO else LogLevel.ERROR,
                    operation = "POLICY_RESTORE",
                    startedAtMillis = startedAt,
                    endedAtMillis = System.currentTimeMillis(),
                    durationMs = (System.nanoTime() - startNanos) / 1_000_000,
                    status = if (ok) "SUCCESS" else "FAILED",
                    reason = "cmd=${plan.commandId}, exit=$exitCode, readbackPresent=${readback != null}",
                    clientVersion = BuildConfig.VERSION_NAME,
                ),
            )
            appendJournal(
                OperationJournalEntry(
                    id = "disp-rb-${System.currentTimeMillis()}",
                    timestampMillis = System.currentTimeMillis(),
                    commandId = plan.commandId,
                    risk = CommandRisk.R2,
                    sessionId = sessionId,
                    deviceKey = original.deviceKey,
                    targetSummary = "policy_control",
                    previousValue = liveRaw,
                    expectedValue = plan.restoreValue ?: "<deleted>",
                    actualValue = readback,
                    exitCode = exitCode,
                    verificationStatus = if (ok) VerificationStatus.PASSED else VerificationStatus.FAILED,
                ),
            )
            state.value = state.value.copy(
                appliedPolicyOriginal = if (ok) null else original,
                appliedPolicyExpectedRaw = if (ok) null else currentState.appliedPolicyExpectedRaw,
                policyRestored = ok,
                actionMessage = if (ok) "已按原始快照恢复 policy_control。" else null,
                errorMessage = if (!ok) "policy_control 恢复失败，请检查权限。" else null,
            )
            refresh()
            } finally {
                state.value = state.value.copy(writing = false)
            }
        }
    }

    fun confirmPolicyVisualVerified() {
        val current = state.value.policyVerification ?: return
        if (!current.writeSuccess) return
        val now = System.currentTimeMillis()
        StructuredLogStore.record(
            StructuredLogEntry(
                id = "policy-verify-$now",
                sessionId = state.value.sessionId ?: "local",
                vehicleProfile = state.value.snapshot?.policySnapshot?.deviceKey,
                category = LogCategory.POLICY,
                level = LogLevel.INFO,
                operation = "POLICY_VISUAL_VERIFY",
                startedAtMillis = now,
                endedAtMillis = now,
                durationMs = 0L,
                status = "VERIFIED",
                reason = "readbackMatched=${current.readbackMatched}, visualConfirmed=true",
                clientVersion = BuildConfig.VERSION_NAME,
            ),
        )
        state.value = state.value.copy(
            policyVerification = current.copy(
                visualConfirmed = true,
                summary = "已人工核实车机视觉全屏生效。",
            ),
            actionMessage = "已标记为实车视觉验证通过。",
        )
    }

    fun applyAnimationPreset(preset: String) {
        val currentState = state.value
        val snap = currentState.snapshot ?: return
        val sessionId = currentState.sessionId ?: return
        if (!currentState.controlledWriteMode || !currentState.parkedConfirmed) return
        if (!AnimationTransactionEngine.isAllowedPreset(preset)) return

        viewModelScope.launch {
            val original = currentState.savedAnimationOriginal ?: snap.animationSnapshot
            for (key in AnimationTransactionEngine.animationKeys) {
                val res = adbRepository.runShell("settings put global $key $preset", timeoutMillis = 3_000)
                if (res !is AdbOperationResult.Success || res.data.exitCode != 0) {
                    state.value = state.value.copy(
                        savedAnimationOriginal = original,
                        errorMessage = "动画键 $key 写入失败，已停止后续写入；可使用「恢复动画原值」回滚。",
                    )
                    return@launch
                }
            }
            appendJournal(
                OperationJournalEntry(
                    id = "anim-${System.currentTimeMillis()}",
                    timestampMillis = System.currentTimeMillis(),
                    commandId = "ANIM-04",
                    risk = CommandRisk.R2,
                    sessionId = sessionId,
                    deviceKey = snap.policySnapshot.deviceKey,
                    targetSummary = "animation_scales",
                    previousValue = "${original.windowScale}/${original.transitionScale}/${original.animatorScale}",
                    expectedValue = preset,
                    actualValue = preset,
                    exitCode = 0,
                    verificationStatus = VerificationStatus.PASSED,
                ),
            )
            state.value = state.value.copy(
                savedAnimationOriginal = original,
                actionMessage = "已将三项动画缩放设为 $preset（已保存原始快照）。",
            )
            refresh()
        }
    }

    fun rollbackAnimationPreset() {
        val currentState = state.value
        val original = currentState.savedAnimationOriginal ?: return
        val sessionId = currentState.sessionId ?: return
        viewModelScope.launch {
            for (key in AnimationTransactionEngine.animationKeys) {
                val origVal = AnimationTransactionEngine.originalValueForKey(original, key)
                val cmd = if (origVal == null) "settings delete global $key" else "settings put global $key $origVal"
                adbRepository.runShell(cmd, timeoutMillis = 3_000)
            }
            appendJournal(
                OperationJournalEntry(
                    id = "anim-rb-${System.currentTimeMillis()}",
                    timestampMillis = System.currentTimeMillis(),
                    commandId = "ANIM-05",
                    risk = CommandRisk.R2,
                    sessionId = sessionId,
                    deviceKey = currentState.snapshot?.policySnapshot?.deviceKey ?: "unknown",
                    targetSummary = "animation_scales",
                    previousValue = null,
                    expectedValue = "${original.windowScale}/${original.transitionScale}/${original.animatorScale}",
                    actualValue = null,
                    exitCode = 0,
                    verificationStatus = VerificationStatus.PASSED,
                ),
            )
            state.value = state.value.copy(
                savedAnimationOriginal = null,
                actionMessage = "已按原始快照恢复三项动画缩放。",
            )
            refresh()
        }
    }

    fun refresh() {
        val sessionId = state.value.sessionId ?: return
        if (!state.value.connected || state.value.loading) return
        probeJob?.cancel()
        probeJob = viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val startNanos = System.nanoTime()
            state.value = state.value.copy(loading = true, errorMessage = null, actionMessage = null)
            try {
                val profiles = libraryRepository.loadIfNeeded().profiles
                val snapshot = prober.probe(sessionId = sessionId, libraryProfiles = profiles)
                if (state.value.sessionId != sessionId || !state.value.connected) return@launch
                val activeNavPackages = PolicyControlEngine.extractNavigationPackages(snapshot.policySnapshot.parsed)
                val operablePackages = snapshot.classifiedApps
                    .filter { it.protection == VehicleAppProtection.KNOWN_OPTIONAL }
                    .map { it.packageName }
                    .toSet()
                val activeOperable = activeNavPackages.intersect(operablePackages)
                StructuredLogStore.record(
                    StructuredLogEntry(
                        id = "policy-read-$startedAt",
                        sessionId = sessionId,
                        vehicleProfile = snapshot.policySnapshot.deviceKey,
                        category = LogCategory.POLICY,
                        level = LogLevel.INFO,
                        operation = "POLICY_READ",
                        startedAtMillis = startedAt,
                        endedAtMillis = System.currentTimeMillis(),
                        durationMs = (System.nanoTime() - startNanos) / 1_000_000,
                        status = "SUCCESS",
                        reason = "keyPresence=${snapshot.policySnapshot.keyPresence.name}, rawPresent=${snapshot.policySnapshot.rawValue != null}",
                        clientVersion = BuildConfig.VERSION_NAME,
                    ),
                )
                state.value = state.value.copy(
                    loading = false,
                    snapshot = snapshot,
                    activeFullscreenPackages = activeOperable,
                    selectedFullscreenPackages = activeOperable,
                )
            } catch (ce: CancellationException) {
                state.value = state.value.copy(loading = false)
                throw ce
            } catch (error: Exception) {
                StructuredLogStore.record(
                    StructuredLogEntry(
                        id = "policy-read-$startedAt",
                        sessionId = sessionId,
                        category = LogCategory.POLICY,
                        level = LogLevel.ERROR,
                        operation = "POLICY_READ",
                        startedAtMillis = startedAt,
                        endedAtMillis = System.currentTimeMillis(),
                        durationMs = (System.nanoTime() - startNanos) / 1_000_000,
                        status = "FAILED",
                        reason = "error=${error.message.orEmpty().take(100)}",
                        clientVersion = BuildConfig.VERSION_NAME,
                    ),
                )
                state.value = state.value.copy(
                    loading = false,
                    errorMessage = error.message ?: "车机中心探测失败",
                )
            }
        }
    }

    fun launchVerifiedHelper(packageName: String) {
        val helper = state.value.snapshot?.permissionHelpers
            ?.firstOrNull { it.packageName == packageName }
            ?: return
        if (!helper.verifiedForManualEntry) return
        if (CommandRegistry.find("APP-01") == null) return
        viewModelScope.launch {
            when (val res = adbRepository.launchApp(packageName)) {
                is AdbOperationResult.Success -> {
                    state.value = state.value.copy(actionMessage = "已手动启动：${helper.displayName}")
                }
                is AdbOperationResult.Failure -> {
                    state.value = state.value.copy(errorMessage = "启动失败：${res.message}")
                }
            }
        }
    }

    private suspend fun readShell(command: String): String? {
        return when (val res = adbRepository.runShell(command, timeoutMillis = 4_000)) {
            is AdbOperationResult.Success -> if (res.data.exitCode == 0) res.data.output else null
            is AdbOperationResult.Failure -> null
        }
    }

    private fun appendJournal(entry: OperationJournalEntry) {
        state.value = state.value.copy(
            journal = (listOf(entry) + state.value.journal).take(30),
        )
    }
}
