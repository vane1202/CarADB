package com.sky22333.skyadb.ui.device

import com.sky22333.skyadb.diagnostics.TrialEvent
import com.sky22333.skyadb.diagnostics.TrialLog
import android.content.ClipData
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.skyadb.AppServices
import com.sky22333.skyadb.vehicle.library.ConnectedDeviceIdentity
import com.sky22333.skyadb.vehicle.library.VehicleLibraryMatcher
import com.sky22333.skyadb.vehicle.library.VehicleMatchResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sky22333.skyadb.R
import com.sky22333.skyadb.diagnostics.DiagnosticFormatter
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.SectionHeader
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.vehicle.VehicleError
import com.sky22333.skyadb.vehicle.VehicleProfile
import com.sky22333.skyadb.vehicle.VehicleQuery
import com.sky22333.skyadb.vehicle.VehicleSessionState
import com.sky22333.skyadb.vehicle.VehicleSnapshot
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun VehicleInfoCard(
    state: VehicleSessionState,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRefresh: () -> Unit,
    onOpenVehicleLibrary: ((String) -> Unit)? = null,
) {
    val toggleLabel = stringResource(if (expanded) R.string.action_collapse else R.string.action_expand)
    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = toggleLabel, onClick = onToggle)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppDimens.CompactGap),
            ) {
                Text(stringResource(R.string.vehicle_title), modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.subtitle)
                Text(toggleLabel, color = MiuixTheme.colorScheme.primary, style = MiuixTheme.textStyles.body2)
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val snapshot = state.snapshot
                    when {
                        state.failed -> {
                            Note(stringResource(R.string.vehicle_read_failed))
                            Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                        state.loading || snapshot == null -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Note(stringResource(R.string.vehicle_loading))
                        }
                        else -> VehicleDetails(snapshot, onRefresh, onOpenVehicleLibrary)
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleDetails(
    snapshot: VehicleSnapshot,
    onRefresh: () -> Unit,
    onOpenVehicleLibrary: ((String) -> Unit)? = null,
) {
    val profile = when (snapshot.profile) {
        VehicleProfile.H6 -> R.string.vehicle_h6
        VehicleProfile.H6_UNVERIFIED -> R.string.vehicle_unverified
        VehicleProfile.GENERIC -> R.string.vehicle_generic
    }
    SectionHeader(
        title = stringResource(profile),
        description = stringResource(
            R.string.vehicle_measured_at,
            DiagnosticFormatter.formatTime(snapshot.capturedAtMillis),
            snapshot.elapsedMillis,
        ),
    )
    VehicleActions(snapshot, onRefresh)
    if (onOpenVehicleLibrary != null) {
        LaunchedEffect(Unit) { AppServices.vehicleLibraryRepository.loadIfNeeded() }
        val catalog by AppServices.vehicleLibraryRepository.catalog.collectAsStateWithLifecycle()
        val matchResult = VehicleLibraryMatcher.match(
            connected = ConnectedDeviceIdentity(
                manufacturer = snapshot.manufacturer,
                model = snapshot.model,
                device = snapshot.device,
                androidRelease = snapshot.androidVersion,
                sdk = snapshot.sdk,
            ),
            profiles = catalog.profiles,
        )
        when (matchResult) {
            is VehicleMatchResult.Matched -> Button(
                onClick = { onOpenVehicleLibrary(matchResult.candidate.profile.id) },
                modifier = Modifier.fillMaxWidth(),
                minHeight = 44.dp,
            ) {
                Text(stringResource(R.string.vl_open_library_from_device))
            }
            is VehicleMatchResult.PossibleMatches -> Button(
                onClick = { onOpenVehicleLibrary(matchResult.candidates.first().profile.id) },
                modifier = Modifier.fillMaxWidth(),
                minHeight = 44.dp,
            ) {
                Text(stringResource(R.string.vl_open_library_possible))
            }
            VehicleMatchResult.Disconnected, VehicleMatchResult.UnknownDevice -> Unit
        }
    }
    val errors = snapshot.errors.values
    if (VehicleError.DENIED in errors) Note(stringResource(R.string.vehicle_denied_hint))
    if (errors.any { it == VehicleError.TIMEOUT || it == VehicleError.FAILED || it == VehicleError.INVALID }) {
        Note(stringResource(R.string.vehicle_retry_hint))
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 520.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SystemFields(snapshot, Modifier.weight(1f))
                DisplayAndStorageFields(snapshot, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(AppDimens.SectionGap)) {
                SystemFields(snapshot)
                DisplayAndStorageFields(snapshot)
            }
        }
    }
    Note(stringResource(R.string.vehicle_disabled_hint))
}

@Composable
private fun VehicleActions(snapshot: VehicleSnapshot, onRefresh: () -> Unit) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copyLabel = stringResource(R.string.vehicle_copy)
    val copied = stringResource(R.string.files_copied)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppDimens.CompactGap)) {
        Button(onClick = onRefresh, modifier = Modifier.weight(1f), minHeight = 48.dp) {
            Text(stringResource(R.string.action_refresh), textAlign = TextAlign.Center)
        }
        Button(
            onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(copyLabel, snapshot.redactedSummary())))
                    TrialLog.record(TrialEvent.COPY)
                    Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.weight(1.6f),
            minHeight = 48.dp,
        ) {
            Text(copyLabel, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SystemFields(snapshot: VehicleSnapshot, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppDimens.CompactGap)) {
        with(snapshot) {
            SectionHeader(title = stringResource(R.string.vehicle_system))
            Field(R.string.device_info_manufacturer, VehicleQuery.MANUFACTURER, manufacturer)
            Field(R.string.device_info_model, VehicleQuery.MODEL, model)
            Field(R.string.device_info_device, VehicleQuery.DEVICE, device)
            Field(R.string.device_info_android_version, VehicleQuery.ANDROID_VERSION, androidVersion)
            Field(R.string.vehicle_sdk, VehicleQuery.SDK, sdk?.toString())
            Field(R.string.vehicle_abi, VehicleQuery.ABI_LIST, abiList)
            Field(R.string.vehicle_board, VehicleQuery.BOARD_PLATFORM, boardPlatform)
            Field(R.string.vehicle_hardware, VehicleQuery.HARDWARE, hardware)
            Field(R.string.vehicle_present, VehicleQuery.CPU_PRESENT, presentCores?.toString())
            Field(R.string.vehicle_memory_total, VehicleQuery.MEMORY, memoryTotal)
            Field(R.string.vehicle_memory_available, VehicleQuery.MEMORY, memoryAvailable)
        }
    }
}

@Composable
private fun DisplayAndStorageFields(snapshot: VehicleSnapshot, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppDimens.CompactGap)) {
        with(snapshot) {
            SectionHeader(title = stringResource(R.string.vehicle_display))
            Field(R.string.vehicle_size, VehicleQuery.SIZE, physicalSize)
            Field(R.string.vehicle_override_size, VehicleQuery.SIZE, overrideSize)
            Field(R.string.vehicle_density, VehicleQuery.DENSITY, physicalDensity?.let { "$it dpi" })
            Field(R.string.vehicle_override_density, VehicleQuery.DENSITY, overrideDensity?.let { "$it dpi" })
            Field(R.string.vehicle_data_total, VehicleQuery.STORAGE, storage?.let { "${it.totalKiB} KiB" })
            Field(R.string.vehicle_data_used, VehicleQuery.STORAGE, storage?.let { "${it.usedKiB} KiB" })
            Field(R.string.vehicle_data_available, VehicleQuery.STORAGE, storage?.let { "${it.availableKiB} KiB" })
            Field(R.string.vehicle_user, VehicleQuery.CURRENT_USER, currentUser?.toString())
            Field(R.string.vehicle_disabled, VehicleQuery.DISABLED_PACKAGES, disabledPackageCount?.toString())
            val policy = if (policyControl == "null") stringResource(R.string.vehicle_unset) else policyControl
            Field(R.string.vehicle_policy, VehicleQuery.POLICY_CONTROL, policy)
        }
    }
}

@Composable
private fun VehicleSnapshot.Field(@StringRes label: Int, query: VehicleQuery, value: String?) {
    val fallback = when (errors[query]) {
        VehicleError.DENIED -> R.string.vehicle_denied
        VehicleError.TIMEOUT -> R.string.vehicle_timeout
        VehicleError.FAILED -> R.string.vehicle_error
        VehicleError.INVALID -> R.string.vehicle_invalid
        VehicleError.UNAVAILABLE, null -> R.string.vehicle_unavailable
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(label),
            modifier = Modifier.weight(1f),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            style = MiuixTheme.textStyles.body2,
        )
        Text(
            value ?: stringResource(fallback),
            modifier = Modifier.weight(1.2f),
            textAlign = TextAlign.End,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.footnote1)
}
