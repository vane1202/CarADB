package com.sky22333.skyadb.ui.vehicle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.CarAdbCard
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.HalcyonCompactTopBar
import com.sky22333.skyadb.ui.components.HalcyonCurvedHeroBackdrop
import com.sky22333.skyadb.ui.components.HalcyonFilterChip
import com.sky22333.skyadb.ui.components.HalcyonHeroFrostedPill
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusBarSpacer
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.ui.theme.Success
import com.sky22333.skyadb.ui.theme.Warning
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.ProfileCompleteness
import com.sky22333.skyadb.vehicle.library.UnknownVehicleReadOnlyGuide
import com.sky22333.skyadb.vehicle.library.VehicleBrandSelection
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleMatchKind
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import com.sky22333.skyadb.vehicle.library.VehicleStatusFilter
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VehicleLibraryScreen(
    bottomPadding: Dp = 0.dp,
    initialProfileId: String? = null,
    initialStepId: String? = null,
    initialTab: Int? = null,
    onInitialProfileConsumed: () -> Unit = {},
    narrowDetailOpen: Boolean? = null,
    onNarrowDetailVisibleChanged: (Boolean) -> Unit = {},
    onGoConnectClick: (profileId: String, profileTitle: String, fromStepId: String?) -> Unit = { _, _, _ -> },
    onOpenDeviceClick: () -> Unit = {},
    onOpenLaunchersClick: () -> Unit = {},
    onOpenDiagnosticsClick: () -> Unit = {},
    viewModel: VehicleLibraryViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var internalNarrowOpen by rememberSaveable { mutableStateOf(false) }
    var activeReturnStepId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnAnchorNonce by rememberSaveable { mutableIntStateOf(0) }
    val effectiveNarrowOpen = narrowDetailOpen ?: internalNarrowOpen

    fun setNarrowOpen(open: Boolean) {
        internalNarrowOpen = open
        onNarrowDetailVisibleChanged(open)
    }

    LaunchedEffect(initialProfileId, initialStepId, initialTab, uiState.profiles, uiState.loading) {
        if (initialProfileId.isNullOrBlank() || uiState.loading) return@LaunchedEffect
        val found = viewModel.selectProfile(
            profileId = initialProfileId,
            recordRecent = true,
            targetTab = initialTab,
        )
        if (found) {
            activeReturnStepId = initialStepId
            returnAnchorNonce += 1
            setNarrowOpen(true)
        } else {
            // Missing profile falls back safely to the list rather than opening a wrong vehicle.
            activeReturnStepId = null
            setNarrowOpen(false)
        }
        onInitialProfileConsumed()
    }

    VehicleLibraryContent(
        uiState = uiState,
        bottomPadding = bottomPadding,
        narrowDetailOpen = effectiveNarrowOpen,
        onNarrowDetailOpenChange = ::setNarrowOpen,
        returnAnchorStepId = activeReturnStepId,
        returnAnchorNonce = returnAnchorNonce,
        onReturnAnchorConsumed = { activeReturnStepId = null },
        onQueryChanged = viewModel::onQueryChanged,
        onBrandSelectionChanged = viewModel::onBrandSelectionChanged,
        onStatusFilterChanged = viewModel::onStatusFilterChanged,
        onFavoritesOnlyChanged = viewModel::onFavoritesOnlyChanged,
        onClearFilters = viewModel::clearFilters,
        onSelectProfile = { id ->
            activeReturnStepId = null
            viewModel.selectProfile(id, recordRecent = true)
        },
        onDetailTabSelected = viewModel::onDetailTabSelected,
        onDetailReadingStateChanged = viewModel::onDetailReadingStateChanged,
        onFieldRecordDraftChanged = viewModel::onFieldRecordDraftChanged,
        onToggleFavorite = viewModel::toggleFavorite,
        onGoConnectClick = { profile, stepId ->
            onGoConnectClick(profile.id, profile.displayTitle, stepId)
        },
        onToggleStep = viewModel::toggleStepChecked,
        onSelectBranch = viewModel::selectBranch,
        onMarkStepsReviewed = viewModel::acknowledgeStepsReviewed,
        onResetSteps = viewModel::resetStepChecks,
        onAddFieldRecord = viewModel::addFieldRecord,
        onDeleteFieldRecord = viewModel::deleteFieldRecord,
        onOpenDeviceClick = onOpenDeviceClick,
        onOpenLaunchersClick = onOpenLaunchersClick,
        onOpenDiagnosticsClick = onOpenDiagnosticsClick,
    )
}

@Composable
internal fun VehicleLibraryContent(
    uiState: VehicleLibraryUiState,
    bottomPadding: Dp = 0.dp,
    narrowDetailOpen: Boolean = false,
    onNarrowDetailOpenChange: (Boolean) -> Unit = {},
    returnAnchorStepId: String? = null,
    returnAnchorNonce: Int = 0,
    onReturnAnchorConsumed: () -> Unit = {},
    onQueryChanged: (String) -> Unit,
    onBrandSelectionChanged: (VehicleBrandSelection) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onDetailTabSelected: (Int) -> Unit = {},
    onDetailReadingStateChanged: ((String, VehicleDetailReadingState) -> Unit)? = null,
    onFieldRecordDraftChanged: ((String, FieldRecordDraftState?) -> Unit)? = null,
    onToggleFavorite: (String) -> Unit,
    onGoConnectClick: (VehicleLibraryProfile, String?) -> Unit,
    onToggleStep: (VehicleLibraryProfile, String) -> Unit,
    onSelectBranch: (String, String, String) -> Unit = { _, _, _ -> },
    onMarkStepsReviewed: (VehicleLibraryProfile) -> Unit,
    onResetSteps: (VehicleLibraryProfile) -> Unit,
    onAddFieldRecord: (String, String, CapabilityStatus, String, String) -> Unit,
    onDeleteFieldRecord: (String) -> Unit,
    onOpenDeviceClick: () -> Unit = {},
    onOpenLaunchersClick: () -> Unit = {},
    onOpenDiagnosticsClick: () -> Unit = {},
) {
    val colors = CarAdbTheme.colors
    // Hoisted above single/two-pane breakpoint so resizing (390 <-> 700, 679 <-> 680) and
    // narrow back navigation preserve exact list & detail scroll/stage/step state per profile.
    val listState = rememberLazyListState()
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    val localReadingStates = remember { mutableStateMapOf<String, VehicleDetailReadingState>() }
    val localFieldRecordDrafts = remember { mutableStateMapOf<String, FieldRecordDraftState>() }
    val detailTabListStatesByProfile = remember { mutableMapOf<String, List<LazyListState>>() }

    fun readingStateFor(profileId: String): VehicleDetailReadingState? =
        uiState.detailReadingStates[profileId] ?: localReadingStates[profileId]

    fun updateReadingState(profileId: String, next: VehicleDetailReadingState) {
        localReadingStates[profileId] = next
        onDetailReadingStateChanged?.invoke(profileId, next)
    }

    fun fieldRecordDraftFor(profileId: String): FieldRecordDraftState =
        uiState.detailFieldRecordDrafts[profileId]
            ?: localFieldRecordDrafts[profileId]
            ?: FieldRecordDraftState()

    fun updateFieldRecordDraft(profileId: String, next: FieldRecordDraftState?) {
        if (next == null || (!next.isOpen && next.isEmpty)) {
            localFieldRecordDrafts.remove(profileId)
            onFieldRecordDraftChanged?.invoke(profileId, null)
        } else {
            localFieldRecordDrafts[profileId] = next
            onFieldRecordDraftChanged?.invoke(profileId, next)
        }
    }

    fun openAddRecordDialog(profileId: String) {
        val current = fieldRecordDraftFor(profileId)
        updateFieldRecordDraft(profileId, current.copy(isOpen = true))
        onNarrowDetailOpenChange(true)
    }

    fun tabListStatesFor(profileId: String): List<LazyListState> {
        return detailTabListStatesByProfile.getOrPut(profileId) {
            val saved = readingStateFor(profileId)?.tabScrollPositions.orEmpty()
            List(4) { tabIdx ->
                val (idx, offset) = saved[tabIdx] ?: (0 to 0)
                LazyListState(firstVisibleItemIndex = idx, firstVisibleItemScrollOffset = offset)
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("vehicle_library_root")
            .padding(bottom = bottomPadding),
    ) {
        val availableWidth = maxWidth
        val isWide = availableWidth >= 680.dp && maxHeight >= 420.dp
        val selectedProfile = uiState.selectedProfile
        val selectedDraft = selectedProfile?.let { fieldRecordDraftFor(it.id) }
        val showNarrowDetail = !isWide &&
            selectedProfile != null &&
            (narrowDetailOpen || selectedDraft?.isOpen == true)

        val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
        NavigationBackHandler(
            state = backState,
            isBackEnabled = showNarrowDetail,
            onBackCompleted = { onNarrowDetailOpenChange(false) },
        )

        Column(modifier = Modifier.fillMaxSize()) {
            if (isWide) {
                HalcyonCompactTopBar(
                    title = stringResource(R.string.vl_title),
                    subtitle = stringResource(
                        R.string.vl_subtitle_summary,
                        uiState.profiles.size,
                        uiState.availableBrands.size,
                    ),
                    actions = {
                        HalcyonHeroFrostedPill(
                            text = stringResource(R.string.vl_launchers_entry),
                            onClick = onOpenLaunchersClick,
                        )
                    },
                )
                val listWeight = if (availableWidth < 760.dp) 0.38f else 0.42f
                val detailWeight = 1f - listWeight
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    VehicleLibraryListPane(
                        uiState = uiState,
                        listState = listState,
                        showCurvedHero = false,
                        filtersExpanded = filtersExpanded,
                        onFiltersExpandedChange = { filtersExpanded = it },
                        highlightSelectedId = uiState.selectedProfileId,
                        onQueryChanged = onQueryChanged,
                        onBrandSelectionChanged = onBrandSelectionChanged,
                        onStatusFilterChanged = onStatusFilterChanged,
                        onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                        onClearFilters = onClearFilters,
                        onSelectProfile = { id ->
                            onSelectProfile(id)
                            onNarrowDetailOpenChange(true)
                        },
                        onToggleFavorite = onToggleFavorite,
                        onOpenLaunchersClick = onOpenLaunchersClick,
                        modifier = Modifier
                            .weight(listWeight)
                            .fillMaxHeight(),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(colors.border),
                    )
                    val selected = uiState.selectedProfile
                    if (selected != null) {
                        VehicleDetailPane(
                            profile = selected,
                            guide = uiState.selectedGuide,
                            localState = uiState.localState,
                            selectedTab = uiState.selectedDetailTab,
                            onTabSelected = onDetailTabSelected,
                            sessionReadStatus = uiState.sessionReadStatus,
                            sessionKind = uiState.sessionKind,
                            readingState = readingStateFor(selected.id),
                            onReadingStateChanged = { next -> updateReadingState(selected.id, next) },
                            tabListStates = tabListStatesFor(selected.id),
                            returnAnchorStepId = returnAnchorStepId,
                            returnAnchorNonce = returnAnchorNonce,
                            onReturnAnchorConsumed = onReturnAnchorConsumed,
                            showBackButton = false,
                            applyStatusBarPadding = false,
                            onBackClick = null,
                            onToggleFavorite = { onToggleFavorite(selected.id) },
                            onGoConnectClick = { stepId -> onGoConnectClick(selected, stepId) },
                            onOpenDeviceClick = onOpenDeviceClick,
                            onToggleStep = { stepId -> onToggleStep(selected, stepId) },
                            onSelectBranch = { groupId, branchId -> onSelectBranch(selected.id, groupId, branchId) },
                            onMarkStepsReviewed = { onMarkStepsReviewed(selected) },
                            onResetSteps = { onResetSteps(selected) },
                            onOpenAddRecordDialog = { openAddRecordDialog(selected.id) },
                            onDeleteFieldRecord = onDeleteFieldRecord,
                            onOpenLaunchersClick = onOpenLaunchersClick,
                            onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                            modifier = Modifier
                                .weight(detailWeight)
                                .fillMaxHeight(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(detailWeight)
                                .fillMaxHeight()
                                .padding(AppDimens.ScreenPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(title = stringResource(R.string.vl_select_hint))
                        }
                    }
                }
            } else if (showNarrowDetail) {
                val selected = checkNotNull(selectedProfile)
                VehicleDetailPane(
                    profile = selected,
                    guide = uiState.selectedGuide,
                    localState = uiState.localState,
                    selectedTab = uiState.selectedDetailTab,
                    onTabSelected = onDetailTabSelected,
                    sessionReadStatus = uiState.sessionReadStatus,
                    sessionKind = uiState.sessionKind,
                    readingState = readingStateFor(selected.id),
                    onReadingStateChanged = { next -> updateReadingState(selected.id, next) },
                    tabListStates = tabListStatesFor(selected.id),
                    returnAnchorStepId = returnAnchorStepId,
                    returnAnchorNonce = returnAnchorNonce,
                    onReturnAnchorConsumed = onReturnAnchorConsumed,
                    showBackButton = true,
                    applyStatusBarPadding = true,
                    onBackClick = { onNarrowDetailOpenChange(false) },
                    onToggleFavorite = { onToggleFavorite(selected.id) },
                    onGoConnectClick = { stepId -> onGoConnectClick(selected, stepId) },
                    onOpenDeviceClick = onOpenDeviceClick,
                    onToggleStep = { stepId -> onToggleStep(selected, stepId) },
                    onSelectBranch = { groupId, branchId -> onSelectBranch(selected.id, groupId, branchId) },
                    onMarkStepsReviewed = { onMarkStepsReviewed(selected) },
                    onResetSteps = { onResetSteps(selected) },
                    onOpenAddRecordDialog = { openAddRecordDialog(selected.id) },
                    onDeleteFieldRecord = onDeleteFieldRecord,
                    onOpenLaunchersClick = onOpenLaunchersClick,
                    onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                HalcyonStatusBarSpacer()
                VehicleLibraryListPane(
                    uiState = uiState,
                    listState = listState,
                    showCurvedHero = true,
                    filtersExpanded = filtersExpanded,
                    onFiltersExpandedChange = { filtersExpanded = it },
                    highlightSelectedId = null,
                    onQueryChanged = onQueryChanged,
                    onBrandSelectionChanged = onBrandSelectionChanged,
                    onStatusFilterChanged = onStatusFilterChanged,
                    onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                    onClearFilters = onClearFilters,
                    onSelectProfile = { id ->
                        onSelectProfile(id)
                        onNarrowDetailOpenChange(true)
                    },
                    onToggleFavorite = onToggleFavorite,
                    onOpenLaunchersClick = onOpenLaunchersClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }

        // Mounted outside the single/two-pane branches so crossing 679 <-> 680, 390 <-> 700,
        // 1200x800 <-> 390x844, or rotating keeps the same Dialog window, TextFields, focus,
        // and in-memory draft intact per profileId without auto-saving or leaking across profiles.
        val activeDialogProfile = if (isWide || showNarrowDetail) selectedProfile else null
        val activeDialogDraft = activeDialogProfile?.let { fieldRecordDraftFor(it.id) }
        if (activeDialogProfile != null && activeDialogDraft?.isOpen == true) {
            key(activeDialogProfile.id) {
                AddFieldRecordDialog(
                    draft = activeDialogDraft,
                    onDraftChange = { updated ->
                        updateFieldRecordDraft(activeDialogProfile.id, updated)
                    },
                    onDismiss = {
                        updateFieldRecordDraft(activeDialogProfile.id, null)
                    },
                    onSave = { cap, status, tool, note ->
                        if (activeDialogDraft.isOpen && cap.isNotBlank()) {
                            updateFieldRecordDraft(activeDialogProfile.id, null)
                            onAddFieldRecord(activeDialogProfile.id, cap, status, tool, note)
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleLibraryListPane(
    uiState: VehicleLibraryUiState,
    listState: LazyListState,
    showCurvedHero: Boolean,
    filtersExpanded: Boolean,
    onFiltersExpandedChange: (Boolean) -> Unit,
    highlightSelectedId: String?,
    onQueryChanged: (String) -> Unit,
    onBrandSelectionChanged: (VehicleBrandSelection) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenLaunchersClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    var showUnknownHelp by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .background(colors.bg)
            .testTag("vl_list_pane"),
        contentPadding = PaddingValues(
            top = if (showCurvedHero) 0.dp else 10.dp,
            bottom = AppDimens.ScreenPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Compact Curved Hero (title shown ONCE, never truncated at 320dp @ 1.3x) + Overlapping Search & Collapsible Filters Panel
        item(key = "search-and-filters") {
            if (showCurvedHero) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HalcyonCurvedHeroBackdrop(height = 128.dp)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.vl_title),
                                    color = colors.onHero,
                                    fontSize = 19.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                HalcyonHeroFrostedPill(
                                    text = stringResource(R.string.vl_launchers_entry),
                                    onClick = onOpenLaunchersClick,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HalcyonStatusPill(
                                    text = stringResource(R.string.vl_offline_badge),
                                    foregroundColor = Color(0xFF4AE8BC),
                                    backgroundColor = Color(0x2A00C896),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.vl_subtitle_summary,
                                        uiState.profiles.size,
                                        uiState.availableBrands.size,
                                    ),
                                    color = colors.onHeroSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        VehicleFilterPanel(
                            uiState = uiState,
                            filtersExpanded = filtersExpanded,
                            onFiltersExpandedChange = onFiltersExpandedChange,
                            onQueryChanged = onQueryChanged,
                            onBrandSelectionChanged = onBrandSelectionChanged,
                            onStatusFilterChanged = onStatusFilterChanged,
                            onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                            onClearFilters = onClearFilters,
                            onSelectProfile = onSelectProfile,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            } else {
                VehicleFilterPanel(
                    uiState = uiState,
                    filtersExpanded = filtersExpanded,
                    onFiltersExpandedChange = onFiltersExpandedChange,
                    onQueryChanged = onQueryChanged,
                    onBrandSelectionChanged = onBrandSelectionChanged,
                    onStatusFilterChanged = onStatusFilterChanged,
                    onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                    onClearFilters = onClearFilters,
                    onSelectProfile = onSelectProfile,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }

        if (uiState.loading) {
            item(key = "loading") {
                CarAdbCard(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = stringResource(R.string.vl_loading),
                            style = MiuixTheme.textStyles.footnote1,
                            color = colors.text2,
                        )
                    }
                }
            }
        }

        if (uiState.loadWarnings.isNotEmpty()) {
            item(key = "warnings") {
                CarAdbCard(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    borderColor = Warning.copy(alpha = 0.5f),
                ) {
                    Text(
                        text = stringResource(R.string.vl_warning_banner, uiState.loadWarnings.size),
                        style = MiuixTheme.textStyles.footnote1,
                        color = Warning,
                    )
                }
            }
        }

        if (!uiState.loading && uiState.filteredProfiles.isEmpty()) {
            item(key = "empty") {
                HalcyonRecessedPanel(
                    title = stringResource(R.string.vl_empty_panel_title),
                    meta = stringResource(R.string.vl_empty_panel_meta),
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    CarAdbCard {
                        EmptyState(
                            title = stringResource(R.string.vl_empty_title),
                            message = stringResource(R.string.vl_empty_message),
                            actionLabel = if (uiState.hasActiveFilter) stringResource(R.string.vl_clear_filters) else null,
                            onAction = if (uiState.hasActiveFilter) onClearFilters else null,
                        )
                    }
                    UnknownVehicleHelpCard(
                        expanded = true,
                        onToggle = { showUnknownHelp = !showUnknownHelp },
                    )
                }
            }
        } else {
            item(key = "profiles-header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vl_result_list_title),
                        color = colors.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.vl_result_list_count, uiState.filteredProfiles.size),
                        color = colors.text3,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            items(
                items = uiState.filteredProfiles,
                key = { it.id },
            ) { profile ->
                VehicleProfileCard(
                    profile = profile,
                    selected = profile.id == highlightSelectedId,
                    isFavorite = profile.id in uiState.localState.favoriteIds,
                    onClick = { onSelectProfile(profile.id) },
                    onToggleFavorite = { onToggleFavorite(profile.id) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }

            val recentProfiles = if (!uiState.hasActiveFilter) {
                uiState.localState.recentViews.mapNotNull { entry ->
                    uiState.profiles.firstOrNull { it.id == entry.profileId }
                }
            } else emptyList()

            if (recentProfiles.isNotEmpty()) {
                item(key = "recent-section") {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.vl_recent_title),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            recentProfiles.take(5).forEach { profile ->
                                HalcyonFilterChip(
                                    label = "${profile.id} ${profile.model}",
                                    selected = false,
                                    onClick = { onSelectProfile(profile.id) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "unknown-vehicle-help") {
                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                    UnknownVehicleHelpCard(
                        expanded = showUnknownHelp,
                        onToggle = { showUnknownHelp = !showUnknownHelp },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleFilterPanel(
    uiState: VehicleLibraryUiState,
    filtersExpanded: Boolean,
    onFiltersExpandedChange: (Boolean) -> Unit,
    onQueryChanged: (String) -> Unit,
    onBrandSelectionChanged: (VehicleBrandSelection) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val activeChipCount = (if (uiState.brandSelection != VehicleBrandSelection.All) 1 else 0) +
        (if (uiState.statusFilter != VehicleStatusFilter.ALL) 1 else 0) +
        (if (uiState.favoritesOnly) 1 else 0)

    HalcyonRecessedPanel(
        title = stringResource(R.string.vl_search_panel_title),
        meta = stringResource(R.string.vl_result_count, uiState.filteredProfiles.size, uiState.profiles.size),
        modifier = modifier,
    ) {
        if (uiState.deviceMatch !is VehicleMatchResult.Disconnected) {
            DeviceMatchBanner(
                matchResult = uiState.deviceMatch,
                onOpenProfile = onSelectProfile,
            )
        }

        CarAdbCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    value = uiState.query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vl_search_input"),
                    label = stringResource(R.string.vl_search_label),
                    singleLine = true,
                    trailingIcon = if (uiState.query.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { onQueryChanged("") },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Close,
                                    contentDescription = stringResource(R.string.vl_clear_search),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else null,
                )

                // Compact filter summary row (collapsed by default so first profile stays visible on 320x640 @ 1.3x)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    val toggleText = when {
                        filtersExpanded -> stringResource(R.string.vl_filter_collapse)
                        activeChipCount > 0 -> stringResource(R.string.vl_filter_toggle_active, activeChipCount)
                        else -> stringResource(R.string.vl_filter_toggle)
                    }
                    HalcyonPillButton(
                        text = toggleText,
                        onClick = { onFiltersExpandedChange(!filtersExpanded) },
                        primary = filtersExpanded || activeChipCount > 0,
                        modifier = Modifier.testTag("vl_filter_toggle"),
                    )
                    if (uiState.hasActiveFilter) {
                        HalcyonPillButton(
                            text = stringResource(R.string.vl_clear_filters),
                            onClick = onClearFilters,
                            primary = false,
                            modifier = Modifier.testTag("vl_filter_clear"),
                        )
                    }
                }

                if (filtersExpanded) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_brand_all),
                            selected = uiState.brandSelection == VehicleBrandSelection.All,
                            onClick = { onBrandSelectionChanged(VehicleBrandSelection.All) },
                            modifier = Modifier.testTag("vl_brand_all"),
                        )
                        uiState.availableBrands.forEach { brand ->
                            HalcyonFilterChip(
                                label = brand,
                                selected = uiState.brandSelection == VehicleBrandSelection.Brand(brand),
                                onClick = { onBrandSelectionChanged(VehicleBrandSelection.Brand(brand)) },
                                modifier = Modifier.testTag("vl_brand_$brand"),
                            )
                        }
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_brand_other),
                            selected = uiState.brandSelection == VehicleBrandSelection.Unlisted,
                            onClick = { onBrandSelectionChanged(VehicleBrandSelection.Unlisted) },
                            modifier = Modifier.testTag("vl_brand_other"),
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_status_all),
                            selected = uiState.statusFilter == VehicleStatusFilter.ALL,
                            onClick = { onStatusFilterChanged(VehicleStatusFilter.ALL) },
                        )
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_status_verified),
                            selected = uiState.statusFilter == VehicleStatusFilter.VERIFIED_ACCESS,
                            onClick = { onStatusFilterChanged(VehicleStatusFilter.VERIFIED_ACCESS) },
                        )
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_status_documented),
                            selected = uiState.statusFilter == VehicleStatusFilter.DOCUMENTED,
                            onClick = { onStatusFilterChanged(VehicleStatusFilter.DOCUMENTED) },
                        )
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_status_incomplete),
                            selected = uiState.statusFilter == VehicleStatusFilter.INCOMPLETE,
                            onClick = { onStatusFilterChanged(VehicleStatusFilter.INCOMPLETE) },
                        )
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_status_pending),
                            selected = uiState.statusFilter == VehicleStatusFilter.PENDING_VERIFICATION,
                            onClick = { onStatusFilterChanged(VehicleStatusFilter.PENDING_VERIFICATION) },
                        )
                        HalcyonFilterChip(
                            label = stringResource(R.string.vl_favorites_only),
                            selected = uiState.favoritesOnly,
                            onClick = { onFavoritesOnlyChanged(!uiState.favoritesOnly) },
                            modifier = Modifier.testTag("vl_favorites_chip"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnknownVehicleHelpCard(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    CarAdbCard(modifier = Modifier.testTag("vl_unknown_help_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vl_unknown_help_title),
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.width(8.dp))
                HalcyonPillButton(
                    text = stringResource(
                        if (expanded) R.string.vl_unknown_help_collapse else R.string.vl_unknown_help_toggle,
                    ),
                    onClick = onToggle,
                    primary = !expanded,
                )
            }
            Text(
                text = UnknownVehicleReadOnlyGuide.notice,
                style = MiuixTheme.textStyles.footnote1,
                color = colors.text2,
            )
            if (expanded) {
                UnknownVehicleReadOnlyGuide.steps.forEach { line ->
                    Text(
                        text = line,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.text,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceMatchBanner(
    matchResult: VehicleMatchResult,
    onOpenProfile: (String) -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.ControlRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_match_banner")
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.insetTileTop, colors.insetTileBottom)))
            .border(BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)), shape)
            .padding(12.dp),
    ) {
        when (matchResult) {
            VehicleMatchResult.Disconnected -> Unit
            is VehicleMatchResult.Matched -> {
                val textRes = if (matchResult.candidate.kind == VehicleMatchKind.EXACT) {
                    R.string.vl_match_exact
                } else {
                    R.string.vl_match_unverified
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(textRes, matchResult.candidate.profile.displayTitle),
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (matchResult.candidate.kind == VehicleMatchKind.EXACT) Success else Warning,
                    )
                    HalcyonPillButton(
                        text = stringResource(R.string.vl_match_open),
                        onClick = { onOpenProfile(matchResult.candidate.profile.id) },
                        primary = true,
                    )
                }
            }
            is VehicleMatchResult.PossibleMatches -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                matchResult.candidates.take(2).forEach { candidate ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vl_match_possible, candidate.profile.displayTitle),
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.footnote1,
                            color = Warning,
                        )
                        HalcyonPillButton(
                            text = stringResource(R.string.vl_match_open),
                            onClick = { onOpenProfile(candidate.profile.id) },
                            primary = true,
                        )
                    }
                }
            }
            VehicleMatchResult.UnknownDevice -> Text(
                text = stringResource(R.string.vl_match_unknown),
                style = MiuixTheme.textStyles.footnote1,
                color = colors.text2,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleProfileCard(
    profile: VehicleLibraryProfile,
    selected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val systemSummary = listOfNotNull(
        profile.platform,
        profile.androidRelease?.let { "Android $it" },
    ).joinToString(" · ")

    CarAdbCard(
        modifier = modifier
            .testTag("vl_profile_${profile.id}")
            .clickable(role = Role.Button, onClick = onClick),
        borderColor = if (selected) colors.accent else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.accentContainer else colors.surface2),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.CarLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = if (selected) colors.accentText else colors.text,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = profile.displayTitle,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text,
                    )
                    Text(
                        text = "${profile.id} · ${profile.year} · ${profile.trim}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.text2,
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = if (isFavorite) AppIcons.StarFilled else AppIcons.StarOutline,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.vl_favorite_remove else R.string.vl_favorite_add,
                        ),
                        tint = if (isFavorite) Warning else colors.text3,
                    )
                }
            }

            if (systemSummary.isNotBlank()) {
                Text(
                    text = systemSummary,
                    fontSize = 12.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = colors.text2,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChannelStatusTag(
                    channelLabel = stringResource(R.string.vl_channel_usb),
                    status = profile.usbEvidence.status,
                )
                ChannelStatusTag(
                    channelLabel = stringResource(R.string.vl_channel_wireless),
                    status = profile.wirelessEvidence.status,
                )
                if (profile.completeness == ProfileCompleteness.INCOMPLETE) {
                    StatusTag(
                        text = stringResource(R.string.vl_incomplete_badge),
                        color = Warning,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vl_updated_at, profile.lastUpdated),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.text3,
                )
                Text(
                    text = "↗",
                    color = colors.text3,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
