package com.sky22333.skyadb.ui.vehicle

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.sky22333.skyadb.vehicle.library.ChannelEvidence
import com.sky22333.skyadb.vehicle.library.CurrentSessionReadStatus
import com.sky22333.skyadb.vehicle.library.HistoricalReadSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenLaunchersClick: () -> Unit = {},
    onOpenDiagnosticsClick: () -> Unit = {},
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddRecordDialog by rememberSaveable(profile.id) { mutableStateOf(false) }

    val isFavorite = profile.id in localState.favoriteIds
    val progress = localState.stepProgress[profile.id]
    val resolvedProgress = remember(progress, profile) {
        VehicleLibraryStateCodec.resolveStepProgress(progress, profile)
    }
    val visibleSteps = resolvedProgress.visibleSteps
    val visibleCheckedCount = remember(visibleSteps, resolvedProgress.activeCheckedIds) {
        visibleSteps.count { it.id in resolvedProgress.activeCheckedIds }
    }
    val localRecords = remember(localState.fieldTestRecords, profile.id) {
        localState.fieldTestRecords.filter { it.profileId == profile.id }
    }
    val troubleshootItems = remember(profile) {
        VehicleTroubleshootingCatalog.mergedFor(profile)
    }

    val copiedInfoToast = stringResource(R.string.vl_copied_info)
    val copiedCmdToast = stringResource(R.string.vl_copied_cmd)
    val copiedFeedbackToast = stringResource(R.string.vl_copied_feedback)

    fun copyText(label: String, text: String, toastMessage: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    val copyInfoLabel = stringResource(R.string.vl_copy_device_info)
    val copyFeedbackLabel = stringResource(R.string.vl_copy_feedback)
    val copyCmdLabel = stringResource(R.string.vl_copy_cmd_btn)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("vl_detail_pane"),
        contentPadding = PaddingValues(AppDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(AppDimens.SectionGap),
    ) {
        item(key = "header-${profile.id}") {
            ProfileHeaderCard(
                profile = profile,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onCopyInfo = {
                    copyText(copyInfoLabel, profile.publicTechSummary(), copiedInfoToast)
                },
                onGoConnectClick = { onGoConnectClick(null) },
                onOpenLaunchersClick = onOpenLaunchersClick,
            )
        }

        // Separated live session read result card (never conflated with tutorial check progress).
        item(key = "session-read-${profile.id}") {
            CurrentSessionReadCard(
                status = sessionReadStatus,
                onGoConnectClick = { onGoConnectClick(null) },
                onOpenDiagnosticsClick = onOpenDiagnosticsClick,
            )
        }

        item(key = "tabs-${profile.id}") {
            DetailTabStrip(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected,
            )
        }

        when (selectedTab) {
            0 -> {
                item(key = "steps-summary-${profile.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "${stringResource(R.string.vl_tutorial_progress_title)} · ${
                                stringResource(
                                    R.string.vl_steps_progress,
                                    visibleCheckedCount,
                                    visibleSteps.size,
                                )
                            }",
                            description = stringResource(R.string.vl_steps_check_note),
                            trailing = {
                                FlatButton(
                                    onClick = onResetSteps,
                                    enabled = resolvedProgress.activeCheckedIds.isNotEmpty() ||
                                        resolvedProgress.obsoleteCheckedStepIds.isNotEmpty(),
                                    modifier = Modifier.testTag("vl_steps_reset"),
                                ) {
                                    Text(stringResource(R.string.vl_steps_reset))
                                }
                            },
                        )
                        if (resolvedProgress.needsReview) {
                            ReviewBanner(
                                reviewCount = resolvedProgress.reviewNeededStepIds.size,
                                obsoleteCount = resolvedProgress.obsoleteCheckedStepIds.size,
                                onMarkReviewed = onMarkStepsReviewed,
                            )
                        }
                    }
                }

                // Optional mutually exclusive branch selector (only matching path is shown & counted).
                val branchGroups = profile.branchOptions.groupBy { it.groupId }
                if (branchGroups.isNotEmpty()) {
                    item(key = "branches-${profile.id}") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            branchGroups.forEach { (groupId, options) ->
                                BranchSelectorCard(
                                    options = options,
                                    selectedBranchId = resolvedProgress.selectedBranches[groupId],
                                    onSelect = { branchId -> onSelectBranch(groupId, branchId) },
                                )
                            }
                        }
                    }
                }

                items(
                    items = visibleSteps,
                    key = { "${profile.id}-step-${it.id}" },
                ) { step ->
                    QuickStepCard(
                        step = step,
                        checked = step.id in resolvedProgress.activeCheckedIds,
                        needsReview = step.id in resolvedProgress.reviewNeededStepIds,
                        onToggleChecked = { onToggleStep(step.id) },
                        onGoConnectClick = if (step.stepNumber == 5) {
                            { onGoConnectClick(step.id) }
                        } else {
                            null
                        },
                    )
                }

                // Persistent "结束与恢复" card
                val recovery = profile.recoveryGuide
                if (recovery != null) {
                    item(key = "recovery-${profile.id}") {
                        RecoveryGuideCard(guide = recovery)
                    }
                }

                // Optional wireless branch (only when evidenced)
                val wireless = profile.wirelessGuide
                if (wireless != null) {
                    item(key = "wireless-${profile.id}") {
                        WirelessBranchCard(
                            guide = wireless,
                            checkedIds = resolvedProgress.activeCheckedIds,
                            onToggleStep = onToggleStep,
                            onGoConnectClick = { onGoConnectClick("wireless") },
                        )
                    }
                }

                val safeCommands = ReadOnlyCommandAllowlist.filterAllowed(profile.readOnlyQueryCommands)
                if (safeCommands.isNotEmpty()) {
                    item(key = "readonly-cmds-${profile.id}") {
                        ReadOnlyCommandsCard(
                            commands = safeCommands,
                            onCopyCommand = { cmd -> copyText(copyCmdLabel, cmd, copiedCmdToast) },
                        )
                    }
                }
            }

            1 -> {
                val sections = guide?.sections.orEmpty()
                if (sections.isEmpty()) {
                    item(key = "guide-empty-${profile.id}") {
                        EmptyState(title = stringResource(R.string.vl_guide_empty))
                    }
                } else {
                    items(
                        items = sections,
                        key = { "${profile.id}-sec-${it.title}" },
                    ) { section ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = section.title,
                                    style = MiuixTheme.textStyles.subtitle,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                section.blocks.forEach { block ->
                                    when (block) {
                                        is VehicleGuideBlock.Paragraph -> Text(
                                            text = block.text,
                                            style = MiuixTheme.textStyles.body2,
                                        )
                                        is VehicleGuideBlock.Bullet -> Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text("•", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.primary)
                                            Text(block.text, style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                                        }
                                        is VehicleGuideBlock.Callout -> Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    MiuixTheme.colorScheme.secondaryContainer,
                                                    RoundedCornerShape(8.dp),
                                                )
                                                .padding(10.dp),
                                        ) {
                                            Text(block.text, style = MiuixTheme.textStyles.footnote1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "sources-${profile.id}") {
                    SourcesCard(sources = profile.sources)
                }
            }

            2 -> {
                item(key = "troubleshoot-intro-${profile.id}") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.vl_troubleshoot_intro),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            FlatButton(onClick = onOpenDiagnosticsClick, primary = true) {
                                Text(stringResource(R.string.vl_open_redacted_logs))
                            }
                        }
                    }
                }
                items(
                    items = troubleshootItems,
                    key = { "${profile.id}-ts-${it.id}" },
                ) { item ->
                    TroubleshootCard(
                        item = item,
                        onOpenDiagnosticsClick = onOpenDiagnosticsClick,
                    )
                }
            }

            3 -> {
                item(key = "cap-header-${profile.id}") {
                    SectionHeader(
                        title = stringResource(R.string.vl_capabilities_title),
                        description = stringResource(R.string.vl_capabilities_hint),
                    )
                }
                items(
                    items = profile.capabilities,
                    key = { "${profile.id}-cap-${it.id}" },
                ) { cap ->
                    CapabilityCard(cap)
                }
                item(key = "local-records-header-${profile.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider()
                        SectionHeader(
                            title = stringResource(R.string.vl_local_records_title),
                            description = stringResource(R.string.vl_local_records_hint),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { showAddRecordDialog = true },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(stringResource(R.string.vl_add_record))
                            }
                            Button(
                                onClick = {
                                    val text = buildRedactedFieldFeedback(profile, localRecords)
                                    copyText(copyFeedbackLabel, text, copiedFeedbackToast)
                                },
                            ) {
                                Text(stringResource(R.string.vl_copy_feedback))
                            }
                        }
                    }
                }
                if (localRecords.isEmpty()) {
                    item(key = "local-records-empty-${profile.id}") {
                        Text(
                            text = stringResource(R.string.vl_local_records_empty),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    items(
                        items = localRecords,
                        key = { "local-${it.id}" },
                    ) { record ->
                        LocalRecordCard(
                            record = record,
                            onDelete = { onDeleteFieldRecord(record.id) },
                        )
                    }
                }
            }
        }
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
private fun DetailTabStrip(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
) {
    val tabs = listOf(
        Triple(0, R.string.vl_tab_quick, "vl_tab_quick"),
        Triple(1, R.string.vl_tab_guide, "vl_tab_guide"),
        Triple(2, R.string.vl_tab_troubleshoot, "vl_tab_troubleshoot"),
        Triple(3, R.string.vl_tab_records, "vl_tab_records"),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { (index, labelRes, tag) ->
            val isSelected = selectedTab == index
            val bg = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondaryContainer
            val fg = if (isSelected) Color.White else MiuixTheme.colorScheme.onSurface
            Box(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .testTag(tag)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.Tab, onClick = { onTabSelected(index) })
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = fg,
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderCard(
    profile: VehicleLibraryProfile,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onCopyInfo: () -> Unit,
    onGoConnectClick: () -> Unit,
    onOpenLaunchersClick: () -> Unit,
) {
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MiuixTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.CarLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MiuixTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = profile.displayTitle,
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${profile.id} · ${profile.year} · ${profile.trim} · ${stringResource(R.string.vl_updated_at, profile.lastUpdated)}",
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

            // Separate USB and Wireless channel evidence badges + version / completeness tags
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
                VersionStatusTag(profile.usbEvidence)
                if (profile.wirelessEvidence.versionStatus != profile.usbEvidence.versionStatus) {
                    VersionStatusTag(profile.wirelessEvidence)
                }
            }

            if (profile.completeness == ProfileCompleteness.INCOMPLETE && profile.missingGaps.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Warning.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.vl_missing_gaps_title),
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = Warning,
                        )
                        profile.missingGaps.forEach { gap ->
                            Text("• $gap", style = MiuixTheme.textStyles.footnote1)
                        }
                    }
                }
            }

            if (profile.evidenceSummary.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MiuixTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Text(profile.evidenceSummary, style = MiuixTheme.textStyles.footnote1)
                }
            }

            profile.generationNote?.takeIf(String::isNotBlank)?.let { note ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Warning.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Text(note, style = MiuixTheme.textStyles.footnote1, color = Warning)
                }
            }

            HorizontalDivider()

            InfoRow(stringResource(R.string.vl_field_year_trim), "${profile.year} · ${profile.trim}")
            InfoRow(stringResource(R.string.vl_field_platform), profile.platform ?: unconfirmed)
            if (profile.applicableVersions.isNotBlank()) {
                InfoRow(stringResource(R.string.vl_field_applicable_versions), profile.applicableVersions)
            }
            InfoRow(stringResource(R.string.vl_field_android), androidText)
            profile.sdkNote?.let { note ->
                Text(note, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            InfoRow(stringResource(R.string.vl_field_abi), profile.abi ?: unconfirmed)
            InfoRow(stringResource(R.string.vl_field_identifiers), idsText)
            profile.usbHintName?.let {
                InfoRow(stringResource(R.string.vl_field_usb_hint), it)
            }
            InfoRow(stringResource(R.string.vl_field_display), displayText)
            // Always display total storage and /data partition separately.
            InfoRow(
                stringResource(R.string.vl_field_total_storage),
                profile.totalStorageLabel ?: profile.storageLabel ?: unconfirmed,
            )
            InfoRow(
                stringResource(R.string.vl_field_data_partition),
                profile.dataPartitionLabel ?: unconfirmed,
            )
            InfoRow(stringResource(R.string.vl_field_cpu_ram), cpuRamText)
            profile.firmwareIdentifiers.forEach { (key, value) ->
                InfoRow(key, value)
            }

            Text(
                text = stringResource(R.string.vl_read_only_notice),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onGoConnectClick,
                    minHeight = 44.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.testTag("vl_go_connect_btn"),
                ) {
                    Text(stringResource(R.string.vl_go_connect))
                }
                Button(
                    onClick = onCopyInfo,
                    minHeight = 44.dp,
                    modifier = Modifier.testTag("vl_copy_info_btn"),
                ) {
                    Text(stringResource(R.string.vl_copy_device_info))
                }
                Button(
                    onClick = onOpenLaunchersClick,
                    minHeight = 44.dp,
                ) {
                    Text(stringResource(R.string.vl_launchers_entry))
                }
            }
        }
    }
}

@Composable
private fun CurrentSessionReadCard(
    status: CurrentSessionReadStatus,
    onGoConnectClick: () -> Unit,
    onOpenDiagnosticsClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_session_read_card"),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vl_session_read_title),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                when (status) {
                    CurrentSessionReadStatus.Disconnected -> StatusTag(
                        text = stringResource(R.string.vl_status_badge_unknown),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    is CurrentSessionReadStatus.WaitingForRead -> StatusTag(
                        text = "#${status.sessionId}",
                        color = MiuixTheme.colorScheme.primary,
                    )
                    is CurrentSessionReadStatus.Refreshing -> StatusTag(
                        text = stringResource(R.string.vl_session_badge_refreshing),
                        color = MiuixTheme.colorScheme.primary,
                    )
                    is CurrentSessionReadStatus.RefreshFailed -> StatusTag(
                        text = stringResource(R.string.vl_session_badge_refresh_failed),
                        color = MiuixTheme.colorScheme.error,
                    )
                    is CurrentSessionReadStatus.Available -> {
                        val badgeColor = when (status.outcome) {
                            SessionReadOutcome.SUCCESS -> Success
                            SessionReadOutcome.PARTIAL -> Warning
                            SessionReadOutcome.FAILED -> MiuixTheme.colorScheme.error
                        }
                        StatusTag(
                            text = when (status.outcome) {
                                SessionReadOutcome.SUCCESS -> "成功"
                                SessionReadOutcome.PARTIAL -> "部分读取"
                                SessionReadOutcome.FAILED -> "读取失败"
                            },
                            color = badgeColor,
                        )
                    }
                }
            }

            when (status) {
                CurrentSessionReadStatus.Disconnected -> {
                    Text(
                        text = stringResource(R.string.vl_session_read_disconnected),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                is CurrentSessionReadStatus.WaitingForRead -> {
                    Text(
                        text = stringResource(R.string.vl_session_read_waiting, status.sessionId, status.deviceLabel),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                is CurrentSessionReadStatus.Refreshing -> {
                    Text(
                        text = stringResource(R.string.vl_session_read_refreshing, status.sessionId, status.deviceLabel),
                        style = MiuixTheme.textStyles.body2,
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
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.error,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlatButton(onClick = onGoConnectClick, primary = true) {
                            Text(stringResource(R.string.vl_go_connect))
                        }
                        FlatButton(onClick = onOpenDiagnosticsClick) {
                            Text(stringResource(R.string.vl_open_redacted_logs))
                        }
                    }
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
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                    )
                    val relationText = when (status.relationToSelectedProfile) {
                        SessionProfileRelation.EXACT_MATCH -> stringResource(R.string.vl_session_relation_exact)
                        SessionProfileRelation.FIRMWARE_UNVERIFIED_MATCH -> stringResource(R.string.vl_session_relation_unverified)
                        SessionProfileRelation.POSSIBLE_MATCH -> stringResource(R.string.vl_session_relation_possible)
                        SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE -> stringResource(R.string.vl_session_relation_different)
                    }
                    val relationColor = when (status.relationToSelectedProfile) {
                        SessionProfileRelation.EXACT_MATCH -> Success
                        SessionProfileRelation.FIRMWARE_UNVERIFIED_MATCH,
                        SessionProfileRelation.POSSIBLE_MATCH -> Warning
                        SessionProfileRelation.DIFFERENT_OR_UNKNOWN_DEVICE -> MiuixTheme.colorScheme.error
                    }
                    Text(
                        text = relationText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = relationColor,
                    )

                    if (status.succeededFields.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.vl_session_succeeded_items),
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = Success,
                        )
                        status.succeededFields.forEach { item ->
                            InfoRow(item.label, item.value)
                        }
                    }

                    if (status.failedFields.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.vl_session_failed_items),
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.error,
                        )
                        status.failedFields.forEach { item ->
                            InfoRow(item.label, item.error.name)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlatButton(onClick = onGoConnectClick, primary = true) {
                            Text(stringResource(R.string.vl_go_connect))
                        }
                        if (status.failedFields.isNotEmpty()) {
                            FlatButton(onClick = onOpenDiagnosticsClick) {
                                Text(stringResource(R.string.vl_open_redacted_logs))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoricalSnapshotBox(
    historical: HistoricalReadSnapshot,
    caption: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Warning.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = caption,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = Warning,
            )
            historical.succeededFields.take(4).forEach { item ->
                InfoRow(item.label, item.value)
            }
        }
    }
}

private fun formatSessionTime(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BranchSelectorCard(
    options: List<VehicleBranchOption>,
    selectedBranchId: String?,
    onSelect: (String) -> Unit,
) {
    val title = options.firstOrNull()?.groupTitle.orEmpty()
    val current = options.firstOrNull { it.branchId == selectedBranchId } ?: options.firstOrNull()
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.forEach { option ->
                    FilterPill(
                        label = option.label,
                        selected = option.branchId == current?.branchId,
                        onClick = { onSelect(option.branchId) },
                        modifier = Modifier.testTag("vl_branch_${option.branchId}"),
                    )
                }
            }
            current?.description?.takeIf(String::isNotBlank)?.let { desc ->
                Text(
                    text = desc,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.9f),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1.3f),
            textAlign = TextAlign.End,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
private fun ReviewBanner(
    reviewCount: Int,
    obsoleteCount: Int,
    onMarkReviewed: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_review_banner"),
        insideMargin = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vl_steps_review_warning, reviewCount, obsoleteCount),
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.footnote1,
                color = Warning,
            )
            FlatButton(onClick = onMarkReviewed, primary = true) {
                Text(stringResource(R.string.vl_steps_mark_reviewed))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickStepCard(
    step: VehicleQuickStep,
    checked: Boolean,
    needsReview: Boolean,
    onToggleChecked: () -> Unit,
    onGoConnectClick: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_step_${step.id}"),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vl_step_toggle_${step.id}")
                    .clickable(role = Role.Checkbox, onClick = onToggleChecked),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (checked) MiuixTheme.colorScheme.primary else Color.Transparent,
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (checked) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.outline,
                            shape = RoundedCornerShape(6.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(
                            imageVector = AppIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Color.White,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatusTag(
                            text = stringResource(step.actor.labelRes()),
                            color = MiuixTheme.colorScheme.primary,
                        )
                        CapabilityStatusBadge(step.evidenceStatus)
                        if (needsReview) {
                            StatusTag(
                                text = stringResource(R.string.vl_step_review_tag),
                                color = Warning,
                            )
                        }
                    }
                    Text(
                        text = "${stringResource(R.string.vl_step_label, step.stepNumber)} · ${step.title}",
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (step.preconditions.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_preconditions), step.preconditions)
            }
            if (step.menuPath.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_menu), step.menuPath)
            }
            if (step.action.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_action), step.action)
            }
            if (step.expectedResult.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_expected), step.expectedResult)
            }
            if (step.onFailure.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_on_failure), step.onFailure)
            }
            if (step.stopConditions.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_stop), step.stopConditions, highlightColor = MiuixTheme.colorScheme.error)
            }
            if (step.sourceRef.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_source), step.sourceRef)
            }
            if (step.requiresAuthorization && !step.authorizationNote.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Warning.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.vl_step_auth_required),
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = Warning,
                        )
                        Text(step.authorizationNote, style = MiuixTheme.textStyles.footnote1)
                    }
                }
            }
            if (onGoConnectClick != null) {
                Button(
                    onClick = onGoConnectClick,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    minHeight = 42.dp,
                ) {
                    Text(stringResource(R.string.vl_go_connect))
                }
            }
        }
    }
}

@Composable
private fun RecoveryGuideCard(guide: VehicleRecoveryGuide) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_recovery_card"),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vl_recovery_title),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                CapabilityStatusBadge(guide.verificationStatus)
            }
            guide.steps.forEachIndexed { idx, line ->
                Text(
                    text = "${idx + 1}. $line",
                    style = MiuixTheme.textStyles.body2,
                )
            }
            if (guide.verificationNote.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Warning.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = guide.verificationNote,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WirelessBranchCard(
    guide: VehicleWirelessGuide,
    checkedIds: Set<String>,
    onToggleStep: (String) -> Unit,
    onGoConnectClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_wireless_branch_card"),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vl_wireless_branch_title),
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                CapabilityStatusBadge(guide.supportedEvidence)
            }
            if (guide.pairingPortNote.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_wireless_pairing_port), guide.pairingPortNote)
            }
            if (guide.connectPortNote.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_wireless_connect_port), guide.connectPortNote)
            }
            if (guide.note.isNotBlank()) {
                Text(
                    text = guide.note,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            guide.steps.forEach { step ->
                QuickStepCard(
                    step = step,
                    checked = step.id in checkedIds,
                    needsReview = false,
                    onToggleChecked = { onToggleStep(step.id) },
                )
            }
            if (guide.steps.isNotEmpty()) {
                FlatButton(onClick = onGoConnectClick, primary = true) {
                    Text(stringResource(R.string.vl_go_connect))
                }
            }
        }
    }
}

@Composable
private fun TroubleshootCard(
    item: VehicleTroubleshootItem,
    onOpenDiagnosticsClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vl_troubleshoot_${item.id}"),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
                item.errorCategory?.takeIf(String::isNotBlank)?.let { cat ->
                    StatusTag(text = cat, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            StepDetailLine(stringResource(R.string.vl_troubleshoot_symptom), item.symptom)
            if (item.firstChecks.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.vl_troubleshoot_first_checks),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontWeight = FontWeight.Medium,
                )
                item.firstChecks.forEach { check ->
                    Text("• $check", style = MiuixTheme.textStyles.body2)
                }
            }
            if (item.nextSteps.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.vl_troubleshoot_next_steps),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontWeight = FontWeight.Medium,
                )
                item.nextSteps.forEach { next ->
                    Text("• $next", style = MiuixTheme.textStyles.body2)
                }
            }
            StepDetailLine(
                stringResource(R.string.vl_troubleshoot_stop),
                item.stopConditions,
                highlightColor = MiuixTheme.colorScheme.error,
            )
            if (item.showRedactedLogEntry) {
                FlatButton(
                    onClick = onOpenDiagnosticsClick,
                    primary = true,
                    modifier = Modifier.testTag("vl_troubleshoot_logs_${item.id}"),
                ) {
                    Text(stringResource(R.string.vl_open_redacted_logs))
                }
            }
        }
    }
}

@Composable
private fun StepDetailLine(
    label: String,
    value: String,
    highlightColor: Color? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = highlightColor ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
private fun ReadOnlyCommandsCard(
    commands: List<String>,
    onCopyCommand: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(
                title = stringResource(R.string.vl_readonly_cmds_title),
                description = stringResource(R.string.vl_readonly_cmds_hint),
            )
            commands.forEach { cmd ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = cmd,
                        modifier = Modifier.weight(1f),
                        fontFamily = FontFamily.Monospace,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    FlatButton(onClick = { onCopyCommand(cmd) }, primary = true) {
                        Text(stringResource(R.string.vl_copy_cmd_btn))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcesCard(sources: List<VehicleSourceRef>) {
    val uriHandler = LocalUriHandler.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = stringResource(R.string.vl_sources_title))
            sources.forEach { source ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = source.title,
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium,
                        )
                        val safeUrl = source.url?.takeIf(VehicleLibraryValidator::isSafeExternalHttpsUrl)
                        if (safeUrl != null) {
                            FlatButton(onClick = { uriHandler.openUri(safeUrl) }, primary = true) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(stringResource(R.string.vl_open_source))
                                    Icon(
                                        imageVector = AppIcons.OpenExternal,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        source.date?.takeIf(String::isNotBlank)?.let {
                            Text(
                                text = stringResource(R.string.vl_cap_date, it),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        source.checkedDate?.takeIf(String::isNotBlank)?.let {
                            Text(
                                text = stringResource(R.string.vl_source_checked_date, it),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (source.isSingleSource) {
                            StatusTag(
                                text = stringResource(R.string.vl_source_single_badge),
                                color = Warning,
                            )
                        }
                    }
                    source.applicableFirmware?.takeIf(String::isNotBlank)?.let {
                        Text(
                            text = stringResource(R.string.vl_source_firmware, it),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    source.provenSteps?.takeIf(String::isNotBlank)?.let {
                        Text(
                            text = stringResource(R.string.vl_source_proven, it),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    source.conflictNote?.takeIf(String::isNotBlank)?.let {
                        Text(
                            text = stringResource(R.string.vl_source_conflict, it),
                            style = MiuixTheme.textStyles.footnote1,
                            color = Warning,
                        )
                    }
                    source.licenseNote?.takeIf(String::isNotBlank)?.let {
                        Text(
                            text = it,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityCard(capability: VehicleCapability) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = capability.name,
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.Medium,
                )
                CapabilityStatusBadge(capability.status)
            }
            if (capability.source.isNotBlank()) {
                Text(
                    text = stringResource(R.string.vl_cap_source, capability.source),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            capability.tool?.takeIf(String::isNotBlank)?.let {
                Text(
                    text = stringResource(R.string.vl_cap_tool, it),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            capability.date?.takeIf(String::isNotBlank)?.let {
                Text(
                    text = stringResource(R.string.vl_cap_date, it),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            capability.note?.takeIf(String::isNotBlank)?.let {
                Text(text = it, style = MiuixTheme.textStyles.body2)
            }
        }
    }
}

@Composable
private fun LocalRecordCard(
    record: LocalFieldTestRecord,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = record.capabilityName,
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.Medium,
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
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                FlatButton(onClick = onDelete) {
                    Text(stringResource(R.string.vl_delete_record), color = MiuixTheme.colorScheme.error)
                }
            }
            if (record.note.isNotBlank()) {
                Text(text = record.note, style = MiuixTheme.textStyles.body2)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddFieldRecordDialog(
    onDismiss: () -> Unit,
    onSave: (String, CapabilityStatus, String, String) -> Unit,
) {
    var capabilityName by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf(CapabilityStatus.OBSERVED) }
    var toolVersion by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val sensitive = VehicleLibraryValidator.containsSensitiveData(capabilityName) ||
        VehicleLibraryValidator.containsSensitiveData(toolVersion) ||
        VehicleLibraryValidator.containsSensitiveData(note)

    WindowDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.vl_dialog_add_title),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextField(
                value = capabilityName,
                onValueChange = { capabilityName = it.take(48) },
                modifier = Modifier.fillMaxWidth(),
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
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.vl_dialog_tool),
                singleLine = true,
            )
            TextField(
                value = note,
                onValueChange = { note = it.take(240) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.vl_dialog_note),
                minLines = 2,
                maxLines = 4,
            )
            if (sensitive) {
                Text(
                    text = stringResource(R.string.vl_dialog_sensitive_warn),
                    style = MiuixTheme.textStyles.footnote1,
                    color = Warning,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = { onSave(capabilityName, status, toolVersion, note) },
                    enabled = capabilityName.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(stringResource(R.string.vl_dialog_save))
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
    when (evidence.versionStatus) {
        VersionApplicabilityStatus.APPLICABLE -> Unit
        VersionApplicabilityStatus.VERSION_MISMATCH_RISK -> StatusTag(
            text = stringResource(R.string.vl_version_mismatch_badge),
            color = Warning,
        )
        VersionApplicabilityStatus.OBSOLETE_OR_OTA_RESTRICTED -> StatusTag(
            text = stringResource(R.string.vl_version_obsolete_badge),
            color = MiuixTheme.colorScheme.error,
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
    val bg = if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f) else MiuixTheme.colorScheme.secondaryContainer
    val fg = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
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
