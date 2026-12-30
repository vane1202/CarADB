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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.sky22333.skyadb.ui.components.HalcyonCurvedHeroBackdrop
import com.sky22333.skyadb.ui.components.HalcyonHeroIconButton
import com.sky22333.skyadb.ui.components.HalcyonPillButton
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.SectionHeader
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
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VehicleLibraryScreen(
    bottomPadding: Dp = 0.dp,
    initialProfileId: String? = null,
    onInitialProfileConsumed: () -> Unit = {},
    narrowDetailOpen: Boolean? = null,
    onNarrowDetailVisibleChanged: (Boolean) -> Unit = {},
    onGoConnectClick: (profileId: String, profileTitle: String, fromStepId: String?) -> Unit = { _, _, _ -> },
    onOpenLaunchersClick: () -> Unit = {},
    onOpenDiagnosticsClick: () -> Unit = {},
    viewModel: VehicleLibraryViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var internalNarrowOpen by rememberSaveable { mutableStateOf(false) }
    val effectiveNarrowOpen = narrowDetailOpen ?: internalNarrowOpen

    fun setNarrowOpen(open: Boolean) {
        internalNarrowOpen = open
        onNarrowDetailVisibleChanged(open)
    }

    LaunchedEffect(initialProfileId, uiState.profiles) {
        if (initialProfileId.isNullOrBlank() || uiState.profiles.isEmpty()) return@LaunchedEffect
        viewModel.selectProfile(initialProfileId, recordRecent = true)
        setNarrowOpen(true)
        onInitialProfileConsumed()
    }

    VehicleLibraryContent(
        uiState = uiState,
        bottomPadding = bottomPadding,
        narrowDetailOpen = effectiveNarrowOpen,
        onNarrowDetailOpenChange = ::setNarrowOpen,
        onQueryChanged = viewModel::onQueryChanged,
        onBrandSelectionChanged = viewModel::onBrandSelectionChanged,
        onStatusFilterChanged = viewModel::onStatusFilterChanged,
        onFavoritesOnlyChanged = viewModel::onFavoritesOnlyChanged,
        onClearFilters = viewModel::clearFilters,
        onSelectProfile = { id -> viewModel.selectProfile(id, recordRecent = true) },
        onDetailTabSelected = viewModel::onDetailTabSelected,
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
    onQueryChanged: (String) -> Unit,
    onBrandSelectionChanged: (VehicleBrandSelection) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onDetailTabSelected: (Int) -> Unit = {},
    onToggleFavorite: (String) -> Unit,
    onGoConnectClick: (VehicleLibraryProfile, String?) -> Unit,
    onToggleStep: (VehicleLibraryProfile, String) -> Unit,
    onSelectBranch: (String, String, String) -> Unit = { _, _, _ -> },
    onMarkStepsReviewed: (VehicleLibraryProfile) -> Unit,
    onResetSteps: (VehicleLibraryProfile) -> Unit,
    onAddFieldRecord: (String, String, CapabilityStatus, String, String) -> Unit,
    onDeleteFieldRecord: (String) -> Unit,
    onOpenLaunchersClick: () -> Unit = {},
    onOpenDiagnosticsClick: () -> Unit = {},
) {
    val colors = CarAdbTheme.colors
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("vehicle_library_root")
            .padding(bottom = bottomPadding),
    ) {
        val isWide = maxWidth >= 680.dp
        val showNarrowDetail = !isWide && narrowDetailOpen && uiState.selectedProfile != null

        val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
        NavigationBackHandler(
            state = backState,
            isBackEnabled = showNarrowDetail,
            onBackCompleted = { onNarrowDetailOpenChange(false) },
        )

        Column(modifier = Modifier.fillMaxSize()) {
            if (isWide) {
                VehicleLibraryCompactHeroBar(
                    title = stringResource(R.string.vl_title),
                    subtitle = "${uiState.profiles.size} 份离线档案 · ${uiState.availableBrands.size} 个品牌",
                    showBack = false,
                    onBackClick = {},
                    onOpenLaunchersClick = onOpenLaunchersClick,
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    VehicleLibraryListPane(
                        uiState = uiState,
                        showCurvedHero = false,
                        highlightSelectedId = uiState.selectedProfileId,
                        onQueryChanged = onQueryChanged,
                        onBrandSelectionChanged = onBrandSelectionChanged,
                        onStatusFilterChanged = onStatusFilterChanged,
                        onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                        onClearFilters = onClearFilters,
                        onSelectProfile = onSelectProfile,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLaunchersClick = onOpenLaunchersClick,
                        modifier = Modifier
                            .weight(0.42f)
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
                            onToggleFavorite = { onToggleFavorite(selected.id) },
                            onGoConnectClick = { stepId -> onGoConnectClick(selected, stepId) },
                            onToggleStep = { stepId -> onToggleStep(selected, stepId) },
                            onSelectBranch = { groupId, branchId -> onSelectBranch(selected.id, groupId, branchId) },
                            onMarkStepsReviewed = { onMarkStepsReviewed(selected) },
                            onResetSteps = { onResetSteps(selected) },
                            onAddFieldRecord = { cap, status, tool, note ->
                                onAddFieldRecord(selected.id, cap, status, tool, note)
                            },
                            onDeleteFieldRecord = onDeleteFieldRecord,
                            onOpenLaunchersClick = onOpenLaunchersClick,
                            onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .padding(AppDimens.ScreenPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(title = stringResource(R.string.vl_select_hint))
                        }
                    }
                }
            } else if (showNarrowDetail) {
                val selected = checkNotNull(uiState.selectedProfile)
                VehicleLibraryCompactHeroBar(
                    title = selected.displayTitle,
                    subtitle = "${selected.id} · ${selected.year} · ${selected.trim}",
                    showBack = true,
                    onBackClick = { onNarrowDetailOpenChange(false) },
                    onOpenLaunchersClick = null,
                )
                VehicleDetailPane(
                    profile = selected,
                    guide = uiState.selectedGuide,
                    localState = uiState.localState,
                    selectedTab = uiState.selectedDetailTab,
                    onTabSelected = onDetailTabSelected,
                    sessionReadStatus = uiState.sessionReadStatus,
                    onToggleFavorite = { onToggleFavorite(selected.id) },
                    onGoConnectClick = { stepId -> onGoConnectClick(selected, stepId) },
                    onToggleStep = { stepId -> onToggleStep(selected, stepId) },
                    onSelectBranch = { groupId, branchId -> onSelectBranch(selected.id, groupId, branchId) },
                    onMarkStepsReviewed = { onMarkStepsReviewed(selected) },
                    onResetSteps = { onResetSteps(selected) },
                    onAddFieldRecord = { cap, status, tool, note ->
                        onAddFieldRecord(selected.id, cap, status, tool, note)
                    },
                    onDeleteFieldRecord = onDeleteFieldRecord,
                    onOpenLaunchersClick = onOpenLaunchersClick,
                    onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                )
            } else {
                VehicleLibraryListPane(
                    uiState = uiState,
                    showCurvedHero = true,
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
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun VehicleLibraryCompactHeroBar(
    title: String,
    subtitle: String,
    showBack: Boolean,
    onBackClick: () -> Unit,
    onOpenLaunchersClick: (() -> Unit)?,
) {
    val colors = CarAdbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(colors.heroTop, colors.heroBottom)))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showBack) {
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
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.onHero,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.onHeroSecondary,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onOpenLaunchersClick != null) {
            HeroFrostedPill(
                text = stringResource(R.string.vl_launchers_entry),
                onClick = onOpenLaunchersClick,
            )
        }
    }
}

@Composable
private fun HeroFrostedPill(
    text: String,
    onClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.PillRadius)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.onHero,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleLibraryListPane(
    uiState: VehicleLibraryUiState,
    showCurvedHero: Boolean,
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
        modifier = modifier
            .background(colors.bg)
            .testTag("vl_list_pane"),
        contentPadding = PaddingValues(
            top = if (showCurvedHero) 0.dp else 12.dp,
            bottom = AppDimens.ScreenPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Curved Hero + Overlapping Search & Filters Panel
        item(key = "search-and-filters") {
            if (showCurvedHero) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HalcyonCurvedHeroBackdrop(height = 242.dp)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.vl_title),
                                    color = colors.onHeroSecondary,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                HeroFrostedPill(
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
                                    text = "${uiState.profiles.size} 份档案 · ${uiState.availableBrands.size} 个品牌",
                                    color = colors.onHeroSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = stringResource(R.string.vl_title),
                                    color = colors.onHero,
                                    fontSize = 22.sp,
                                    lineHeight = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                )
                                Text(
                                    text = "离线只读查阅 · USB / 无线独立证据与实车排障",
                                    color = colors.onHeroSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        VehicleFilterPanel(
                            uiState = uiState,
                            onQueryChanged = onQueryChanged,
                            onBrandSelectionChanged = onBrandSelectionChanged,
                            onStatusFilterChanged = onStatusFilterChanged,
                            onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                            onSelectProfile = onSelectProfile,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            } else {
                VehicleFilterPanel(
                    uiState = uiState,
                    onQueryChanged = onQueryChanged,
                    onBrandSelectionChanged = onBrandSelectionChanged,
                    onStatusFilterChanged = onStatusFilterChanged,
                    onFavoritesOnlyChanged = onFavoritesOnlyChanged,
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
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        recentProfiles.take(5).forEach { profile ->
                            FilterPill(
                                label = "${profile.id} ${profile.model}",
                                selected = false,
                                onClick = { onSelectProfile(profile.id) },
                            )
                        }
                    }
                }
            }
        }

        if (!uiState.loading && uiState.filteredProfiles.isEmpty()) {
            item(key = "empty") {
                HalcyonRecessedPanel(
                    title = "匹配结果",
                    meta = "0 份档案",
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    CarAdbCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            EmptyState(
                                title = stringResource(R.string.vl_empty_title),
                                message = stringResource(R.string.vl_empty_message),
                            )
                            if (uiState.hasActiveFilter) {
                                HalcyonPillButton(
                                    text = stringResource(R.string.vl_clear_filters),
                                    onClick = onClearFilters,
                                    primary = true,
                                )
                            }
                        }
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
                        text = "车型档案清单",
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${uiState.filteredProfiles.size} 份",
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
    onQueryChanged: (String) -> Unit,
    onBrandSelectionChanged: (VehicleBrandSelection) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onSelectProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    HalcyonRecessedPanel(
        title = "检索与筛选",
        meta = "${uiState.filteredProfiles.size} / ${uiState.profiles.size}",
        modifier = modifier,
    ) {
        if (uiState.deviceMatch !is VehicleMatchResult.Disconnected) {
            DeviceMatchBanner(
                matchResult = uiState.deviceMatch,
                onOpenProfile = onSelectProfile,
            )
        }

        CarAdbCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            IconButton(onClick = { onQueryChanged("") }) {
                                Icon(
                                    imageVector = MiuixIcons.Close,
                                    contentDescription = stringResource(R.string.vl_clear_search),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else null,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterPill(
                        label = stringResource(R.string.vl_brand_all),
                        selected = uiState.brandSelection == VehicleBrandSelection.All,
                        onClick = { onBrandSelectionChanged(VehicleBrandSelection.All) },
                        modifier = Modifier.testTag("vl_brand_all"),
                    )
                    uiState.availableBrands.forEach { brand ->
                        FilterPill(
                            label = brand,
                            selected = uiState.brandSelection == VehicleBrandSelection.Brand(brand),
                            onClick = { onBrandSelectionChanged(VehicleBrandSelection.Brand(brand)) },
                            modifier = Modifier.testTag("vl_brand_$brand"),
                        )
                    }
                    FilterPill(
                        label = stringResource(R.string.vl_brand_other),
                        selected = uiState.brandSelection == VehicleBrandSelection.Unlisted,
                        onClick = { onBrandSelectionChanged(VehicleBrandSelection.Unlisted) },
                        modifier = Modifier.testTag("vl_brand_other"),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterPill(
                        label = stringResource(R.string.vl_status_all),
                        selected = uiState.statusFilter == VehicleStatusFilter.ALL,
                        onClick = { onStatusFilterChanged(VehicleStatusFilter.ALL) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_status_verified),
                        selected = uiState.statusFilter == VehicleStatusFilter.VERIFIED_ACCESS,
                        onClick = { onStatusFilterChanged(VehicleStatusFilter.VERIFIED_ACCESS) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_status_documented),
                        selected = uiState.statusFilter == VehicleStatusFilter.DOCUMENTED,
                        onClick = { onStatusFilterChanged(VehicleStatusFilter.DOCUMENTED) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_status_incomplete),
                        selected = uiState.statusFilter == VehicleStatusFilter.INCOMPLETE,
                        onClick = { onStatusFilterChanged(VehicleStatusFilter.INCOMPLETE) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_status_pending),
                        selected = uiState.statusFilter == VehicleStatusFilter.PENDING_VERIFICATION,
                        onClick = { onStatusFilterChanged(VehicleStatusFilter.PENDING_VERIFICATION) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_favorites_only),
                        selected = uiState.favoritesOnly,
                        onClick = { onFavoritesOnlyChanged(!uiState.favoritesOnly) },
                    )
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
                IconButton(onClick = onToggleFavorite) {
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
