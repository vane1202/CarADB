package com.sky22333.skyadb.ui.vehicle

import android.content.ClipData
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.components.AppIcons
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.EmptyState
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.components.FlatTabRow
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.Success
import com.sky22333.skyadb.ui.theme.Warning
import com.sky22333.skyadb.vehicle.library.CapabilityStatus
import com.sky22333.skyadb.vehicle.library.LocalFieldTestRecord
import com.sky22333.skyadb.vehicle.library.ReadOnlyCommandAllowlist
import com.sky22333.skyadb.vehicle.library.VehicleCapability
import com.sky22333.skyadb.vehicle.library.VehicleGuideBlock
import com.sky22333.skyadb.vehicle.library.VehicleGuideDocument
import com.sky22333.skyadb.vehicle.library.VehicleLibraryLocalState
import com.sky22333.skyadb.vehicle.library.VehicleLibraryProfile
import com.sky22333.skyadb.vehicle.library.VehicleLibraryStateCodec
import com.sky22333.skyadb.vehicle.library.VehicleLibraryValidator
import com.sky22333.skyadb.vehicle.library.VehicleQuickStep
import com.sky22333.skyadb.vehicle.library.VehicleSourceRef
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
    onToggleFavorite: () -> Unit,
    onGoConnectClick: () -> Unit,
    onToggleStep: (String) -> Unit,
    onMarkStepsReviewed: () -> Unit,
    onResetSteps: () -> Unit,
    onAddFieldRecord: (capabilityName: String, status: CapabilityStatus, toolVersion: String, note: String) -> Unit,
    onDeleteFieldRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var showAddRecordDialog by rememberSaveable(profile.id) { mutableStateOf(false) }

    val isFavorite = profile.id in localState.favoriteIds
    val progress = localState.stepProgress[profile.id]
    val checkedIds = progress?.checkedStepIds.orEmpty()
    val needsReview = VehicleLibraryStateCodec.needsReview(progress, profile.contentVersion)
    val localRecords = remember(localState.fieldTestRecords, profile.id) {
        localState.fieldTestRecords.filter { it.profileId == profile.id }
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
        modifier = modifier.fillMaxSize(),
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
                onGoConnectClick = onGoConnectClick,
            )
        }

        item(key = "tabs-${profile.id}") {
            FlatTabRow(
                tabs = listOf(
                    stringResource(R.string.vl_tab_quick),
                    stringResource(R.string.vl_tab_guide),
                    stringResource(R.string.vl_tab_records),
                ),
                selectedTabIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                minWidth = 76.dp,
                maxWidth = 128.dp,
            )
        }

        when (selectedTab) {
            0 -> {
                item(key = "steps-summary-${profile.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = stringResource(
                                R.string.vl_steps_progress,
                                checkedIds.size,
                                profile.quickSteps.size,
                            ),
                            description = stringResource(R.string.vl_steps_check_note),
                            trailing = {
                                FlatButton(onClick = onResetSteps, enabled = checkedIds.isNotEmpty()) {
                                    Text(stringResource(R.string.vl_steps_reset))
                                }
                            },
                        )
                        if (needsReview) {
                            ReviewBanner(onMarkReviewed = onMarkStepsReviewed)
                        }
                    }
                }
                items(
                    items = profile.quickSteps,
                    key = { "${profile.id}-step-${it.id}" },
                ) { step ->
                    QuickStepCard(
                        step = step,
                        checked = step.id in checkedIds,
                        onToggleChecked = { onToggleStep(step.id) },
                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderCard(
    profile: VehicleLibraryProfile,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onCopyInfo: () -> Unit,
    onGoConnectClick: () -> Unit,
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

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusTag(profile.accessSummaryBadge, MiuixTheme.colorScheme.primary)
                StatusTag(profile.wallpaperSummaryBadge, MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }

            HorizontalDivider()

            InfoRow(stringResource(R.string.vl_field_platform), profile.platform ?: unconfirmed)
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
            InfoRow(stringResource(R.string.vl_field_storage), profile.storageLabel ?: unconfirmed)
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
                Button(onClick = onCopyInfo, minHeight = 44.dp) {
                    Text(stringResource(R.string.vl_copy_device_info))
                }
                Button(
                    onClick = onGoConnectClick,
                    minHeight = 44.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(stringResource(R.string.vl_go_connect))
                }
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
private fun ReviewBanner(onMarkReviewed: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vl_steps_review_warning),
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
    onToggleChecked: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                        Text(
                            text = "${stringResource(R.string.vl_step_label, step.stepNumber)} · ${step.title}",
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                        )
                        CapabilityStatusBadge(step.evidenceStatus)
                    }
                }
            }

            if (step.menuPath.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_menu), step.menuPath)
            }
            if (step.preconditions.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_preconditions), step.preconditions)
            }
            if (step.expectedResult.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_expected), step.expectedResult)
            }
            if (step.stopConditions.isNotBlank()) {
                StepDetailLine(stringResource(R.string.vl_step_stop), step.stopConditions, highlightColor = MiuixTheme.colorScheme.error)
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
                    source.date?.let {
                        Text(
                            text = stringResource(R.string.vl_cap_date, it),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    source.licenseNote?.let {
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
internal fun CapabilityStatusBadge(status: CapabilityStatus) {
    val color = when (status) {
        CapabilityStatus.VERIFIED -> Success
        CapabilityStatus.OBSERVED -> MiuixTheme.colorScheme.primary
        CapabilityStatus.REPORTED -> Warning
        CapabilityStatus.FAILED -> MiuixTheme.colorScheme.error
        CapabilityStatus.UNKNOWN -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    StatusTag(text = stringResource(status.labelRes()), color = color)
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
) {
    val bg = if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f) else MiuixTheme.colorScheme.secondaryContainer
    val fg = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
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
