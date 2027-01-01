package com.sky22333.skyadb.ui.vehicle

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import com.sky22333.skyadb.R
import com.sky22333.skyadb.adb.AdbSessionKind
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.ui.theme.Success
import com.sky22333.skyadb.ui.theme.Warning
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.ChannelEvidence
import com.sky22333.skyadb.vehicle.library.CurrentSessionReadStatus
import com.sky22333.skyadb.vehicle.library.HistoricalReadSnapshot
import com.sky22333.skyadb.vehicle.library.LocalFieldTestRecord
import com.sky22333.skyadb.vehicle.library.ProfileCompleteness
import com.sky22333.skyadb.vehicle.library.ReadOnlyCommandAllowlist
import com.sky22333.skyadb.vehicle.library.SessionProfileRelation
import com.sky22333.skyadb.vehicle.library.SessionReadOutcome
import com.sky22333.skyadb.vehicle.library.StepActor
import com.sky22333.skyadb.vehicle.library.VehicleBranchOption
import com.sky22333.skyadb.vehicle.library.VehicleCapability
import com.sky22333.skyadb.vehicle.library.VehicleGuideBlock
import com.sky22333.skyadb.vehicle.library.VehicleGuideDocument
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryStateCodec
import com.sky22333.skyadb.vehicle.library.VehicleLibraryValidator
import com.sky22333.skyadb.vehicle.library.VehicleQuickStep
import com.sky22333.skyadb.vehicle.library.VehicleRecoveryGuide
import com.sky22333.skyadb.vehicle.library.VehicleSourceRef
import com.sky22333.skyadb.vehicle.library.VehicleTroubleshootItem
import com.sky22333.skyadb.vehicle.library.VehicleTroubleshootingCatalog
import com.sky22333.skyadb.vehicle.library.VehicleWirelessGuide
import com.sky22333.skyadb.vehicle.library.VersionApplicabilityStatus
import com.sky22333.skyadb.vehicle.library.buildRedactedFieldFeedback
import com.sky22333.skyadb.vehicle.library.publicTechSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val DetailReadableMaxWidth = 720.dp
private val DetailSheetRadius = 16.dp

@Composable
internal fun VehicleDetailPane(
    profile: VehicleLibraryProfile,
    guide: VehicleGuideDocument?,
    localState: VehicleLibraryLocalState,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    sessionReadStatus: CurrentSessionReadStatus,
    onToggleFavorite: () -> Unit,
    onGoConnectClick: (fromStepId: String?) -> Unit,
    onToggleStep: (String) -> Unit,
    onSelectBranch: (groupId: String, branchId: String) -> Unit,
    onMarkStepsReviewed: () -> Unit,
    onResetSteps: () -> Unit,
    onAddFieldRecord: (capabilityName: String, status: CapabilityStatus, toolVersion: String, note: String) -> Unit,
    onDeleteFieldRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
    sessionKind: AdbSessionKind = AdbSessionKind.None,
    readingState: VehicleDetailReadingState? = null,
    onReadingStateChanged: (VehicleDetailReadingState) -> Unit = {},
    tabListStates: List<LazyListState>? = null,
    returnAnchorStepId: String? = null,
    returnAnchorNonce: Int = 0,
    onReturnAnchorConsumed: () -> Unit = {},
    showBackButton: Boolean = false,
    applyStatusBarPadding: Boolean = false,
    onBackClick: (() -> Unit)? = null,
    onOpenDeviceClick: () -> Unit = {},
    onOpenLaunchersClick: () -> Unit = {},
    onOpenDiagnosticsClick: () -> Unit = {},
) {
    val colors = CarAdbTheme.colors
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAddRecordDialog by rememberSaveable(profile.id) { mutableStateOf(false) }
    var showResetConfirmDialog by rememberSaveable(profile.id) { mutableStateOf(false) }
    var showFullTitleDialog by rememberSaveable(profile.id) { mutableStateOf(false) }
    var moreMenuExpanded by remember(profile.id) { mutableStateOf(false) }
    var scrollToWirelessNonce by remember(profile.id) { mutableIntStateOf(0) }

    val isFavorite = profile.id in localState.favoriteIds
    val progress = localState.stepProgress[profile.id]
    val resolvedProgress = remember(progress, profile) {
        VehicleLibraryStateCodec.resolveStepProgress(progress, profile)
    }
    val visibleSteps = resolvedProgress.visibleSteps
    val visibleCheckedCount = remember(visibleSteps, resolvedProgress.activeCheckedIds) {
        visibleSteps.count { it.id in resolvedProgress.activeCheckedIds }
    }
    val stages = remember(profile, resolvedProgress) {
        VehicleDetailStageModel.buildStages(profile, resolvedProgress)
    }
    val accessBanner = remember(profile, resolvedProgress) {
        VehicleDetailStageModel.resolveAccessBanner(profile, resolvedProgress)
    }
    val restrictedBranchReason = remember(profile, resolvedProgress) {
        VehicleDetailStageModel.activeRestrictedBranchReason(profile, resolvedProgress)
    }
    val localRecords = remember(localState.fieldTestRecords, profile.id) {
        localState.fieldTestRecords.filter { it.profileId == profile.id }
    }
    val troubleshootItems = remember(profile) {
        VehicleTroubleshootingCatalog.mergedFor(profile)
    }
    val safeCommands = remember(profile) {
        ReadOnlyCommandAllowlist.filterAllowed(profile.readOnlyQueryCommands)
    }

    // Per-profile, per-tab scroll states hoisted above single/two-pane switch when provided.
    val effectiveTabListStates = tabListStates ?: remember(profile.id) { List(4) { LazyListState() } }
    val safeTab = selectedTab.coerceIn(0, 3)
    val activeListState = effectiveTabListStates[safeTab]
    val headerCollapsed by remember(activeListState) {
        derivedStateOf {
            activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 36
        }
    }

    // Quick-connect reading state: uses hoisted per-profile state when available so 390 <-> 700,
    // 679 <-> 680, rotation, and Home return preserve exact stage/step/scroll without cross-profile bleed.
    val fallbackFocus = remember(profile.id) {
        VehicleDetailStageModel.resolveFocusTarget(
            profile = profile,
            stages = stages,
            resolvedProgress = resolvedProgress,
            returnAnchorStepId = returnAnchorStepId,
        )
    }
    var localFallbackReading by remember(profile.id) {
        mutableStateOf(
            VehicleDetailReadingState(
                expandedStageKey = fallbackFocus.stageKey,
                activeStepId = fallbackFocus.stepId,
                wirelessExpanded = fallbackFocus.focusWireless,
                initialized = true,
            ),
        )
    }
    val currentReading = if (readingState != null && readingState.initialized) {
        readingState
    } else {
        localFallbackReading
    }
    val latestReadingState = rememberUpdatedState(currentReading)

    fun updateReading(transform: (VehicleDetailReadingState) -> VehicleDetailReadingState) {
        val next = transform(latestReadingState.value).copy(initialized = true)
        localFallbackReading = next
        onReadingStateChanged(next)
    }

    LaunchedEffect(profile.id, readingState?.initialized) {
        if (readingState?.initialized != true) {
            onReadingStateChanged(localFallbackReading)
        }
    }

    LaunchedEffect(profile.id, safeTab, activeListState) {
        snapshotFlow {
            activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset
        }.collect { pos ->
            val latest = latestReadingState.value
            if (latest.tabScrollPositions[safeTab] != pos) {
                val updated = latest.copy(
                    tabScrollPositions = latest.tabScrollPositions + (safeTab to pos),
                    initialized = true,
                )
                localFallbackReading = updated
                onReadingStateChanged(updated)
            }
        }
    }

    val expandedStageKey = currentReading.expandedStageKey
    val activeStepId = currentReading.activeStepId
    val expandedDetailStepIds = currentReading.expandedDetailStepIds
    val recoveryExpanded = currentReading.recoveryExpanded
    val wirelessExpanded = currentReading.wirelessExpanded
    val commandsExpanded = currentReading.commandsExpanded
    val sessionDetailsExpanded = currentReading.sessionDetailsExpanded

    val allChecked = visibleSteps.isNotEmpty() && visibleCheckedCount == visibleSteps.size
    val showLiveSessionPanel = sessionReadStatus !is CurrentSessionReadStatus.Disconnected ||
        sessionKind == AdbSessionKind.UsbFastboot

    // When branch changes, ensure expandedStageKey & activeStepId remain valid for current visibleSteps.
    LaunchedEffect(profile.id, resolvedProgress.selectedBranches) {
        val latest = latestReadingState.value
        val currentStepValid = latest.activeStepId != null && visibleSteps.any { it.id == latest.activeStepId }
        val currentStageValid = latest.expandedStageKey == null || stages.any { it.key == latest.expandedStageKey }
        if (!currentStageValid) {
            val fallback = VehicleDetailStageModel.resolveFocusTarget(profile, stages, resolvedProgress, null)
            updateReading { it.copy(expandedStageKey = fallback.stageKey, activeStepId = fallback.stepId) }
        } else if (!currentStepValid && latest.expandedStageKey != null) {
            val openStage = stages.firstOrNull { it.key == latest.expandedStageKey }
            val nextStepId = openStage?.let {
                VehicleDetailStageModel.activeStepInStage(it, null, resolvedProgress).id
            }
            updateReading { it.copy(activeStepId = nextStepId) }
        }
    }

    val copiedInfoToast = stringResource(R.string.vl_copied_info)
    val copiedCmdToast = stringResource(R.string.vl_copied_cmd)
    val copiedFeedbackToast = stringResource(R.string.vl_copied_feedback)
    val copyInfoLabel = stringResource(R.string.vl_copy_device_info)
    val copyFeedbackLabel = stringResource(R.string.vl_copy_feedback)
    val copyCmdLabel = stringResource(R.string.vl_copy_cmd_btn)

    fun copyText(label: String, text: String, toastMessage: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    val canResetSteps = resolvedProgress.activeCheckedIds.isNotEmpty() ||
        resolvedProgress.obsoleteCheckedStepIds.isNotEmpty()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("vl_detail_pane"),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val isShortHeight = maxHeight < 420.dp
        val isCompactSmallScreen = maxWidth < 360.dp && fontScale > 1.15f
        val useInlineDock = isShortHeight || isCompactSmallScreen
        val compactHeader = headerCollapsed || isShortHeight

        // Apply return anchor when returning from Home ("返回车型教程"), scroll exact target into view, then consume once.
        LaunchedEffect(profile.id, returnAnchorNonce, returnAnchorStepId) {
            if (returnAnchorNonce <= 0 || returnAnchorStepId.isNullOrBlank()) return@LaunchedEffect
            val target = VehicleDetailStageModel.resolveFocusTarget(
                profile = profile,
                stages = stages,
                resolvedProgress = resolvedProgress,
                returnAnchorStepId = returnAnchorStepId,
            )
            val nextStageKey = if (target.focusWireless) null else target.stageKey
            val nextStepId = if (target.focusWireless) latestReadingState.value.activeStepId else target.stepId
            val nextWireless = target.focusWireless || latestReadingState.value.wirelessExpanded
            updateReading {
                it.copy(
                    expandedStageKey = nextStageKey,
                    activeStepId = nextStepId,
                    wirelessExpanded = nextWireless,
                )
            }
            // Wait two frames so LazyColumn recomposes with expanded target stage / wireless card before scrolling.
            withFrameNanos {}
            withFrameNanos {}
            val keys = computeQuickConnectItemKeys(
                profile = profile,
                resolvedProgress = resolvedProgress,
                stages = stages,
                accessBanner = accessBanner,
                expandedStageKey = nextStageKey,
                showLiveSessionPanel = showLiveSessionPanel,
                allChecked = allChecked,
                safeCommands = safeCommands,
                hasInlineDock = useInlineDock,
            )
            val targetKey = when {
                target.focusWireless -> "extra-wireless-${profile.id}"
                !target.stepId.isNullOrBlank() -> {
                    val stage = stages.firstOrNull { it.key == target.stageKey }
                    val isFirstStepInStage = stage?.steps?.firstOrNull()?.id == target.stepId
                    if (isFirstStepInStage && !useInlineDock) {
                        "${profile.id}-stage-${target.stageKey}"
                    } else {
                        "${profile.id}-step-${target.stepId}"
                    }
                }
                !target.stageKey.isNullOrBlank() -> "${profile.id}-stage-${target.stageKey}"
                else -> null
            }
            val targetIndex = targetKey?.let(keys::indexOf) ?: -1
            if (targetIndex >= 0) {
                effectiveTabListStates[0].scrollToItem(targetIndex, 0)
            }
            onReturnAnchorConsumed()
        }

        // Scroll wireless reference into visible viewport every time CTA is tapped (even if already expanded).
        LaunchedEffect(profile.id, scrollToWirelessNonce) {
            if (scrollToWirelessNonce <= 0) return@LaunchedEffect
            if (profile.wirelessGuide == null) return@LaunchedEffect
            updateReading { it.copy(wirelessExpanded = true) }
            withFrameNanos {}
            withFrameNanos {}
            val keys = computeQuickConnectItemKeys(
                profile = profile,
                resolvedProgress = resolvedProgress,
                stages = stages,
                accessBanner = accessBanner,
                expandedStageKey = latestReadingState.value.expandedStageKey,
                showLiveSessionPanel = showLiveSessionPanel,
                allChecked = allChecked,
                safeCommands = safeCommands,
                hasInlineDock = useInlineDock,
            )
            val wirelessIdx = keys.indexOf("extra-wireless-${profile.id}")
            if (wirelessIdx >= 0) {
                effectiveTabListStates[0].scrollToItem(wirelessIdx, 0)
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            VehicleDetailHeader(
                profile = profile,
                isFavorite = isFavorite,
                collapsed = compactHeader,
                compactSpacing = isCompactSmallScreen,
                showBackButton = showBackButton,
                applyStatusBarPadding = applyStatusBarPadding,
                canResetSteps = canResetSteps,
                moreMenuExpanded = moreMenuExpanded,
                onMoreMenuExpandedChange = { moreMenuExpanded = it },
                onBackClick = onBackClick,
                onToggleFavorite = onToggleFavorite,
                onShowFullTitle = { showFullTitleDialog = true },
                onCopyInfo = {
                    moreMenuExpanded = false
                    copyText(copyInfoLabel, profile.publicTechSummary(), copiedInfoToast)
                },
                onOpenLaunchers = {
                    moreMenuExpanded = false
                    onOpenLaunchersClick()
                },
                onRequestResetSteps = {
                    moreMenuExpanded = false
                    showResetConfirmDialog = true
                },
            )

            VehicleDetailTabBar(
                selectedTab = safeTab,
                onTabSelected = onTabSelected,
            )

            when (safeTab) {
                0 -> {
                    val goConnectStepId = VehicleDetailStageModel.currentStepIdForGoConnect(
                        stages = stages,
                        expandedStageKey = expandedStageKey,
                        activeStepId = activeStepId,
                        visibleSteps = visibleSteps,
                    )
                    val dockAction = @Composable {
                        QuickConnectActionDock(
                            accessBanner = accessBanner,
                            sessionReadStatus = sessionReadStatus,
                            sessionKind = sessionKind,
                            sessionDetailsExpanded = sessionDetailsExpanded,
                            hasWirelessGuide = profile.wirelessGuide != null,
                            pinned = !useInlineDock,
                            onGoConnectClick = { onGoConnectClick(goConnectStepId) },
                            onOpenDeviceClick = onOpenDeviceClick,
                            onToggleSessionDetails = {
                                updateReading { it.copy(sessionDetailsExpanded = !it.sessionDetailsExpanded) }
                            },
                            onOpenArchiveTab = { onTabSelected(1) },
                            onOpenTroubleshootTab = { onTabSelected(2) },
                            onOpenWirelessOrTroubleshoot = {
                                if (profile.wirelessGuide != null) {
                                    updateReading { it.copy(wirelessExpanded = true) }
                                    scrollToWirelessNonce += 1
                                } else {
                                    onTabSelected(2)
                                }
                            },
                        )
                    }

                    QuickConnectTab(
                        profile = profile,
                        resolvedProgress = resolvedProgress,
                        stages = stages,
                        accessBanner = accessBanner,
                        restrictedBranchReason = restrictedBranchReason,
                        visibleCheckedCount = visibleCheckedCount,
                        sessionReadStatus = sessionReadStatus,
                        sessionKind = sessionKind,
                        sessionDetailsExpanded = sessionDetailsExpanded,
                        compactViewport = isCompactSmallScreen,
                        onToggleSessionDetails = {
                            updateReading { it.copy(sessionDetailsExpanded = !it.sessionDetailsExpanded) }
                        },
                        expandedStageKey = expandedStageKey,
                        activeStepId = activeStepId,
                        expandedDetailStepIds = expandedDetailStepIds,
                        recoveryExpanded = recoveryExpanded,
                        wirelessExpanded = wirelessExpanded,
                        commandsExpanded = commandsExpanded,
                        safeCommands = safeCommands,
                        listState = effectiveTabListStates[0],
                        inlineBottomDock = if (useInlineDock) dockAction else null,
                        onToggleStage = { stageKey ->
                            if (expandedStageKey == stageKey) {
                                updateReading { it.copy(expandedStageKey = null) }
                            } else {
                                val openedStage = stages.firstOrNull { it.key == stageKey }
                                val nextStepId = openedStage?.let {
                                    VehicleDetailStageModel.activeStepInStage(
                                        stage = it,
                                        preferredStepId = activeStepId,
                                        resolvedProgress = resolvedProgress,
                                    ).id
                                }
                                updateReading {
                                    it.copy(
                                        expandedStageKey = stageKey,
                                        activeStepId = nextStepId ?: it.activeStepId,
                                    )
                                }
                            }
                        },
                        onSelectStepInStage = { stepId ->
                            updateReading { it.copy(activeStepId = stepId) }
                        },
                        onToggleStepDetail = { stepId ->
                            updateReading { state ->
                                val nextSet = if (stepId in state.expandedDetailStepIds) {
                                    state.expandedDetailStepIds - stepId
                                } else {
                                    state.expandedDetailStepIds + stepId
                                }
                                state.copy(expandedDetailStepIds = nextSet)
                            }
                        },
                        onToggleStepChecked = { stepId ->
                            val wasChecked = stepId in resolvedProgress.activeCheckedIds
                            val nextChecked = if (wasChecked) {
                                resolvedProgress.activeCheckedIds - stepId
                            } else {
                                resolvedProgress.activeCheckedIds + stepId
                            }
                            onToggleStep(stepId)
                            val nextTarget = VehicleDetailStageModel.resolveTargetAfterCheck(
                                stages = stages,
                                visibleSteps = visibleSteps,
                                checkedIdsAfterToggle = nextChecked,
                                toggledStepId = stepId,
                                becameChecked = !wasChecked,
                            )
                            updateReading {
                                it.copy(
                                    expandedStageKey = nextTarget.stageKey,
                                    activeStepId = nextTarget.stepId,
                                )
                            }
                        },
                        onSelectBranch = onSelectBranch,
                        onMarkStepsReviewed = onMarkStepsReviewed,
                        onToggleRecovery = { updateReading { it.copy(recoveryExpanded = !it.recoveryExpanded) } },
                        onToggleWireless = { updateReading { it.copy(wirelessExpanded = !it.wirelessExpanded) } },
                        onToggleCommands = { updateReading { it.copy(commandsExpanded = !it.commandsExpanded) } },
                        onCopyCommand = { cmd -> copyText(copyCmdLabel, cmd, copiedCmdToast) },
                        onGoConnectClick = onGoConnectClick,
                        onOpenArchiveTab = { onTabSelected(1) },
                        onOpenTroubleshootTab = { onTabSelected(2) },
                        onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )

                    if (!useInlineDock) {
                        dockAction()
                    }
                }

                1 -> TechArchiveTab(
                    profile = profile,
                    guide = guide,
                    listState = effectiveTabListStates[1],
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )

                2 -> TroubleshootTab(
                    profile = profile,
                    items = troubleshootItems,
                    listState = effectiveTabListStates[2],
                    onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )

                3 -> FieldRecordsTab(
                    profile = profile,
                    localRecords = localRecords,
                    listState = effectiveTabListStates[3],
                    onAddRecordClick = { showAddRecordDialog = true },
                    onCopyFeedbackClick = {
                        val text = buildRedactedFieldFeedback(profile, localRecords)
                        copyText(copyFeedbackLabel, text, copiedFeedbackToast)
                    },
                    onDeleteRecord = onDeleteFieldRecord,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        ResetProgressConfirmDialog(
            profileTitle = profile.displayTitle,
            onDismiss = { showResetConfirmDialog = false },
            onConfirm = {
                showResetConfirmDialog = false
                onResetSteps()
            },
        )
    }

    if (showFullTitleDialog) {
        FullTitleDialog(
            profile = profile,
            onDismiss = { showFullTitleDialog = false },
        )
    }

    if (showAddRecordDialog) {
        AddFieldRecordDialog(
            onDismiss = { showAddRecordDialog = false },
            onSave = { cap, status, tool, note ->
                onAddFieldRecord(cap, status, tool, note)
                showAddRecordDialog = false
            },
        )
    }
}

@Composable
private fun VehicleDetailHeader(
    profile: VehicleLibraryProfile,
    isFavorite: Boolean,
    collapsed: Boolean,
    compactSpacing: Boolean,
    showBackButton: Boolean,
    applyStatusBarPadding: Boolean,
    canResetSteps: Boolean,
    moreMenuExpanded: Boolean,
    onMoreMenuExpandedChange: (Boolean) -> Unit,
    onBackClick: (() -> Unit)?,
    onToggleFavorite: () -> Unit,
    onShowFullTitle: () -> Unit,
    onCopyInfo: () -> Unit,
    onOpenLaunchers: () -> Unit,
    onRequestResetSteps: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val confirmedSubtitle = remember(profile) {
        VehicleDetailStageModel.buildConfirmedSystemSubtitle(profile)
    }
    var titleOverflowed by remember(profile.id, collapsed) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(colors.heroTop, colors.heroBottom)))
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(
                start = if (showBackButton) 6.dp else 16.dp,
                end = 6.dp,
                top = when {
                    collapsed -> 5.dp
                    compactSpacing -> 4.dp
                    else -> 8.dp
                },
                bottom = when {
                    collapsed -> 6.dp
                    compactSpacing -> 6.dp
                    else -> 10.dp
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showBackButton && onBackClick != null) {
            HalcyonHeroIconButton(
                onClick = onBackClick,
                modifier = Modifier.testTag("vl_narrow_back"),
            ) {
                Icon(
                    imageVector = MiuixIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.onHero,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (titleOverflowed) {
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onShowFullTitle)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    } else {
                        Modifier.padding(horizontal = 4.dp)
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = profile.displayTitle,
                color = colors.onHero,
                fontSize = if (collapsed) 16.sp else 17.5.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = if (collapsed) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result -> titleOverflowed = result.hasVisualOverflow },
            )
            if (!collapsed && confirmedSubtitle.isNotBlank()) {
                Text(
                    text = confirmedSubtitle,
                    color = colors.onHeroSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (titleOverflowed && !collapsed) {
                Text(
                    text = stringResource(R.string.vl_view_full_title),
                    color = Color(0xFF66F0C8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("vl_full_title_trigger"),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HalcyonHeroIconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("vl_favorite_btn"),
            ) {
                Icon(
                    imageVector = if (isFavorite) AppIcons.StarFilled else AppIcons.StarOutline,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.vl_favorite_remove else R.string.vl_favorite_add,
                    ),
                    tint = if (isFavorite) Color(0xFF66F0C8) else colors.onHero,
                    modifier = Modifier.size(18.dp),
                )
            }

            Box {
                val moreDesc = stringResource(R.string.vl_more_actions)
                HalcyonHeroIconButton(
                    onClick = { onMoreMenuExpandedChange(!moreMenuExpanded) },
                    modifier = Modifier
                        .testTag("vl_more_menu_btn")
                        .semantics { contentDescription = moreDesc },
                ) {
                    Text(
                        text = "⋮",
                        color = colors.onHero,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (moreMenuExpanded) {
                    Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, 110),
                        onDismissRequest = { onMoreMenuExpandedChange(false) },
                        properties = PopupProperties(focusable = true),
                    ) {
                        val menuShape = RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .widthIn(min = 188.dp, max = 260.dp)
                                .shadow(8.dp, menuShape)
                                .clip(menuShape)
                                .background(colors.surface)
                                .border(BorderStroke(1.dp, colors.border), menuShape)
                                .padding(vertical = 4.dp)
                                .testTag("vl_more_menu_popup"),
                        ) {
                            HeaderMenuRow(
                                label = stringResource(R.string.vl_copy_device_info),
                                enabled = true,
                                danger = false,
                                onClick = onCopyInfo,
                                modifier = Modifier.testTag("vl_copy_info_btn"),
                            )
                            HeaderMenuRow(
                                label = stringResource(R.string.vl_launchers_entry),
                                enabled = true,
                                danger = false,
                                onClick = onOpenLaunchers,
                                modifier = Modifier.testTag("vl_launchers_menu_item"),
                            )
                            HorizontalDivider(color = colors.border)
                            HeaderMenuRow(
                                label = stringResource(R.string.vl_steps_reset),
                                enabled = canResetSteps,
                                danger = true,
                                onClick = onRequestResetSteps,
                                modifier = Modifier.testTag("vl_steps_reset"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderMenuRow(
    label: String,
    enabled: Boolean,
    danger: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val textColor = when {
        !enabled -> colors.text3
        danger -> colors.danger
        else -> colors.text
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VehicleDetailTabBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val tabs = listOf(
        Triple(0, stringResource(R.string.vl_tab_quick), "vl_tab_quick"),
        Triple(1, stringResource(R.string.vl_tab_guide), "vl_tab_guide"),
        Triple(2, stringResource(R.string.vl_tab_troubleshoot), "vl_tab_troubleshoot"),
        Triple(3, stringResource(R.string.vl_tab_records), "vl_tab_records"),
    )
    val fontScale = LocalDensity.current.fontScale
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val longestLabel = tabs.maxOf { it.second.length }
            val useHorizontalScroll = maxWidth < 360.dp || fontScale > 1.15f || (longestLabel > 6 && maxWidth < 480.dp)

            LaunchedEffect(selectedTab, useHorizontalScroll, scrollState.maxValue) {
                if (useHorizontalScroll && scrollState.maxValue > 0) {
                    val target = (scrollState.maxValue * selectedTab) / 3
                    scrollState.animateScrollTo(target)
                }
            }

            if (useHorizontalScroll) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tabs.forEach { (index, label, tag) ->
                        DetailTabButton(
                            label = label,
                            selected = selectedTab == index,
                            onClick = { onTabSelected(index) },
                            modifier = Modifier
                                .testTag(tag)
                                .padding(horizontal = 4.dp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                ) {
                    tabs.forEach { (index, label, tag) ->
                        DetailTabButton(
                            label = label,
                            selected = selectedTab == index,
                            onClick = { onTabSelected(index) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)
    }
}

@Composable
private fun DetailTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.accentText else colors.text2,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(30.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    .background(colors.accent),
            )
        }
    }
}

private fun computeQuickConnectItemKeys(
    profile: VehicleLibraryProfile,
    resolvedProgress: com.sky22333.skyadb.vehicle.library.ResolvedStepProgress,
    stages: List<VehicleGuideStage>,
    accessBanner: VehicleAccessBannerSummary,
    expandedStageKey: String?,
    showLiveSessionPanel: Boolean,
    allChecked: Boolean,
    safeCommands: List<String>,
    hasInlineDock: Boolean,
): List<String> {
    val keys = mutableListOf<String>()
    keys += "access-evidence-${profile.id}"
    if (showLiveSessionPanel) keys += "live-session-${profile.id}"
    keys += "guide-header-${profile.id}"
    if (resolvedProgress.needsReview) keys += "review-banner-${profile.id}"
    if (allChecked) keys += "all-checked-${profile.id}"

    val firstStageExpanded = stages.firstOrNull()?.key == expandedStageKey &&
        stages.firstOrNull()?.kind == VehicleGuideStageKind.VERIFY_VERSION
    val scopeWarning = VehicleDetailStageModel.buildConciseScopeWarning(profile)
    if (!scopeWarning.isNullOrBlank() && !firstStageExpanded) {
        keys += "scope-warning-${profile.id}"
    }
    if (accessBanner.isRestrictedPath) {
        keys += "restricted-banner-${profile.id}"
    }

    if (stages.isEmpty()) {
        keys += "stages-empty-${profile.id}"
    } else {
        stages.forEach { stage ->
            keys += "${profile.id}-stage-${stage.key}"
            if (expandedStageKey == stage.key) {
                val hasBranches = stage.branchGroupIds.any { gid ->
                    profile.branchOptions.any { it.groupId == gid }
                }
                if (hasBranches) {
                    keys += "${profile.id}-branch-${stage.key}"
                }
                stage.steps.forEach { step ->
                    keys += "${profile.id}-step-${step.id}"
                }
            }
        }
    }

    if (profile.completeness == ProfileCompleteness.INCOMPLETE) {
        keys += "incomplete-gaps-${profile.id}"
    }
    val hasExtras = profile.recoveryGuide != null || profile.wirelessGuide != null || safeCommands.isNotEmpty()
    if (hasExtras) {
        keys += "extras-header-${profile.id}"
        if (profile.recoveryGuide != null) keys += "extra-recovery-${profile.id}"
        if (profile.wirelessGuide != null) keys += "extra-wireless-${profile.id}"
        if (safeCommands.isNotEmpty()) keys += "extra-commands-${profile.id}"
    }
    if (hasInlineDock) {
        keys += "inline-bottom-dock-${profile.id}"
    }
    return keys
}

private fun Modifier.seamlessSheetSegment(
    isTop: Boolean,
    isBottom: Boolean,
    surfaceColor: Color,
    borderColor: Color,
    drawTopDivider: Boolean = false,
): Modifier {
    val shape = RoundedCornerShape(
        topStart = if (isTop) DetailSheetRadius else 0.dp,
        topEnd = if (isTop) DetailSheetRadius else 0.dp,
        bottomStart = if (isBottom) DetailSheetRadius else 0.dp,
        bottomEnd = if (isBottom) DetailSheetRadius else 0.dp,
    )
    return this
        .fillMaxWidth()
        .clip(shape)
        .background(surfaceColor)
        .drawWithContent {
            drawContent()
            val stroke = 1.dp.toPx()
            val half = stroke / 2f
            // Left and right vertical edges
            drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), strokeWidth = stroke)
            drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), strokeWidth = stroke)
            if (isTop || drawTopDivider) {
                drawLine(borderColor, Offset(0f, half), Offset(size.width, half), strokeWidth = stroke)
            }
            if (isBottom) {
                drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), strokeWidth = stroke)
            }
        }
}

@Composable
private fun QuickConnectTab(
    profile: VehicleLibraryProfile,
    resolvedProgress: com.sky22333.skyadb.vehicle.library.ResolvedStepProgress,
    stages: List<VehicleGuideStage>,
    accessBanner: VehicleAccessBannerSummary,
    restrictedBranchReason: String?,
    visibleCheckedCount: Int,
    sessionReadStatus: CurrentSessionReadStatus,
    sessionKind: AdbSessionKind,
    sessionDetailsExpanded: Boolean,
    compactViewport: Boolean,
    onToggleSessionDetails: () -> Unit,
    expandedStageKey: String?,
    activeStepId: String?,
    expandedDetailStepIds: Set<String>,
    recoveryExpanded: Boolean,
    wirelessExpanded: Boolean,
    commandsExpanded: Boolean,
    safeCommands: List<String>,
    listState: LazyListState,
    inlineBottomDock: (@Composable () -> Unit)?,
    onToggleStage: (String) -> Unit,
    onSelectStepInStage: (String) -> Unit,
    onToggleStepDetail: (String) -> Unit,
    onToggleStepChecked: (String) -> Unit,
    onSelectBranch: (String, String) -> Unit,
    onMarkStepsReviewed: () -> Unit,
    onToggleRecovery: () -> Unit,
    onToggleWireless: () -> Unit,
    onToggleCommands: () -> Unit,
    onCopyCommand: (String) -> Unit,
    onGoConnectClick: (String?) -> Unit,
    onOpenArchiveTab: () -> Unit,
    onOpenTroubleshootTab: () -> Unit,
    onOpenDiagnosticsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val visibleSteps = resolvedProgress.visibleSteps
    val allChecked = visibleSteps.isNotEmpty() && visibleCheckedCount == visibleSteps.size
    val showLiveSessionPanel = sessionReadStatus !is CurrentSessionReadStatus.Disconnected ||
        sessionKind == AdbSessionKind.UsbFastboot
    val firstStageExpanded = stages.firstOrNull()?.key == expandedStageKey &&
        stages.firstOrNull()?.kind == VehicleGuideStageKind.VERIFY_VERSION
    val verifySummaryCopy = rememberVerifySummaryCopy()
    val scopeWarning = remember(profile, verifySummaryCopy) {
        VehicleDetailStageModel.buildConciseScopeWarning(profile, verifySummaryCopy)
    }
    val verticalGap = if (compactViewport) 6.dp else 10.dp

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = DetailReadableMaxWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (compactViewport) 12.dp else 16.dp,
                end = if (compactViewport) 12.dp else 16.dp,
                top = if (compactViewport) 6.dp else 10.dp,
                bottom = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            // 1. Single concise access evidence strip
            item(key = "access-evidence-${profile.id}") {
                Box(modifier = Modifier.padding(bottom = verticalGap)) {
                    AccessEvidenceStrip(banner = accessBanner, compact = compactViewport)
                }
            }

            // 2. Live session panel ONLY when connected / reading / failed / Fastboot
            if (showLiveSessionPanel) {
                item(key = "live-session-${profile.id}") {
                    Box(modifier = Modifier.padding(bottom = verticalGap)) {
                        LiveSessionStatusPanel(
                            status = sessionReadStatus,
                            sessionKind = sessionKind,
                            expanded = sessionDetailsExpanded,
                            onToggleExpanded = onToggleSessionDetails,
                            onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                        )
                    }
                }
            }

            // 3. Guide section title + operator check progress
            item(key = "guide-header-${profile.id}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, bottom = if (compactViewport) 5.dp else 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vl_guide_section_title),
                        color = colors.text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (visibleSteps.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.vl_steps_progress, visibleCheckedCount, visibleSteps.size),
                            color = colors.text2,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("vl_progress_counter"),
                        )
                    }
                }
            }

            // Pending review banner (when step content updated or replaced)
            if (resolvedProgress.needsReview) {
                item(key = "review-banner-${profile.id}") {
                    Box(modifier = Modifier.padding(bottom = verticalGap)) {
                        ReviewBanner(
                            reviewCount = resolvedProgress.reviewNeededStepIds.size,
                            obsoleteCount = resolvedProgress.obsoleteCheckedStepIds.size,
                            onMarkReviewed = onMarkStepsReviewed,
                        )
                    }
                }
            }

            // All steps checked banner (operator record, still reviewable)
            if (allChecked) {
                item(key = "all-checked-${profile.id}") {
                    DetailSurface(
                        borderColor = colors.accent.copy(alpha = 0.45f),
                        backgroundColor = colors.accentContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .padding(bottom = verticalGap)
                            .testTag("vl_all_steps_checked"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "✓ ${stringResource(R.string.vl_all_steps_checked_title)}",
                                color = colors.accentText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.vl_all_steps_checked_note),
                                color = colors.text2,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }

            // Persistent concise applicability exclusion warning when user switches away from Stage 1
            if (!scopeWarning.isNullOrBlank() && !firstStageExpanded) {
                item(key = "scope-warning-${profile.id}") {
                    WarningNoticeBox(
                        prefix = "⚠",
                        label = stringResource(R.string.vl_scope_warning_label),
                        body = scopeWarning,
                        modifier = Modifier
                            .padding(bottom = verticalGap)
                            .testTag("vl_scope_warning"),
                    )
                }
            }

            // Restricted branch banner (e.g. CA-0010 Aptiv 403A) using the exact same branch applicability model
            if (accessBanner.isRestrictedPath) {
                item(key = "restricted-banner-${profile.id}") {
                    WarningNoticeBox(
                        prefix = "⛔",
                        label = stringResource(R.string.vl_access_channel_restricted),
                        body = restrictedBranchReason ?: stringResource(R.string.vl_restricted_branch_notice),
                        danger = true,
                        modifier = Modifier
                            .padding(bottom = verticalGap)
                            .testTag("vl_restricted_branch_notice"),
                    )
                }
            }

            // 4. Seamless single-surface 4-stage accordion with per-stage & per-step LazyColumn items
            // so returning to ANY step (e.g. Step 5/6/7) scrolls that exact item right into the viewport.
            if (stages.isEmpty()) {
                item(key = "stages-empty-${profile.id}") {
                    DetailSurface(modifier = Modifier.padding(bottom = 12.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            EmptyState(
                                title = stringResource(R.string.vl_steps_empty_title),
                                message = stringResource(R.string.vl_steps_empty_desc),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HalcyonPillButton(
                                    text = stringResource(R.string.vl_tab_guide),
                                    onClick = onOpenArchiveTab,
                                    primary = true,
                                )
                                HalcyonPillButton(
                                    text = stringResource(R.string.vl_tab_troubleshoot),
                                    onClick = onOpenTroubleshootTab,
                                    primary = false,
                                )
                            }
                        }
                    }
                }
            } else {
                stages.forEachIndexed { stageIdx, stage ->
                    val isFirstStage = stageIdx == 0
                    val isLastStage = stageIdx == stages.lastIndex
                    val isStageExpanded = expandedStageKey == stage.key
                    val stageAllRestricted = stage.steps.isNotEmpty() && stage.steps.all { step ->
                        VehicleDetailStageModel.resolveStepApplicability(
                            profile = profile,
                            resolvedProgress = resolvedProgress,
                            stage = stage,
                            step = step,
                        ) == VehicleStepApplicability.RESTRICTED_REFERENCE_ONLY
                    }

                    item(key = "${profile.id}-stage-${stage.key}") {
                        val segmentIsBottom = isLastStage && !isStageExpanded
                        Box(
                            modifier = Modifier
                                .padding(bottom = if (segmentIsBottom) 12.dp else 0.dp)
                                .seamlessSheetSegment(
                                    isTop = isFirstStage,
                                    isBottom = segmentIsBottom,
                                    surfaceColor = colors.surface,
                                    borderColor = colors.border,
                                    drawTopDivider = !isFirstStage,
                                )
                                .testTag("vl_stage_card_${stage.key}"),
                        ) {
                            StageHeaderRow(
                                stage = stage,
                                expanded = isStageExpanded,
                                isRestrictedStage = stageAllRestricted,
                                resolvedProgress = resolvedProgress,
                                compact = compactViewport,
                                onToggleStage = { onToggleStage(stage.key) },
                            )
                        }
                    }

                    if (isStageExpanded) {
                        val branchGroupsWithOptions = stage.branchGroupIds.mapNotNull { gid ->
                            val opts = profile.branchOptions.filter { it.groupId == gid }
                            if (opts.isNotEmpty()) gid to opts else null
                        }
                        if (branchGroupsWithOptions.isNotEmpty()) {
                            item(key = "${profile.id}-branch-${stage.key}") {
                                Column(
                                    modifier = Modifier
                                        .seamlessSheetSegment(
                                            isTop = false,
                                            isBottom = isLastStage && stage.steps.isEmpty(),
                                            surfaceColor = colors.surface,
                                            borderColor = colors.border,
                                        )
                                        .padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    branchGroupsWithOptions.forEach { (groupId, options) ->
                                        InlineBranchSelector(
                                            options = options,
                                            selectedBranchId = resolvedProgress.selectedBranches[groupId],
                                            onSelect = { branchId -> onSelectBranch(groupId, branchId) },
                                        )
                                    }
                                }
                            }
                        }

                        val activeStep = VehicleDetailStageModel.activeStepInStage(
                            stage = stage,
                            preferredStepId = activeStepId,
                            resolvedProgress = resolvedProgress,
                        )
                        stage.steps.forEachIndexed { stepIdx, step ->
                            val isCurrent = step.id == activeStep.id
                            val checked = step.id in resolvedProgress.activeCheckedIds
                            val needsReview = step.id in resolvedProgress.reviewNeededStepIds
                            val isLastStepInStage = stepIdx == stage.steps.lastIndex
                            val segmentIsBottom = isLastStage && isLastStepInStage
                            val stepApplicability = VehicleDetailStageModel.resolveStepApplicability(
                                profile = profile,
                                resolvedProgress = resolvedProgress,
                                stage = stage,
                                step = step,
                            )

                            item(key = "${profile.id}-step-${step.id}") {
                                Column(
                                    modifier = Modifier
                                        .padding(bottom = if (segmentIsBottom) 12.dp else 0.dp)
                                        .seamlessSheetSegment(
                                            isTop = false,
                                            isBottom = segmentIsBottom,
                                            surfaceColor = colors.surface,
                                            borderColor = colors.border,
                                        )
                                        .padding(
                                            start = 14.dp,
                                            end = 14.dp,
                                            bottom = if (isLastStepInStage) 10.dp else 4.dp,
                                        ),
                                ) {
                                    if (stepIdx > 0) {
                                        HorizontalDivider(
                                            color = colors.border.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(bottom = 6.dp),
                                        )
                                    }
                                    if (isCurrent) {
                                        ActiveQuickStepBody(
                                            profile = profile,
                                            step = step,
                                            isVerifyStage = stage.kind == VehicleGuideStageKind.VERIFY_VERSION,
                                            applicability = stepApplicability,
                                            restrictedReason = restrictedBranchReason,
                                            showStepTitle = stage.steps.size > 1,
                                            checked = checked,
                                            needsReview = needsReview,
                                            detailsExpanded = step.id in expandedDetailStepIds,
                                            onToggleDetails = { onToggleStepDetail(step.id) },
                                            onToggleChecked = { onToggleStepChecked(step.id) },
                                        )
                                    } else {
                                        CompactSiblingStepRow(
                                            step = step,
                                            applicability = stepApplicability,
                                            checked = checked,
                                            needsReview = needsReview,
                                            onExpand = { onSelectStepInStage(step.id) },
                                            onToggleChecked = { onToggleStepChecked(step.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Incomplete profile gap card (e.g. CA-0005, 0007, 0009, 0011)
            if (profile.completeness == ProfileCompleteness.INCOMPLETE) {
                item(key = "incomplete-gaps-${profile.id}") {
                    DetailSurface(
                        borderColor = colors.warning.copy(alpha = 0.45f),
                        backgroundColor = colors.warningContainer.copy(alpha = 0.5f),
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .testTag("vl_incomplete_notice"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "⚠ ${stringResource(R.string.vl_missing_gaps_title)}",
                                color = colors.warning,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.vl_incomplete_guide_notice),
                                color = colors.text,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            )
                            profile.missingGaps.forEach { gap ->
                                Text(
                                    text = "• $gap",
                                    color = colors.text2,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                }
            }

            // 5. Collapsible secondary references as individual seamless LazyColumn items
            // so tapping "查看无线说明与排障" can scroll directly to the wireless card every time.
            val extraOrder = buildList {
                if (profile.recoveryGuide != null) add("recovery")
                if (profile.wirelessGuide != null) add("wireless")
                if (safeCommands.isNotEmpty()) add("commands")
            }
            if (extraOrder.isNotEmpty()) {
                item(key = "extras-header-${profile.id}") {
                    Text(
                        text = stringResource(R.string.vl_extra_sections_title),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp, top = 4.dp, bottom = 8.dp),
                    )
                }

                profile.recoveryGuide?.let { recovery ->
                    val isTop = extraOrder.first() == "recovery"
                    val isBottom = extraOrder.last() == "recovery"
                    item(key = "extra-recovery-${profile.id}") {
                        Box(
                            modifier = Modifier
                                .padding(bottom = if (isBottom) 12.dp else 0.dp)
                                .seamlessSheetSegment(
                                    isTop = isTop,
                                    isBottom = isBottom,
                                    surfaceColor = colors.surface,
                                    borderColor = colors.border,
                                    drawTopDivider = !isTop,
                                ),
                        ) {
                            CollapsibleReferenceRow(
                                title = stringResource(R.string.vl_recovery_title),
                                badge = { CapabilityStatusBadge(recovery.verificationStatus) },
                                expanded = recoveryExpanded,
                                onToggle = onToggleRecovery,
                                modifier = Modifier.testTag("vl_recovery_card"),
                            ) {
                                RecoveryGuideBody(guide = recovery)
                            }
                        }
                    }
                }

                profile.wirelessGuide?.let { wireless ->
                    val isTop = extraOrder.first() == "wireless"
                    val isBottom = extraOrder.last() == "wireless"
                    item(key = "extra-wireless-${profile.id}") {
                        Box(
                            modifier = Modifier
                                .padding(bottom = if (isBottom) 12.dp else 0.dp)
                                .seamlessSheetSegment(
                                    isTop = isTop,
                                    isBottom = isBottom,
                                    surfaceColor = colors.surface,
                                    borderColor = colors.border,
                                    drawTopDivider = !isTop,
                                ),
                        ) {
                            CollapsibleReferenceRow(
                                title = stringResource(R.string.vl_wireless_branch_title),
                                badge = { CapabilityStatusBadge(wireless.supportedEvidence) },
                                expanded = wirelessExpanded,
                                onToggle = onToggleWireless,
                                modifier = Modifier.testTag("vl_wireless_branch_card"),
                            ) {
                                WirelessGuideBody(
                                    profile = profile,
                                    guide = wireless,
                                    isRestrictedPath = accessBanner.isRestrictedPath,
                                    checkedIds = resolvedProgress.activeCheckedIds,
                                    onToggleStep = onToggleStepChecked,
                                    onGoConnectClick = { onGoConnectClick("wireless") },
                                    onOpenTroubleshootTab = onOpenTroubleshootTab,
                                )
                            }
                        }
                    }
                }

                if (safeCommands.isNotEmpty()) {
                    val isTop = extraOrder.first() == "commands"
                    val isBottom = extraOrder.last() == "commands"
                    item(key = "extra-commands-${profile.id}") {
                        Box(
                            modifier = Modifier
                                .padding(bottom = if (isBottom) 12.dp else 0.dp)
                                .seamlessSheetSegment(
                                    isTop = isTop,
                                    isBottom = isBottom,
                                    surfaceColor = colors.surface,
                                    borderColor = colors.border,
                                    drawTopDivider = !isTop,
                                ),
                        ) {
                            CollapsibleReferenceRow(
                                title = stringResource(R.string.vl_readonly_cmds_title),
                                badge = null,
                                expanded = commandsExpanded,
                                onToggle = onToggleCommands,
                                modifier = Modifier.testTag("vl_readonly_cmds_card"),
                            ) {
                                ReadOnlyCommandsBody(
                                    commands = safeCommands,
                                    onCopyCommand = onCopyCommand,
                                )
                            }
                        }
                    }
                }
            }

            // On short landscape or narrow large-font screens, bottom CTA scrolls cleanly with content.
            if (inlineBottomDock != null) {
                item(key = "inline-bottom-dock-${profile.id}") {
                    inlineBottomDock()
                }
            }
        }
    }
}

@Composable
private fun AccessEvidenceStrip(
    banner: VehicleAccessBannerSummary,
    compact: Boolean = false,
) {
    val colors = CarAdbTheme.colors
    val channelTitle = when (banner.level) {
        VehicleAccessEvidenceLevel.BRANCH_RESTRICTED -> stringResource(R.string.vl_access_channel_restricted)
        VehicleAccessEvidenceLevel.INCOMPLETE_DATA -> stringResource(R.string.vl_access_channel_incomplete)
        VehicleAccessEvidenceLevel.WIRELESS_ONLY_REPORTED -> stringResource(R.string.vl_access_channel_wireless)
        else -> stringResource(R.string.vl_access_channel_usb)
    }
    val badgeText = when (banner.level) {
        VehicleAccessEvidenceLevel.USB_VERIFIED -> stringResource(R.string.vl_access_badge_usb_verified)
        VehicleAccessEvidenceLevel.USB_OBSERVED -> stringResource(R.string.vl_access_badge_usb_observed)
        VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED -> stringResource(R.string.vl_access_badge_community)
        VehicleAccessEvidenceLevel.WIRELESS_ONLY_REPORTED -> stringResource(R.string.vl_access_badge_wireless_reported)
        VehicleAccessEvidenceLevel.INCOMPLETE_DATA -> stringResource(R.string.vl_access_badge_incomplete)
        VehicleAccessEvidenceLevel.BRANCH_RESTRICTED -> stringResource(R.string.vl_access_badge_restricted)
        VehicleAccessEvidenceLevel.UNVERIFIED -> stringResource(R.string.vl_access_badge_unverified)
    }
    val badgeFg = when (banner.level) {
        VehicleAccessEvidenceLevel.USB_VERIFIED -> colors.accentText
        VehicleAccessEvidenceLevel.USB_OBSERVED -> colors.info
        VehicleAccessEvidenceLevel.BRANCH_RESTRICTED -> colors.danger
        VehicleAccessEvidenceLevel.INCOMPLETE_DATA,
        VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED,
        VehicleAccessEvidenceLevel.WIRELESS_ONLY_REPORTED -> colors.warning
        VehicleAccessEvidenceLevel.UNVERIFIED -> colors.text2
    }
    val badgeBg = when (banner.level) {
        VehicleAccessEvidenceLevel.USB_VERIFIED -> colors.accentContainer
        VehicleAccessEvidenceLevel.USB_OBSERVED -> colors.infoContainer
        VehicleAccessEvidenceLevel.BRANCH_RESTRICTED -> colors.dangerContainer
        VehicleAccessEvidenceLevel.INCOMPLETE_DATA,
        VehicleAccessEvidenceLevel.USB_COMMUNITY_REPORTED,
        VehicleAccessEvidenceLevel.WIRELESS_ONLY_REPORTED -> colors.warningContainer
        VehicleAccessEvidenceLevel.UNVERIFIED -> colors.surface2
    }

    val badgeContent = @Composable {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(badgeBg)
                .padding(horizontal = 10.dp, vertical = if (compact) 3.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(badgeFg),
            )
            Text(
                text = badgeText,
                color = badgeFg,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    DetailSurface(modifier = Modifier.testTag("vl_access_evidence_strip")) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 9.dp),
        ) {
            val fontScale = LocalDensity.current.fontScale
            val stackStrip = maxWidth < 300.dp || (fontScale > 1.15f && maxWidth < 360.dp)
            if (stackStrip) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = channelTitle,
                        color = colors.text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    badgeContent()
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = channelTitle,
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    badgeContent()
                }
            }
        }
    }
}

@Composable
private fun StageHeaderRow(
    stage: VehicleGuideStage,
    expanded: Boolean,
    isRestrictedStage: Boolean,
    resolvedProgress: com.sky22333.skyadb.vehicle.library.ResolvedStepProgress,
    compact: Boolean,
    onToggleStage: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val stageCheckedCount = stage.steps.count { it.id in resolvedProgress.activeCheckedIds }
    val stageComplete = stage.steps.isNotEmpty() && stageCheckedCount == stage.steps.size
    val stageHasReview = stage.steps.any { it.id in resolvedProgress.reviewNeededStepIds }
    val stageTitle = when (stage.kind) {
        VehicleGuideStageKind.VERIFY_VERSION -> stringResource(R.string.vl_stage_verify_version)
        VehicleGuideStageKind.PREPARE_GEAR -> stringResource(R.string.vl_stage_prepare_gear)
        VehicleGuideStageKind.CHOOSE_ENTRY -> stringResource(R.string.vl_stage_choose_entry)
        VehicleGuideStageKind.CONNECT_AND_VERIFY -> stringResource(R.string.vl_stage_connect_verify)
        VehicleGuideStageKind.RAW_STEP -> stage.rawTitle.orEmpty()
    }
    val expandStateDesc = stringResource(
        if (expanded) R.string.vl_state_expanded else R.string.vl_state_collapsed,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compact) 48.dp else 50.dp)
            .testTag("vl_stage_${stage.key}")
            .semantics { stateDescription = expandStateDesc }
            .clickable(role = Role.Button, onClick = onToggleStage)
            .padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isRestrictedStage -> colors.warningContainer
                        stageComplete -> colors.accent
                        expanded -> colors.accentContainer
                        else -> colors.surface2
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (stageComplete && !isRestrictedStage) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                Text(
                    text = stage.displayNumber.toString(),
                    color = when {
                        isRestrictedStage -> colors.warning
                        expanded -> colors.accentText
                        else -> colors.text2
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = stageTitle,
            color = if (isRestrictedStage) colors.text2 else colors.text,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = if (expanded) FontWeight.Bold else FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )

        if (isRestrictedStage) {
            StatusTag(
                text = stringResource(R.string.vl_step_restricted_stage_tag),
                color = colors.danger,
            )
        } else if (stageHasReview) {
            StatusTag(
                text = stringResource(R.string.vl_step_review_tag),
                color = colors.warning,
            )
        } else if (stage.steps.size > 1) {
            Text(
                text = "$stageCheckedCount/${stage.steps.size}",
                color = if (stageComplete) colors.accentText else colors.text3,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            )
        }

        Text(
            text = if (expanded) "⌃" else "⌄",
            color = colors.text2,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun InlineBranchSelector(
    options: List<VehicleBranchOption>,
    selectedBranchId: String?,
    onSelect: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val current = options.firstOrNull { it.branchId == selectedBranchId } ?: options.firstOrNull()
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface2.copy(alpha = 0.65f))
            .border(BorderStroke(1.dp, colors.border), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val groupTitle = options.firstOrNull()?.groupTitle.orEmpty()
        if (groupTitle.isNotBlank()) {
            Text(
                text = groupTitle,
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        options.forEach { option ->
            val isSelected = option.branchId == current?.branchId
            val optShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(optShape)
                    .background(if (isSelected) colors.accentContainer else colors.surface)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) colors.accent else colors.border,
                        shape = optShape,
                    )
                    .testTag("vl_branch_${option.branchId}")
                    .semantics { selected = isSelected }
                    .clickable(role = Role.RadioButton, onClick = { onSelect(option.branchId) })
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 5.dp else 1.5.dp,
                            color = if (isSelected) colors.accent else colors.text3,
                            shape = CircleShape,
                        ),
                )
                Text(
                    text = option.label,
                    color = if (isSelected) colors.accentText else colors.text,
                    fontSize = 13.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        current?.description?.takeIf(String::isNotBlank)?.let { desc ->
            Text(
                text = desc,
                color = colors.text2,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }
        Text(
            text = stringResource(R.string.vl_branch_default_note),
            color = colors.text3,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveQuickStepBody(
    profile: VehicleLibraryProfile,
    step: VehicleQuickStep,
    isVerifyStage: Boolean,
    applicability: VehicleStepApplicability,
    restrictedReason: String?,
    showStepTitle: Boolean,
    checked: Boolean,
    needsReview: Boolean,
    detailsExpanded: Boolean,
    onToggleDetails: () -> Unit,
    onToggleChecked: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val actorLabel = stringResource(step.actor.labelRes())
    val formattedLocation = remember(actorLabel, step.menuPath, step.stepNumber) {
        if (step.menuPath.isNotBlank()) {
            VehicleDetailStageModel.formatStepLocation(actorLabel, step.menuPath)
        } else {
            actorLabel
        }
    }
    val isRestrictedRef = applicability == VehicleStepApplicability.RESTRICTED_REFERENCE_ONLY

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_step_${step.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (needsReview) {
            StatusTag(
                text = stringResource(R.string.vl_step_review_tag),
                color = colors.warning,
            )
        }

        if (isRestrictedRef) {
            // Restricted host path (e.g., CA-0010 Aptiv 403A): never instruct user to connect USB or tap non-existent CTA.
            StatusTag(
                text = stringResource(R.string.vl_step_restricted_stage_tag),
                color = colors.danger,
            )
            Text(
                text = "${stringResource(R.string.vl_step_label, step.stepNumber)} · ${stringResource(R.string.vl_step_restricted_title)}",
                color = colors.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = restrictedReason?.let { "$it ${stringResource(R.string.vl_step_restricted_guidance)}" }
                    ?: stringResource(R.string.vl_step_restricted_guidance),
                color = colors.text,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                modifier = Modifier.testTag("vl_step_action_${step.id}"),
            )
            if (step.stopConditions.isNotBlank()) {
                WarningNoticeBox(
                    prefix = "⛔",
                    label = stringResource(R.string.vl_step_stop),
                    body = step.stopConditions,
                    danger = true,
                    modifier = Modifier.testTag("vl_step_stop_${step.id}"),
                )
            }
            if (detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2.copy(alpha = 0.65f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WarningNoticeBox(
                        prefix = "⚠",
                        label = null,
                        body = stringResource(R.string.vl_step_restricted_raw_notice),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CapabilityStatusBadge(step.evidenceStatus)
                    }
                    if (step.title.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_label, step.stepNumber), step.title)
                    }
                    if (step.menuPath.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_raw_location_label), formattedLocation)
                    }
                    if (step.action.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_raw_action_label), step.action)
                    }
                    if (step.expectedResult.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_raw_expected_label), step.expectedResult)
                    }
                    if (step.preconditions.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_preconditions), step.preconditions)
                    }
                    if (step.onFailure.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_on_failure), step.onFailure)
                    }
                    if (step.sourceRef.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_source), step.sourceRef)
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HalcyonPillButton(
                    text = stringResource(
                        if (detailsExpanded) R.string.vl_step_raw_ref_collapse else R.string.vl_step_raw_ref_expand,
                    ),
                    onClick = onToggleDetails,
                    primary = false,
                    modifier = Modifier.testTag("vl_step_detail_toggle_${step.id}"),
                )
                val checkLabel = if (checked) {
                    "✓ ${stringResource(R.string.vl_step_restricted_checked_action)}"
                } else {
                    stringResource(R.string.vl_step_restricted_check_action)
                }
                HalcyonPillButton(
                    text = checkLabel,
                    onClick = onToggleChecked,
                    primary = false,
                    modifier = Modifier
                        .testTag("vl_step_toggle_${step.id}")
                        .semantics {
                            toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                        },
                )
            }
        } else if (isVerifyStage) {
            // Concise Stage 1 summary: profile-driven action + exclusion + safety stop; full verbatim fields in Details.
            val verifySummaryCopy = rememberVerifySummaryCopy()
            val conciseSummary = remember(profile, step, verifySummaryCopy) {
                VehicleDetailStageModel.buildConciseVerifySummary(profile, step, verifySummaryCopy)
            }
            val conciseStop = remember(step, verifySummaryCopy) {
                VehicleDetailStageModel.buildConciseVerifyStopWarning(step, verifySummaryCopy)
            }

            Text(
                text = conciseSummary,
                color = colors.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.testTag("vl_step_action_${step.id}"),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.warningContainer.copy(alpha = 0.65f))
                    .border(1.dp, colors.warning.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("vl_step_stop_${step.id}"),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (step.requiresAuthorization && !step.authorizationNote.isNullOrBlank()) {
                    Text(
                        text = "⚠ ${step.authorizationNote}",
                        color = colors.warning,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = "⛔ $conciseStop",
                    color = colors.danger,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }

            if (detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2.copy(alpha = 0.65f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CapabilityStatusBadge(step.evidenceStatus)
                    }
                    if (step.menuPath.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_raw_location_label), formattedLocation)
                    }
                    if (step.action.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_raw_action_label), step.action)
                    }
                    if (step.expectedResult.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_raw_expected_label), step.expectedResult)
                    }
                    profile.generationNote?.takeIf(String::isNotBlank)?.let { note ->
                        StepDetailLine(stringResource(R.string.vl_scope_warning_label), note, colors.warning)
                    }
                    if (step.preconditions.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_preconditions), step.preconditions)
                    }
                    if (step.onFailure.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_on_failure), step.onFailure)
                    }
                    if (step.sourceRef.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_source), step.sourceRef)
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HalcyonPillButton(
                    text = stringResource(
                        if (detailsExpanded) R.string.vl_step_detail_collapse else R.string.vl_step_detail_expand,
                    ),
                    onClick = onToggleDetails,
                    primary = false,
                    modifier = Modifier.testTag("vl_step_detail_toggle_${step.id}"),
                )

                val checkLabel = if (checked) {
                    "✓ ${stringResource(R.string.vl_step_checked_action)}"
                } else {
                    stringResource(R.string.vl_step_check_action)
                }
                HalcyonPillButton(
                    text = checkLabel,
                    onClick = onToggleChecked,
                    primary = !checked,
                    modifier = Modifier
                        .testTag("vl_step_toggle_${step.id}")
                        .semantics {
                            toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                        },
                )
            }
        } else {
            if (showStepTitle && step.title.isNotBlank()) {
                Text(
                    text = "${stringResource(R.string.vl_step_label, step.stepNumber)} · ${step.title}",
                    color = colors.text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            val stepMeta = if (step.menuPath.isNotBlank()) {
                formattedLocation
            } else {
                "$actorLabel · ${stringResource(R.string.vl_step_label, step.stepNumber)}"
            }
            Text(
                text = stepMeta,
                color = colors.text2,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFamily = FontFamily.Monospace,
            )

            if (step.action.isNotBlank()) {
                Text(
                    text = step.action,
                    color = colors.text,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.testTag("vl_step_action_${step.id}"),
                )
            }

            if (step.expectedResult.isNotBlank()) {
                Text(
                    text = stringResource(R.string.vl_step_expected_prefix, step.expectedResult),
                    color = colors.text2,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }

            val hasAuthWarn = step.requiresAuthorization && !step.authorizationNote.isNullOrBlank()
            val hasStopWarn = step.stopConditions.isNotBlank()
            if (hasAuthWarn || hasStopWarn) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.warningContainer.copy(alpha = 0.65f))
                        .border(1.dp, colors.warning.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("vl_step_stop_${step.id}"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hasAuthWarn) {
                        Text(
                            text = "⚠ ${stringResource(R.string.vl_step_auth_required)}：${step.authorizationNote.orEmpty()}",
                            color = colors.warning,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (hasStopWarn) {
                        Text(
                            text = "⛔ ${stringResource(R.string.vl_step_stop)}：${step.stopConditions}",
                            color = colors.danger,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            if (detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2.copy(alpha = 0.65f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CapabilityStatusBadge(step.evidenceStatus)
                    }
                    if (step.preconditions.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_preconditions), step.preconditions)
                    }
                    if (step.onFailure.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_on_failure), step.onFailure)
                    }
                    if (step.sourceRef.isNotBlank()) {
                        StepDetailLine(stringResource(R.string.vl_step_source), step.sourceRef)
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HalcyonPillButton(
                    text = stringResource(
                        if (detailsExpanded) R.string.vl_step_detail_collapse else R.string.vl_step_detail_expand,
                    ),
                    onClick = onToggleDetails,
                    primary = false,
                    modifier = Modifier.testTag("vl_step_detail_toggle_${step.id}"),
                )

                val checkLabel = if (checked) {
                    "✓ ${stringResource(R.string.vl_step_checked_action)}"
                } else {
                    stringResource(R.string.vl_step_check_action)
                }
                HalcyonPillButton(
                    text = checkLabel,
                    onClick = onToggleChecked,
                    primary = !checked,
                    modifier = Modifier
                        .testTag("vl_step_toggle_${step.id}")
                        .semantics {
                            toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                        },
                )
            }
        }
    }
}

@Composable
private fun CompactSiblingStepRow(
    step: VehicleQuickStep,
    applicability: VehicleStepApplicability,
    checked: Boolean,
    needsReview: Boolean,
    onExpand: () -> Unit,
    onToggleChecked: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val isRestrictedRef = applicability == VehicleStepApplicability.RESTRICTED_REFERENCE_ONLY
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("vl_step_${step.id}")
            .clickable(role = Role.Button, onClick = onExpand)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                .testTag("vl_step_toggle_${step.id}")
                .semantics {
                    toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                }
                .clickable(role = Role.Checkbox, onClick = onToggleChecked),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (checked) colors.accent else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (checked) colors.accent else colors.text3,
                        shape = RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isRestrictedRef) {
                    "${stringResource(R.string.vl_step_label, step.stepNumber)} · ${stringResource(R.string.vl_step_restricted_title)}"
                } else {
                    "${stringResource(R.string.vl_step_label, step.stepNumber)} · ${step.title}"
                },
                color = if (checked || isRestrictedRef) colors.text2 else colors.text,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
            )
            if (needsReview) {
                Text(
                    text = stringResource(R.string.vl_step_review_tag),
                    color = colors.warning,
                    fontSize = 11.sp,
                )
            }
        }
        Text(
            text = "⌄",
            color = colors.text3,
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun QuickConnectActionDock(
    accessBanner: VehicleAccessBannerSummary,
    sessionReadStatus: CurrentSessionReadStatus,
    sessionKind: AdbSessionKind,
    sessionDetailsExpanded: Boolean,
    hasWirelessGuide: Boolean,
    pinned: Boolean,
    onGoConnectClick: () -> Unit,
    onOpenDeviceClick: () -> Unit,
    onToggleSessionDetails: () -> Unit,
    onOpenArchiveTab: () -> Unit,
    onOpenTroubleshootTab: () -> Unit,
    onOpenWirelessOrTroubleshoot: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val isFastboot = sessionKind == AdbSessionKind.UsbFastboot
    val isDisconnected = sessionReadStatus is CurrentSessionReadStatus.Disconnected && !isFastboot

    val statusText = when {
        isFastboot -> stringResource(R.string.vl_bottom_fastboot)
        sessionReadStatus is CurrentSessionReadStatus.Disconnected -> stringResource(R.string.vl_bottom_disconnected)
        sessionReadStatus is CurrentSessionReadStatus.WaitingForRead ->
            stringResource(R.string.vl_bottom_waiting_read, sessionReadStatus.sessionId)
        sessionReadStatus is CurrentSessionReadStatus.Refreshing ->
            stringResource(R.string.vl_bottom_refreshing, sessionReadStatus.sessionId)
        sessionReadStatus is CurrentSessionReadStatus.RefreshFailed ->
            stringResource(R.string.vl_bottom_read_failed, sessionReadStatus.sessionId)
        sessionReadStatus is CurrentSessionReadStatus.Available -> when (sessionReadStatus.outcome) {
            SessionReadOutcome.SUCCESS -> stringResource(R.string.vl_bottom_read_success, sessionReadStatus.sessionId)
            SessionReadOutcome.PARTIAL -> stringResource(
                R.string.vl_bottom_read_partial,
                sessionReadStatus.sessionId,
                sessionReadStatus.succeededFields.size,
                sessionReadStatus.failedFields.size,
            )
            SessionReadOutcome.FAILED -> stringResource(R.string.vl_bottom_read_failed, sessionReadStatus.sessionId)
        }
        else -> stringResource(R.string.vl_bottom_disconnected)
    }

    val statusColor = when {
        isFastboot -> colors.warning
        sessionReadStatus is CurrentSessionReadStatus.RefreshFailed -> colors.danger
        sessionReadStatus is CurrentSessionReadStatus.Available -> when (sessionReadStatus.outcome) {
            SessionReadOutcome.SUCCESS -> colors.accentText
            SessionReadOutcome.PARTIAL -> colors.warning
            SessionReadOutcome.FAILED -> colors.danger
        }
        else -> colors.text2
    }

    val containerModifier = if (pinned) {
        Modifier
            .fillMaxWidth()
            .background(colors.surface)
    } else {
        val shape = RoundedCornerShape(DetailSheetRadius)
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape)
    }

    Column(modifier = containerModifier) {
        if (pinned) {
            HorizontalDivider(color = colors.border, thickness = 1.dp)
        }
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = DetailReadableMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (isDisconnected) Modifier.testTag("vl_session_read_card") else Modifier,
                )

                when {
                    isFastboot -> {
                        PrimaryDockButton(
                            text = "${stringResource(R.string.vl_go_connect)} →",
                            onClick = onGoConnectClick,
                            modifier = Modifier.testTag("vl_go_connect_btn"),
                        )
                    }
                    sessionReadStatus is CurrentSessionReadStatus.WaitingForRead -> {
                        PrimaryDockButton(
                            text = stringResource(R.string.vl_action_view_device_details),
                            onClick = onOpenDeviceClick,
                            modifier = Modifier.testTag("vl_view_device_btn"),
                        )
                    }
                    sessionReadStatus is CurrentSessionReadStatus.Refreshing -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    sessionReadStatus is CurrentSessionReadStatus.Available ||
                        sessionReadStatus is CurrentSessionReadStatus.RefreshFailed -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PrimaryDockButton(
                                text = stringResource(
                                    if (sessionDetailsExpanded) R.string.vl_action_hide_read_result
                                    else R.string.vl_action_view_read_result,
                                ),
                                onClick = onToggleSessionDetails,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vl_toggle_read_result_btn"),
                            )
                            HalcyonPillButton(
                                text = stringResource(R.string.vl_action_view_device_details),
                                onClick = onOpenDeviceClick,
                                primary = false,
                            )
                        }
                    }
                    accessBanner.isIncompleteProfile -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PrimaryDockButton(
                                text = stringResource(R.string.vl_action_view_archive_gaps),
                                onClick = onOpenArchiveTab,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vl_incomplete_cta_btn"),
                            )
                            HalcyonPillButton(
                                text = stringResource(R.string.vl_tab_troubleshoot),
                                onClick = onOpenTroubleshootTab,
                                primary = false,
                            )
                        }
                    }
                    accessBanner.isRestrictedPath -> {
                        PrimaryDockButton(
                            text = stringResource(
                                if (hasWirelessGuide) R.string.vl_action_view_wireless_or_troubleshoot
                                else R.string.vl_action_view_troubleshoot,
                            ),
                            onClick = onOpenWirelessOrTroubleshoot,
                            modifier = Modifier.testTag("vl_restricted_cta_btn"),
                        )
                    }
                    else -> {
                        PrimaryDockButton(
                            text = "${stringResource(R.string.vl_go_connect)} →",
                            onClick = onGoConnectClick,
                            modifier = Modifier.testTag("vl_go_connect_btn"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryDockButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(colors.brand)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.onBrand,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiveSessionStatusPanel(
    status: CurrentSessionReadStatus,
    sessionKind: AdbSessionKind,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenDiagnosticsClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val isFastboot = sessionKind == AdbSessionKind.UsbFastboot

    DetailSurface(
        borderColor = when {
            isFastboot -> colors.warning.copy(alpha = 0.5f)
            status is CurrentSessionReadStatus.RefreshFailed -> colors.danger.copy(alpha = 0.5f)
            status is CurrentSessionReadStatus.Available && status.outcome == SessionReadOutcome.SUCCESS ->
                colors.accent.copy(alpha = 0.45f)
            else -> colors.border
        },
        modifier = Modifier.testTag("vl_session_read_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggleExpanded),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vl_session_read_title),
                    color = colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                when {
                    isFastboot -> StatusTag(
                        text = "Fastboot",
                        color = colors.warning,
                    )
                    status is CurrentSessionReadStatus.WaitingForRead -> StatusTag(
                        text = "#${status.sessionId}",
                        color = colors.info,
                    )
                    status is CurrentSessionReadStatus.Refreshing -> StatusTag(
                        text = stringResource(R.string.vl_session_badge_refreshing),
                        color = colors.info,
                    )
                    status is CurrentSessionReadStatus.RefreshFailed -> StatusTag(
                        text = stringResource(R.string.vl_session_badge_refresh_failed),
                        color = colors.danger,
                    )
                    status is CurrentSessionReadStatus.Available -> {
                        val badgeColor = when (status.outcome) {
                            SessionReadOutcome.SUCCESS -> colors.success
                            SessionReadOutcome.PARTIAL -> colors.warning
                            SessionReadOutcome.FAILED -> colors.danger
                        }
                        val label = when (status.outcome) {
                            SessionReadOutcome.SUCCESS -> stringResource(R.string.vl_session_badge_success)
                            SessionReadOutcome.PARTIAL -> stringResource(R.string.vl_session_badge_partial)
                            SessionReadOutcome.FAILED -> stringResource(R.string.vl_session_badge_failed)
                        }
                        StatusTag(
                            text = label,
                            color = badgeColor,
                        )
                    }
                    else -> Unit
                }
            }

            if (isFastboot) {
                Text(
                    text = stringResource(R.string.vl_bottom_fastboot),
                    color = colors.warning,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                return@DetailSurface
            }

            when (status) {
                CurrentSessionReadStatus.Disconnected -> Unit
                is CurrentSessionReadStatus.WaitingForRead -> {
                    Text(
                        text = stringResource(R.string.vl_session_read_waiting, status.sessionId, status.deviceLabel),
                        color = colors.text2,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
                is CurrentSessionReadStatus.Refreshing -> {
                    Text(
                        text = stringResource(R.string.vl_session_read_refreshing, status.sessionId, status.deviceLabel),
                        color = colors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    status.previousSnapshot?.let { historical ->
                        HistoricalSnapshotBox(
                            historical = historical,
                            caption = stringResource(
                                R.string.vl_session_historical_during_refresh,
                                formatSessionTime(historical.capturedAtMillis),
                            ),
                        )
                    }
                }
                is CurrentSessionReadStatus.RefreshFailed -> {
                    val failTime = status.failedAtMillis?.let(::formatSessionTime).orEmpty()
                    Text(
                        text = if (failTime.isNotBlank()) {
                            stringResource(R.string.vl_session_read_refresh_failed_at, status.sessionId, failTime)
                        } else {
                            stringResource(R.string.vl_session_read_refresh_failed, status.sessionId)
                        },
                        color = colors.danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 19.sp,
                    )
                    status.previousSnapshot?.let { historical ->
                        HistoricalSnapshotBox(
                            historical = historical,
                            caption = stringResource(
                                R.string.vl_session_historical_after_failure,
                                formatSessionTime(historical.capturedAtMillis),
                            ),
                        )
                    }
                    HalcyonPillButton(
                        text = stringResource(R.string.vl_open_redacted_logs),
                        onClick = onOpenDiagnosticsClick,
                        primary = false,
                    )
                }
                is CurrentSessionReadStatus.Available -> {
                    val summaryText = when (status.outcome) {
                        SessionReadOutcome.SUCCESS -> stringResource(R.string.vl_session_read_success, status.sessionId)
                        SessionReadOutcome.PARTIAL -> stringResource(
                            R.string.vl_session_read_partial,
                            status.sessionId,
                            status.succeededFields.size,
                            status.failedFields.size,
                        )
                        SessionReadOutcome.FAILED -> stringResource(
                            R.string.vl_session_read_failed,
                            status.sessionId,
                            status.failedFields.size,
                        )
                    }
                    Text(
                        text = summaryText,
                        color = colors.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    val relationText = when (status.relationToSelectedProfile) {
                        SessionProfileRelation.EXACT_MATCH -> stringResource(R.string.vl_session_relation_exact)
                        SessionProfileRelation.FIRMWARE_UNVERIFIED_MATCH -> stringResource(R.string.vl_session_relation_unverified)
                        SessionProfileRelation.POSSIBLE_MATCH -> stringResource(R.string.vl_session_relation_possible)
                        SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE -> stringResource(R.string.vl_session_relation_different)
                    }
                    val relationColor = when (status.relationToSelectedProfile) {
                        SessionProfileRelation.EXACT_MATCH -> colors.success
                        SessionProfileRelation.FIRMWARE_UNVERIFIED_MATCH,
                        SessionProfileRelation.POSSIBLE_MATCH -> colors.warning
                        SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE -> colors.danger
                    }
                    Text(
                        text = relationText,
                        color = relationColor,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )

                    if (expanded) {
                        if (status.succeededFields.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.vl_session_succeeded_items),
                                color = colors.success,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            status.succeededFields.forEach { item ->
                                AdaptiveInfoRow(item.label, item.value)
                            }
                        }
                        if (status.failedFields.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.vl_session_failed_items),
                                color = colors.danger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            status.failedFields.forEach { item ->
                                AdaptiveInfoRow(item.label, item.error.name)
                            }
                            HalcyonPillButton(
                                text = stringResource(R.string.vl_open_redacted_logs),
                                onClick = onOpenDiagnosticsClick,
                                primary = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TechArchiveTab(
    profile: VehicleLibraryProfile,
    guide: VehicleGuideDocument?,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val unconfirmed = stringResource(R.string.vl_unconfirmed)
    val androidText = buildString {
        append(profile.androidRelease ?: unconfirmed)
        profile.sdk?.let { append(" / SDK $it") }
    }
    val displayText = if (profile.displayWidth != null && profile.displayHeight != null) {
        buildString {
            append("${profile.displayWidth}×${profile.displayHeight}")
            profile.aspectRatio?.let { append(" ($it)") }
            profile.densityDpi?.let { append(" · $it dpi") }
        }
    } else if (!profile.screenInches.isNullOrBlank()) {
        "${profile.screenInches}\" ($unconfirmed)"
    } else {
        unconfirmed
    }
    val idsText = listOfNotNull(
        profile.manufacturer,
        profile.productModel,
        profile.device,
    ).joinToString(" / ").ifBlank { unconfirmed }
    val cpuRamText = listOfNotNull(profile.cpu, profile.ram).joinToString(" / ").ifBlank { unconfirmed }
    val extraFirmwareIds = remember(profile) {
        VehicleDetailStageModel.deduplicatedFirmwareIdentifiers(profile)
    }

    var sdkNoteExpanded by rememberSaveable(profile.id) { mutableStateOf(false) }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = DetailReadableMaxWidth)
                .fillMaxSize()
                .testTag("vl_archive_tab"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Group 1: Basic profile info (ID, lastUpdated, year/trim, applicable versions, generation note)
            item(key = "archive-basic-${profile.id}") {
                ArchiveGroupSurface(title = stringResource(R.string.vl_archive_group_basic)) {
                    AdaptiveInfoRow(stringResource(R.string.vl_archive_profile_id), profile.id)
                    AdaptiveInfoRow(stringResource(R.string.vl_archive_updated), profile.lastUpdated.ifBlank { unconfirmed })
                    AdaptiveInfoRow(stringResource(R.string.vl_field_year_trim), "${profile.year} · ${profile.trim}")
                    if (profile.applicableVersions.isNotBlank()) {
                        AdaptiveInfoRow(stringResource(R.string.vl_field_applicable_versions), profile.applicableVersions)
                    }
                    profile.generationNote?.takeIf(String::isNotBlank)?.let { note ->
                        WarningNoticeBox(
                            prefix = "⚠",
                            label = stringResource(R.string.vl_scope_warning_label),
                            body = note,
                        )
                    }
                    if (profile.completeness == ProfileCompleteness.INCOMPLETE && profile.missingGaps.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.vl_missing_gaps_title),
                                color = colors.warning,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            profile.missingGaps.forEach { gap ->
                                Text("• $gap", color = colors.text2, fontSize = 12.5.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.vl_read_only_notice),
                        color = colors.text3,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }

            // Group 2: System & firmware
            item(key = "archive-system-${profile.id}") {
                ArchiveGroupSurface(title = stringResource(R.string.vl_archive_group_system)) {
                    AdaptiveInfoRow(stringResource(R.string.vl_field_platform), profile.platform ?: unconfirmed)
                    AdaptiveInfoRow(stringResource(R.string.vl_field_android), androidText)
                    profile.sdkNote?.takeIf(String::isNotBlank)?.let { note ->
                        ExpandableNoteRow(
                            title = stringResource(R.string.vl_archive_sdk_note_toggle),
                            body = note,
                            expanded = sdkNoteExpanded,
                            onToggle = { sdkNoteExpanded = !sdkNoteExpanded },
                        )
                    }
                    AdaptiveInfoRow(stringResource(R.string.vl_field_abi), profile.abi ?: unconfirmed)
                    extraFirmwareIds.forEach { (key, value) ->
                        AdaptiveInfoRow(key, value)
                    }
                }
            }

            // Group 3: Hardware & storage (/data strictly separated from total storage)
            item(key = "archive-hardware-${profile.id}") {
                ArchiveGroupSurface(title = stringResource(R.string.vl_archive_group_hardware)) {
                    AdaptiveInfoRow(stringResource(R.string.vl_field_display), displayText)
                    AdaptiveInfoRow(
                        stringResource(R.string.vl_field_total_storage),
                        profile.totalStorageLabel ?: profile.storageLabel ?: unconfirmed,
                    )
                    AdaptiveInfoRow(
                        stringResource(R.string.vl_field_data_partition),
                        profile.dataPartitionLabel ?: unconfirmed,
                    )
                    Text(
                        text = stringResource(R.string.vl_archive_storage_note),
                        color = colors.text3,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    AdaptiveInfoRow(stringResource(R.string.vl_field_cpu_ram), cpuRamText)
                }
            }

            // Group 4: Device identifiers (appears strictly ONCE; USB hint explicitly marked non-unique)
            item(key = "archive-identity-${profile.id}") {
                ArchiveGroupSurface(title = stringResource(R.string.vl_archive_group_identity)) {
                    AdaptiveInfoRow(stringResource(R.string.vl_field_identifiers), idsText)
                    profile.usbHintName?.takeIf(String::isNotBlank)?.let { hint ->
                        AdaptiveInfoRow(stringResource(R.string.vl_field_usb_hint), hint)
                        Text(
                            text = stringResource(R.string.vl_archive_usb_hint_note),
                            color = colors.text3,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }

            // Markdown offline guide sections (all preserved verbatim)
            val sections = guide?.sections.orEmpty()
            if (sections.isEmpty()) {
                item(key = "guide-empty-${profile.id}") {
                    DetailSurface {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyState(title = stringResource(R.string.vl_guide_empty))
                        }
                    }
                }
            } else {
                item(key = "guide-sections-header-${profile.id}") {
                    Text(
                        text = stringResource(R.string.vl_archive_markdown_title),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp, top = 4.dp),
                    )
                }
                items(
                    items = sections,
                    key = { "${profile.id}-sec-${it.title}" },
                ) { section ->
                    DetailSurface {
                        Column(
                            modifier = Modifier.padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = section.title,
                                color = colors.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            section.blocks.forEach { block ->
                                when (block) {
                                    is VehicleGuideBlock.Paragraph -> Text(
                                        text = block.text,
                                        color = colors.text,
                                        fontSize = 14.sp,
                                        lineHeight = 22.sp,
                                    )
                                    is VehicleGuideBlock.Bullet -> Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("•", color = colors.accentText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = block.text,
                                            color = colors.text,
                                            fontSize = 14.sp,
                                            lineHeight = 22.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    is VehicleGuideBlock.Callout -> Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.surface2)
                                            .padding(10.dp),
                                    ) {
                                        Text(
                                            text = block.text,
                                            color = colors.text2,
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sources & verification log
            item(key = "sources-${profile.id}") {
                SourcesCard(sources = profile.sources)
            }
        }
    }
}

@Composable
private fun TroubleshootTab(
    profile: VehicleLibraryProfile,
    items: List<VehicleTroubleshootItem>,
    listState: LazyListState,
    onOpenDiagnosticsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    var expandedId by rememberSaveable(profile.id) { mutableStateOf(items.firstOrNull()?.id) }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = DetailReadableMaxWidth)
                .fillMaxSize()
                .testTag("vl_troubleshoot_tab"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "troubleshoot-intro-${profile.id}") {
                DetailSurface {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vl_troubleshoot_intro),
                            color = colors.text2,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.vl_open_redacted_logs),
                            onClick = onOpenDiagnosticsClick,
                            primary = true,
                        )
                    }
                }
            }

            item(key = "troubleshoot-sheet-${profile.id}") {
                DetailSurface {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        items.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(color = colors.border)
                            }
                            TroubleshootAccordionRow(
                                item = item,
                                expanded = expandedId == item.id,
                                onToggle = {
                                    expandedId = if (expandedId == item.id) null else item.id
                                },
                                onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TroubleshootAccordionRow(
    item: VehicleTroubleshootItem,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenDiagnosticsClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val stateDesc = stringResource(if (expanded) R.string.vl_state_expanded else R.string.vl_state_collapsed)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_troubleshoot_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .semantics { stateDescription = stateDesc }
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.title,
                    color = colors.text,
                    fontSize = 15.sp,
                    fontWeight = if (expanded) FontWeight.Bold else FontWeight.SemiBold,
                )
                item.errorCategory?.takeIf(String::isNotBlank)?.let { cat ->
                    Text(
                        text = cat,
                        color = colors.text3,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            Text(
                text = if (expanded) "⌃" else "⌄",
                color = colors.text2,
                fontSize = 16.sp,
            )
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 15.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StepDetailLine(stringResource(R.string.vl_troubleshoot_symptom), item.symptom)
                if (item.firstChecks.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.vl_troubleshoot_first_checks),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    item.firstChecks.forEach { check ->
                        Text("• $check", color = colors.text, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                }
                if (item.nextSteps.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.vl_troubleshoot_next_steps),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    item.nextSteps.forEach { next ->
                        Text("• $next", color = colors.text, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                }
                WarningNoticeBox(
                    prefix = "⛔",
                    label = stringResource(R.string.vl_troubleshoot_stop),
                    body = item.stopConditions,
                    danger = true,
                )
                if (item.showRedactedLogEntry) {
                    HalcyonPillButton(
                        text = stringResource(R.string.vl_open_redacted_logs),
                        onClick = onOpenDiagnosticsClick,
                        primary = true,
                        modifier = Modifier.testTag("vl_troubleshoot_logs_${item.id}"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldRecordsTab(
    profile: VehicleLibraryProfile,
    localRecords: List<LocalFieldTestRecord>,
    listState: LazyListState,
    onAddRecordClick: () -> Unit,
    onCopyFeedbackClick: () -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors

    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = DetailReadableMaxWidth)
                .fillMaxSize()
                .testTag("vl_records_tab"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Part 1: Archive verification evidence (USB & Wireless strictly separated)
            item(key = "evidence-header-${profile.id}") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.vl_evidence_section_title),
                        color = colors.text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.vl_evidence_section_hint),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            item(key = "channel-evidence-${profile.id}") {
                DetailSurface {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ChannelEvidenceRow(
                            title = stringResource(R.string.vl_evidence_usb_title),
                            evidence = profile.usbEvidence,
                        )
                        HorizontalDivider(color = colors.border)
                        ChannelEvidenceRow(
                            title = stringResource(R.string.vl_evidence_wireless_title),
                            evidence = profile.wirelessEvidence,
                        )
                        if (profile.evidenceSummary.isNotBlank()) {
                            HorizontalDivider(color = colors.border)
                            Text(
                                text = profile.evidenceSummary,
                                color = colors.text2,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            if (profile.capabilities.isNotEmpty()) {
                item(key = "cap-header-${profile.id}") {
                    Text(
                        text = stringResource(R.string.vl_evidence_pending_items),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp, top = 2.dp),
                    )
                }
                items(
                    items = profile.capabilities,
                    key = { "${profile.id}-cap-${it.id}" },
                ) { cap ->
                    CapabilityCard(cap)
                }
            }

            // Part 2: My Local Field Records (strictly separate from archive baseline)
            item(key = "local-records-header-${profile.id}") {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = colors.border)
                    Text(
                        text = stringResource(R.string.vl_local_records_title),
                        color = colors.text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.vl_local_records_hint),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HalcyonPillButton(
                            text = stringResource(R.string.vl_add_record),
                            onClick = onAddRecordClick,
                            primary = true,
                            modifier = Modifier.testTag("vl_add_record_btn"),
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.vl_copy_feedback),
                            onClick = onCopyFeedbackClick,
                            primary = false,
                            modifier = Modifier.testTag("vl_copy_feedback_btn"),
                        )
                    }
                }
            }

            if (localRecords.isEmpty()) {
                item(key = "local-records-empty-${profile.id}") {
                    DetailSurface {
                        Text(
                            text = stringResource(R.string.vl_local_records_empty),
                            color = colors.text2,
                            fontSize = 13.5.sp,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            } else {
                items(
                    items = localRecords,
                    key = { "local-${it.id}" },
                ) { record ->
                    LocalRecordCard(
                        record = record,
                        onDelete = { onDeleteRecord(record.id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelEvidenceRow(
    title: String,
    evidence: ChannelEvidence,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CapabilityStatusBadge(evidence.status)
                VersionStatusTag(evidence)
            }
        }
        if (evidence.summary.isNotBlank()) {
            Text(
                text = evidence.summary,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun DetailSurface(
    modifier: Modifier = Modifier,
    backgroundColor: Color = CarAdbTheme.colors.surface,
    borderColor: Color = CarAdbTheme.colors.border,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(DetailSheetRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .border(BorderStroke(1.dp, borderColor), shape),
    ) {
        content()
    }
}

@Composable
private fun ArchiveGroupSurface(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = CarAdbTheme.colors
    DetailSurface {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            HorizontalDivider(color = colors.border)
            content()
        }
    }
}

@Composable
private fun AdaptiveInfoRow(label: String, value: String) {
    val colors = CarAdbTheme.colors
    val stack = value.length > 26 || value.contains('\n')
    if (stack) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = colors.text2,
                fontSize = 12.5.sp,
            )
            Text(
                text = value,
                color = colors.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(0.9f),
                color = colors.text2,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
            )
            Text(
                text = value,
                modifier = Modifier.weight(1.3f),
                textAlign = TextAlign.End,
                color = colors.text,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun ExpandableNoteRow(
    title: String,
    body: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = colors.accentText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (expanded) "⌃" else "⌄",
                color = colors.text2,
                fontSize = 14.sp,
            )
        }
        if (expanded) {
            Text(
                text = body,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun WarningNoticeBox(
    prefix: String,
    label: String?,
    body: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val colors = CarAdbTheme.colors
    val fg = if (danger) colors.danger else colors.warning
    val bg = if (danger) colors.dangerContainer else colors.warningContainer
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg.copy(alpha = 0.7f))
            .border(1.dp, fg.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = "$prefix $label",
                color = fg,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = body,
                color = colors.text,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        } else {
            Text(
                text = "$prefix $body",
                color = fg,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun CollapsibleReferenceRow(
    title: String,
    badge: (@Composable () -> Unit)?,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val stateDesc = stringResource(if (expanded) R.string.vl_state_expanded else R.string.vl_state_collapsed)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .semantics { stateDescription = stateDesc }
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            badge?.invoke()
            Text(
                text = if (expanded) "⌃" else "⌄",
                color = colors.text2,
                fontSize = 16.sp,
            )
        }
        if (expanded) {
            Box(modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 14.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun RecoveryGuideBody(guide: VehicleRecoveryGuide) {
    val colors = CarAdbTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        guide.steps.forEachIndexed { idx, line ->
            Text(
                text = "${idx + 1}. $line",
                color = colors.text,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )
        }
        if (guide.verificationNote.isNotBlank()) {
            WarningNoticeBox(
                prefix = "⚠",
                label = null,
                body = guide.verificationNote,
            )
        }
    }
}

@Composable
private fun WirelessGuideBody(
    profile: VehicleLibraryProfile,
    guide: VehicleWirelessGuide,
    isRestrictedPath: Boolean,
    checkedIds: Set<String>,
    onToggleStep: (String) -> Unit,
    onGoConnectClick: () -> Unit,
    onOpenTroubleshootTab: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide.pairingPortNote.isNotBlank()) {
            StepDetailLine(stringResource(R.string.vl_wireless_pairing_port), guide.pairingPortNote)
        }
        if (guide.connectPortNote.isNotBlank()) {
            StepDetailLine(stringResource(R.string.vl_wireless_connect_port), guide.connectPortNote)
        }
        if (guide.note.isNotBlank()) {
            Text(
                text = guide.note,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
        guide.steps.forEach { step ->
            var detailsOpen by rememberSaveable(step.id) { mutableStateOf(false) }
            HorizontalDivider(color = colors.border)
            ActiveQuickStepBody(
                profile = profile,
                step = step,
                isVerifyStage = false,
                applicability = VehicleStepApplicability.APPLICABLE,
                restrictedReason = null,
                showStepTitle = true,
                checked = step.id in checkedIds,
                needsReview = false,
                detailsExpanded = detailsOpen,
                onToggleDetails = { detailsOpen = !detailsOpen },
                onToggleChecked = { onToggleStep(step.id) },
            )
        }
        if (isRestrictedPath) {
            HalcyonPillButton(
                text = stringResource(R.string.vl_action_view_troubleshoot),
                onClick = onOpenTroubleshootTab,
                primary = false,
            )
        } else if (guide.steps.isNotEmpty()) {
            HalcyonPillButton(
                text = stringResource(R.string.vl_go_connect),
                onClick = onGoConnectClick,
                primary = true,
            )
        }
    }
}

@Composable
private fun ReadOnlyCommandsBody(
    commands: List<String>,
    onCopyCommand: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.vl_readonly_cmds_hint),
            color = colors.text2,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
        commands.forEach { cmd ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = cmd,
                    modifier = Modifier.weight(1f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    color = colors.text,
                )
                HalcyonPillButton(
                    text = stringResource(R.string.vl_copy_cmd_btn),
                    onClick = { onCopyCommand(cmd) },
                    primary = false,
                )
            }
        }
    }
}

@Composable
private fun HistoricalSnapshotBox(
    historical: HistoricalReadSnapshot,
    caption: String,
) {
    val colors = CarAdbTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.warningContainer.copy(alpha = 0.65f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = caption,
            color = colors.warning,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        historical.succeededFields.take(4).forEach { item ->
            AdaptiveInfoRow(item.label, item.value)
        }
    }
}

private fun formatSessionTime(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}

@Composable
private fun ReviewBanner(
    reviewCount: Int,
    obsoleteCount: Int,
    onMarkReviewed: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    DetailSurface(
        borderColor = colors.warning.copy(alpha = 0.5f),
        backgroundColor = colors.warningContainer.copy(alpha = 0.55f),
        modifier = Modifier.testTag("vl_review_banner"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "⚠ ${stringResource(R.string.vl_steps_review_warning, reviewCount, obsoleteCount)}",
                color = colors.text,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            HalcyonPillButton(
                text = stringResource(R.string.vl_steps_mark_reviewed),
                onClick = onMarkReviewed,
                primary = true,
            )
        }
    }
}

@Composable
private fun StepDetailLine(
    label: String,
    value: String,
    highlightColor: Color? = null,
) {
    val colors = CarAdbTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = highlightColor ?: colors.text2,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            color = colors.text,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcesCard(sources: List<VehicleSourceRef>) {
    val colors = CarAdbTheme.colors
    val uriHandler = LocalUriHandler.current
    DetailSurface {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.vl_sources_title),
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            HorizontalDivider(color = colors.border)
            sources.forEachIndexed { idx, source ->
                if (idx > 0) HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = source.title,
                            modifier = Modifier.weight(1f),
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        val safeUrl = source.url?.takeIf(VehicleLibraryValidator::isSafeExternalHttpsUrl)
                        if (safeUrl != null) {
                            HalcyonPillButton(
                                text = stringResource(R.string.vl_open_source),
                                onClick = { uriHandler.openUri(safeUrl) },
                                primary = false,
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        source.date?.takeIf(String::isNotBlank)?.let {
                            Text(stringResource(R.string.vl_cap_date, it), color = colors.text2, fontSize = 12.sp)
                        }
                        source.checkedDate?.takeIf(String::isNotBlank)?.let {
                            Text(stringResource(R.string.vl_source_checked_date, it), color = colors.text2, fontSize = 12.sp)
                        }
                        if (source.isSingleSource) {
                            StatusTag(
                                text = stringResource(R.string.vl_source_single_badge),
                                color = colors.warning,
                            )
                        }
                    }
                    source.applicableFirmware?.takeIf(String::isNotBlank)?.let {
                        Text(stringResource(R.string.vl_source_firmware, it), color = colors.text2, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                    source.provenSteps?.takeIf(String::isNotBlank)?.let {
                        Text(stringResource(R.string.vl_source_proven, it), color = colors.text2, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                    source.conflictNote?.takeIf(String::isNotBlank)?.let {
                        Text(stringResource(R.string.vl_source_conflict, it), color = colors.warning, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                    source.licenseNote?.takeIf(String::isNotBlank)?.let {
                        Text(it, color = colors.text3, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityCard(capability: VehicleCapability) {
    val colors = CarAdbTheme.colors
    DetailSurface {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = capability.name,
                    modifier = Modifier.weight(1f),
                    color = colors.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                CapabilityStatusBadge(capability.status)
            }
            if (capability.source.isNotBlank()) {
                Text(stringResource(R.string.vl_cap_source, capability.source), color = colors.text2, fontSize = 12.5.sp)
            }
            capability.tool?.takeIf(String::isNotBlank)?.let {
                Text(stringResource(R.string.vl_cap_tool, it), color = colors.text2, fontSize = 12.5.sp)
            }
            capability.date?.takeIf(String::isNotBlank)?.let {
                Text(stringResource(R.string.vl_cap_date, it), color = colors.text2, fontSize = 12.5.sp)
            }
            capability.note?.takeIf(String::isNotBlank)?.let {
                Text(it, color = colors.text, fontSize = 13.5.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun LocalRecordCard(
    record: LocalFieldTestRecord,
    onDelete: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    DetailSurface(modifier = Modifier.testTag("vl_local_record_${record.id}")) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = record.capabilityName,
                    modifier = Modifier.weight(1f),
                    color = colors.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                CapabilityStatusBadge(record.status)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = listOfNotNull(
                        record.date.takeIf(String::isNotBlank),
                        record.toolVersion.takeIf(String::isNotBlank),
                    ).joinToString(" · "),
                    modifier = Modifier.weight(1f),
                    color = colors.text2,
                    fontSize = 12.5.sp,
                )
                HalcyonPillButton(
                    text = stringResource(R.string.vl_delete_record),
                    onClick = onDelete,
                    danger = true,
                    modifier = Modifier.testTag("vl_delete_record_${record.id}"),
                )
            }
            if (record.note.isNotBlank()) {
                Text(record.note, color = colors.text, fontSize = 13.5.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun ResetProgressConfirmDialog(
    profileTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(BorderStroke(1.dp, colors.border), shape)
                .padding(20.dp)
                .testTag("vl_reset_confirm_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.vl_reset_confirm_title),
                color = colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.vl_reset_confirm_message, profileTitle),
                color = colors.text2,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HalcyonPillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    primary = false,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vl_reset_cancel_btn"),
                )
                HalcyonPillButton(
                    text = stringResource(R.string.vl_reset_confirm_action),
                    onClick = onConfirm,
                    danger = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vl_reset_confirm_btn"),
                )
            }
        }
    }
}

@Composable
private fun FullTitleDialog(
    profile: VehicleLibraryProfile,
    onDismiss: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(BorderStroke(1.dp, colors.border), shape)
                .padding(20.dp)
                .testTag("vl_full_title_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.vl_full_title_dialog_title),
                color = colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = profile.displayTitle,
                color = colors.text,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (profile.applicableVersions.isNotBlank()) {
                Text(
                    text = profile.applicableVersions,
                    color = colors.text2,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
            HalcyonPillButton(
                text = stringResource(R.string.action_confirm),
                onClick = onDismiss,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun rememberVerifySummaryCopy(): VehicleVerifySummaryCopy {
    val fallbackOs = stringResource(R.string.vl_verify_fallback_os)
    val checkIncomplete = stringResource(R.string.vl_verify_check_incomplete)
    val checkBranchSuffix = stringResource(R.string.vl_verify_check_branch_suffix)
    val checkTarget = stringResource(R.string.vl_verify_check_target)
    val checkGeneric = stringResource(R.string.vl_verify_check_generic)
    val sentenceWithMenu = stringResource(R.string.vl_verify_sentence_with_menu)
    val sentencePlain = stringResource(R.string.vl_verify_sentence_plain)
    val exclusionNotApplicable = stringResource(R.string.vl_verify_exclusion_not_applicable)
    val exclusionIncompletePrefix = stringResource(R.string.vl_verify_exclusion_incomplete_prefix)
    val exclusionIncompleteDefault = stringResource(R.string.vl_verify_exclusion_incomplete_default)
    val exclusionAdbModeRequired = stringResource(R.string.vl_verify_exclusion_adb_mode_required)
    val thisModel = stringResource(R.string.vl_verify_this_model)
    val stopDefault = stringResource(R.string.vl_verify_stop_default)
    val stopWithParkingPrefix = stringResource(R.string.vl_verify_stop_with_parking_prefix)
    return remember(
        fallbackOs,
        checkIncomplete,
        checkBranchSuffix,
        checkTarget,
        checkGeneric,
        sentenceWithMenu,
        sentencePlain,
        exclusionNotApplicable,
        exclusionIncompletePrefix,
        exclusionIncompleteDefault,
        exclusionAdbModeRequired,
        thisModel,
        stopDefault,
        stopWithParkingPrefix,
    ) {
        VehicleVerifySummaryCopy(
            fallbackOs = fallbackOs,
            checkIncompleteFormat = checkIncomplete,
            checkBranchSuffixFormat = checkBranchSuffix,
            checkTargetFormat = checkTarget,
            checkGeneric = checkGeneric,
            sentenceWithMenuFormat = sentenceWithMenu,
            sentencePlainFormat = sentencePlain,
            exclusionNotApplicableFormat = exclusionNotApplicable,
            exclusionIncompletePrefixFormat = exclusionIncompletePrefix,
            exclusionIncompleteDefault = exclusionIncompleteDefault,
            exclusionAdbModeRequired = exclusionAdbModeRequired,
            thisModelLabel = thisModel,
            stopDefault = stopDefault,
            stopWithParkingPrefixFormat = stopWithParkingPrefix,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddFieldRecordDialog(
    onDismiss: () -> Unit,
    onSave: (String, CapabilityStatus, String, String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val lightNavIcons = MiuixTheme.colorScheme.background.luminance() > 0.5f
    val windowHeightDp = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp()
    }
    val isShortScreen = windowHeightDp < 420.dp
    var capabilityName by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf(CapabilityStatus.OBSERVED) }
    var toolVersion by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val sensitive = VehicleLibraryValidator.containsSensitiveData(capabilityName) ||
        VehicleLibraryValidator.containsSensitiveData(toolVersion) ||
        VehicleLibraryValidator.containsSensitiveData(note)
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
            if (dialogWindow != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    dialogWindow.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView).apply {
                    // Status bar sits over dark dimmed hero -> keep light icons readable.
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = lightNavIcons
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = if (isShortScreen) 4.dp else 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val pinActions = maxHeight >= 180.dp
            val actionButtons = @Composable {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HalcyonPillButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                        primary = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vl_record_cancel_btn"),
                    )
                    HalcyonPillButton(
                        text = stringResource(R.string.vl_dialog_save),
                        onClick = { onSave(capabilityName, status, toolVersion, note) },
                        primary = true,
                        enabled = capabilityName.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vl_record_save_btn"),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(shape)
                    .background(colors.surface)
                    .border(BorderStroke(1.dp, colors.border), shape)
                    .testTag("vl_add_record_dialog"),
            ) {
                // Keep title and all three TextFields mounted in a single stable scrollable
                // container so IME inset transitions never tear down active focus or InputConnection.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(
                            horizontal = 16.dp,
                            vertical = if (isShortScreen) 8.dp else 14.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (isShortScreen) 6.dp else 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vl_dialog_add_title),
                        color = colors.text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    TextField(
                        value = capabilityName,
                        onValueChange = { capabilityName = it.take(48) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vl_record_capability_input"),
                        label = stringResource(R.string.vl_dialog_capability),
                        singleLine = true,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CapabilityStatus.entries.forEach { option ->
                            FilterPill(
                                label = stringResource(option.labelRes()),
                                selected = status == option,
                                onClick = { status = option },
                            )
                        }
                    }
                    TextField(
                        value = toolVersion,
                        onValueChange = { toolVersion = it.take(48) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vl_record_tool_input"),
                        label = stringResource(R.string.vl_dialog_tool),
                        singleLine = true,
                    )
                    TextField(
                        value = note,
                        onValueChange = { note = it.take(240) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vl_record_note_input"),
                        label = stringResource(R.string.vl_dialog_note),
                        minLines = if (isShortScreen) 1 else 2,
                        maxLines = if (isShortScreen) 2 else 4,
                    )
                    if (sensitive) {
                        Text(
                            text = stringResource(R.string.vl_dialog_sensitive_warn),
                            color = colors.warning,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    if (!pinActions) {
                        Spacer(Modifier.height(2.dp))
                        actionButtons()
                    }
                }
                if (pinActions) {
                    HorizontalDivider(color = colors.border)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = if (isShortScreen) 6.dp else 10.dp),
                    ) {
                        actionButtons()
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChannelStatusTag(
    channelLabel: String,
    status: CapabilityStatus,
) {
    val color = status.badgeColor()
    StatusTag(
        text = "$channelLabel：${stringResource(status.labelRes())}",
        color = color,
    )
}

@Composable
private fun VersionStatusTag(evidence: ChannelEvidence) {
    val colors = CarAdbTheme.colors
    when (evidence.versionStatus) {
        VersionApplicabilityStatus.APPLICABLE -> Unit
        VersionApplicabilityStatus.VERSION_MISMATCH_RISK -> StatusTag(
            text = stringResource(R.string.vl_version_mismatch_badge),
            color = colors.warning,
        )
        VersionApplicabilityStatus.OBSOLETE_OR_OTA_RESTRICTED -> StatusTag(
            text = stringResource(R.string.vl_version_obsolete_badge),
            color = colors.danger,
        )
    }
}

@Composable
internal fun CapabilityStatusBadge(status: CapabilityStatus) {
    StatusTag(text = stringResource(status.labelRes()), color = status.badgeColor())
}

@Composable
private fun CapabilityStatus.badgeColor(): Color = when (this) {
    CapabilityStatus.VERIFIED -> Success
    CapabilityStatus.OBSERVED -> MiuixTheme.colorScheme.primary
    CapabilityStatus.REPORTED -> Warning
    CapabilityStatus.FAILED -> MiuixTheme.colorScheme.error
    CapabilityStatus.UNKNOWN -> MiuixTheme.colorScheme.onSurfaceVariantSummary
}

@Composable
internal fun StatusTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = color,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}

@Composable
internal fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val bg = if (selected) colors.accentContainer else colors.surface2
    val fg = if (selected) colors.accentText else colors.text
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

internal fun CapabilityStatus.labelRes(): Int = when (this) {
    CapabilityStatus.UNKNOWN -> R.string.vl_status_badge_unknown
    CapabilityStatus.REPORTED -> R.string.vl_status_badge_reported
    CapabilityStatus.OBSERVED -> R.string.vl_status_badge_observed
    CapabilityStatus.VERIFIED -> R.string.vl_status_badge_verified
    CapabilityStatus.FAILED -> R.string.vl_status_badge_failed
}

internal fun StepActor.labelRes(): Int = when (this) {
    StepActor.VEHICLE -> R.string.vl_actor_vehicle
    StepActor.PHONE_OR_TABLET -> R.string.vl_actor_phone
    StepActor.BOTH -> R.string.vl_actor_both
    StepActor.CARADB -> R.string.vl_actor_caradb
}
