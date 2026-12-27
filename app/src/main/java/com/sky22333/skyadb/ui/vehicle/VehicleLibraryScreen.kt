package com.sky22333.skyadb.ui.vehicle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.Success
import com.sky22333.skyadb.ui.theme.Warning
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.VehicleBrandFilter
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleMatchKind
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import com.sky22333.skyadb.vehicle.library.VehicleStatusFilter
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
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
    onNarrowDetailVisibleChanged: (Boolean) -> Unit = {},
    onGoConnectClick: () -> Unit = {},
    onOpenLaunchersClick: () -> Unit = {},
    viewModel: VehicleLibraryViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var narrowDetailOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialProfileId, uiState.profiles) {
        if (initialProfileId.isNullOrBlank() || uiState.profiles.isEmpty()) return@LaunchedEffect
        viewModel.selectProfile(initialProfileId, recordRecent = true)
        narrowDetailOpen = true
        onInitialProfileConsumed()
    }

    VehicleLibraryContent(
        uiState = uiState,
        bottomPadding = bottomPadding,
        narrowDetailOpen = narrowDetailOpen,
        onNarrowDetailOpenChange = { open ->
            narrowDetailOpen = open
            onNarrowDetailVisibleChanged(open)
        },
        onQueryChanged = viewModel::onQueryChanged,
        onBrandFilterChanged = viewModel::onBrandFilterChanged,
        onStatusFilterChanged = viewModel::onStatusFilterChanged,
        onFavoritesOnlyChanged = viewModel::onFavoritesOnlyChanged,
        onClearFilters = viewModel::clearFilters,
        onSelectProfile = { id -> viewModel.selectProfile(id, recordRecent = true) },
        onToggleFavorite = viewModel::toggleFavorite,
        onGoConnectClick = {
            narrowDetailOpen = false
            onNarrowDetailVisibleChanged(false)
            onGoConnectClick()
        },
        onToggleStep = viewModel::toggleStepChecked,
        onMarkStepsReviewed = viewModel::acknowledgeStepsReviewed,
        onResetSteps = viewModel::resetStepChecks,
        onAddFieldRecord = viewModel::addFieldRecord,
        onDeleteFieldRecord = viewModel::deleteFieldRecord,
        onOpenLaunchersClick = onOpenLaunchersClick,
    )
}

@Composable
internal fun VehicleLibraryContent(
    uiState: VehicleLibraryUiState,
    bottomPadding: Dp = 0.dp,
    narrowDetailOpen: Boolean = false,
    onNarrowDetailOpenChange: (Boolean) -> Unit = {},
    onQueryChanged: (String) -> Unit,
    onBrandFilterChanged: (VehicleBrandFilter) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onGoConnectClick: () -> Unit,
    onToggleStep: (VehicleLibraryProfile, String) -> Unit,
    onMarkStepsReviewed: (VehicleLibraryProfile) -> Unit,
    onResetSteps: (VehicleLibraryProfile) -> Unit,
    onAddFieldRecord: (String, String, CapabilityStatus, String, String) -> Unit,
    onDeleteFieldRecord: (String) -> Unit,
    onOpenLaunchersClick: () -> Unit = {},
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
    ) {
        val isWide = maxWidth >= 680.dp
        val showNarrowDetail = !isWide && narrowDetailOpen && uiState.selectedProfile != null

        LaunchedEffect(isWide, showNarrowDetail) {
            onNarrowDetailOpenChange(showNarrowDetail)
        }

        val backState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
        NavigationBackHandler(
            state = backState,
            isBackEnabled = showNarrowDetail,
            onBackCompleted = { onNarrowDetailOpenChange(false) },
        )

        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = if (showNarrowDetail) {
                    uiState.selectedProfile?.displayTitle ?: stringResource(R.string.vl_title)
                } else {
                    stringResource(R.string.vl_title)
                },
                color = MiuixTheme.colorScheme.background,
                navigationIcon = {
                    if (showNarrowDetail) {
                        IconButton(onClick = { onNarrowDetailOpenChange(false) }) {
                            Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    }
                },
                actions = {
                    if (!showNarrowDetail) {
                        Row(
                            modifier = Modifier.padding(end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlatButton(onClick = onOpenLaunchersClick) {
                                Text("桌面资源")
                            }
                            StatusTag(
                                text = stringResource(R.string.vl_offline_badge),
                                color = Success,
                            )
                        }
                    }
                },
            )

            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    VehicleLibraryListPane(
                        uiState = uiState,
                        highlightSelectedId = uiState.selectedProfileId,
                        onQueryChanged = onQueryChanged,
                        onBrandFilterChanged = onBrandFilterChanged,
                        onStatusFilterChanged = onStatusFilterChanged,
                        onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                        onClearFilters = onClearFilters,
                        onSelectProfile = onSelectProfile,
                        onToggleFavorite = onToggleFavorite,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight(),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    )
                    val selected = uiState.selectedProfile
                    if (selected != null) {
                        VehicleDetailPane(
                            profile = selected,
                            guide = uiState.selectedGuide,
                            localState = uiState.localState,
                            onToggleFavorite = { onToggleFavorite(selected.id) },
                            onGoConnectClick = onGoConnectClick,
                            onToggleStep = { stepId -> onToggleStep(selected, stepId) },
                            onMarkStepsReviewed = { onMarkStepsReviewed(selected) },
                            onResetSteps = { onResetSteps(selected) },
                            onAddFieldRecord = { cap, status, tool, note ->
                                onAddFieldRecord(selected.id, cap, status, tool, note)
                            },
                            onDeleteFieldRecord = onDeleteFieldRecord,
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
                VehicleDetailPane(
                    profile = selected,
                    guide = uiState.selectedGuide,
                    localState = uiState.localState,
                    onToggleFavorite = { onToggleFavorite(selected.id) },
                    onGoConnectClick = onGoConnectClick,
                    onToggleStep = { stepId -> onToggleStep(selected, stepId) },
                    onMarkStepsReviewed = { onMarkStepsReviewed(selected) },
                    onResetSteps = { onResetSteps(selected) },
                    onAddFieldRecord = { cap, status, tool, note ->
                        onAddFieldRecord(selected.id, cap, status, tool, note)
                    },
                    onDeleteFieldRecord = onDeleteFieldRecord,
                )
            } else {
                VehicleLibraryListPane(
                    uiState = uiState,
                    highlightSelectedId = null,
                    onQueryChanged = onQueryChanged,
                    onBrandFilterChanged = onBrandFilterChanged,
                    onStatusFilterChanged = onStatusFilterChanged,
                    onFavoritesOnlyChanged = onFavoritesOnlyChanged,
                    onClearFilters = onClearFilters,
                    onSelectProfile = { id ->
                        onSelectProfile(id)
                        onNarrowDetailOpenChange(true)
                    },
                    onToggleFavorite = onToggleFavorite,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleLibraryListPane(
    uiState: VehicleLibraryUiState,
    highlightSelectedId: String?,
    onQueryChanged: (String) -> Unit,
    onBrandFilterChanged: (VehicleBrandFilter) -> Unit,
    onStatusFilterChanged: (VehicleStatusFilter) -> Unit,
    onFavoritesOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(AppDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.loading) {
            item(key = "loading") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.vl_loading),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        if (uiState.deviceMatch !is VehicleMatchResult.Disconnected) {
            item(key = "match-banner") {
                DeviceMatchBanner(
                    matchResult = uiState.deviceMatch,
                    onOpenProfile = onSelectProfile,
                )
            }
        }

        if (uiState.loadWarnings.isNotEmpty()) {
            item(key = "warnings") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vl_warning_banner, uiState.loadWarnings.size),
                        style = MiuixTheme.textStyles.footnote1,
                        color = Warning,
                    )
                }
            }
        }

        item(key = "search-and-filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(
                    value = uiState.query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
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
                        selected = uiState.brandFilter == VehicleBrandFilter.ALL,
                        onClick = { onBrandFilterChanged(VehicleBrandFilter.ALL) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_brand_haval),
                        selected = uiState.brandFilter == VehicleBrandFilter.HAVAL,
                        onClick = { onBrandFilterChanged(VehicleBrandFilter.HAVAL) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_brand_changan),
                        selected = uiState.brandFilter == VehicleBrandFilter.CHANGAN,
                        onClick = { onBrandFilterChanged(VehicleBrandFilter.CHANGAN) },
                    )
                    FilterPill(
                        label = stringResource(R.string.vl_brand_other),
                        selected = uiState.brandFilter == VehicleBrandFilter.OTHER_UNLISTED,
                        onClick = { onBrandFilterChanged(VehicleBrandFilter.OTHER_UNLISTED) },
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

        val recentProfiles = if (!uiState.hasActiveFilter) {
            uiState.localState.recentViews.mapNotNull { entry ->
                uiState.profiles.firstOrNull { it.id == entry.profileId }
            }
        } else emptyList()

        if (recentProfiles.isNotEmpty()) {
            item(key = "recent-section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = stringResource(R.string.vl_recent_title))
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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EmptyState(
                        title = stringResource(R.string.vl_empty_title),
                        message = stringResource(R.string.vl_empty_message),
                    )
                    if (uiState.hasActiveFilter) {
                        Button(onClick = onClearFilters) {
                            Text(stringResource(R.string.vl_clear_filters))
                        }
                    }
                }
            }
        } else {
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
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceMatchBanner(
    matchResult: VehicleMatchResult,
    onOpenProfile: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(12.dp),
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
                    FlatButton(
                        onClick = { onOpenProfile(matchResult.candidate.profile.id) },
                        primary = true,
                    ) {
                        Text(stringResource(R.string.vl_match_open))
                    }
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
                        FlatButton(
                            onClick = { onOpenProfile(candidate.profile.id) },
                            primary = true,
                        ) {
                            Text(stringResource(R.string.vl_match_open))
                        }
                    }
                }
            }
            VehicleMatchResult.UnknownDevice -> Text(
                text = stringResource(R.string.vl_match_unknown),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
) {
    val systemSummary = listOfNotNull(
        profile.platform,
        profile.androidRelease?.let { "Android $it" },
    ).joinToString(" · ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        insideMargin = PaddingValues(14.dp),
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
                        .background(
                            if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                            else MiuixTheme.colorScheme.secondaryContainer,
                            RoundedCornerShape(10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.CarLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) MiuixTheme.colorScheme.primary
                        else MiuixTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = profile.displayTitle,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${profile.id} · ${profile.year} · ${profile.trim}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) AppIcons.StarFilled else AppIcons.StarOutline,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.vl_favorite_remove else R.string.vl_favorite_add,
                        ),
                        tint = if (isFavorite) Warning else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (systemSummary.isNotBlank()) {
                Text(
                    text = systemSummary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusTag(profile.accessSummaryBadge, MiuixTheme.colorScheme.primary)
                StatusTag(profile.wallpaperSummaryBadge, MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }

            Text(
                text = stringResource(R.string.vl_updated_at, profile.lastUpdated),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
