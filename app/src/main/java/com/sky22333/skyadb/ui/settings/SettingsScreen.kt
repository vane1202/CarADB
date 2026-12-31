package com.sky22333.skyadb.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.R
import com.sky22333.skyadb.data.ThemeMode
import com.sky22333.skyadb.discovery.ScanRangeParser
import com.sky22333.skyadb.i18n.AppLanguage
import com.sky22333.skyadb.scrcpy.MirrorQualityPreset
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.CarAdbLogoMark
import com.sky22333.skyadb.ui.components.HalcyonCurvedHeroBackdrop
import com.sky22333.skyadb.ui.components.HalcyonRecessedPanel
import com.sky22333.skyadb.ui.components.HalcyonStatusBarSpacer
import com.sky22333.skyadb.ui.components.HalcyonStatusPill
import com.sky22333.skyadb.ui.components.PopupAnchor
import com.sky22333.skyadb.ui.components.TextField
import com.sky22333.skyadb.ui.theme.AdbManagerTheme
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme
import com.sky22333.skyadb.validation.NetworkInputValidator
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Clear
import top.yukonga.miuix.kmp.icon.extended.Forward
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Report
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.icon.extended.Timer
import top.yukonga.miuix.kmp.icon.extended.Translate
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

private val SettingsMaxContentWidth = 720.dp

@Composable
fun SettingsScreen(
    bottomPadding: Dp = 0.dp,
    onDiagnosticsClick: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsContent(
        bottomPadding = bottomPadding,
        uiState = uiState,
        onDefaultPortChanged = viewModel::onDefaultPortChanged,
        onConnectionTimeoutChanged = viewModel::onConnectionTimeoutChanged,
        onCommandTimeoutChanged = viewModel::onCommandTimeoutChanged,
        onScanRangesChanged = viewModel::onScanRangesChanged,
        onThemeModeSelected = viewModel::onThemeModeSelected,
        onMirrorQualityPresetSelected = viewModel::onMirrorQualityPresetSelected,
        onLanguageSelected = viewModel::onLanguageSelected,
        onClearRecentDevicesClicked = viewModel::onClearRecentDevicesClicked,
        onDiagnosticsClick = onDiagnosticsClick,
    )
}

@Composable
private fun SettingsContent(
    bottomPadding: Dp = 0.dp,
    uiState: SettingsUiState,
    onDefaultPortChanged: (String) -> Unit,
    onConnectionTimeoutChanged: (String) -> Unit,
    onCommandTimeoutChanged: (String) -> Unit,
    onScanRangesChanged: (String) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onMirrorQualityPresetSelected: (MirrorQualityPreset) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onClearRecentDevicesClicked: () -> Unit,
    onDiagnosticsClick: () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val uriHandler = LocalUriHandler.current
    val configuration = LocalConfiguration.current
    var language by remember(configuration) { mutableStateOf(AppLanguage.current()) }
    var editing by rememberSaveable { mutableStateOf<SettingField?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("settings_screen_root"),
    ) {
        HalcyonStatusBarSpacer()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = AppDimens.ScreenPadding + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Curved Dark Halcyon Hero + Centered Network Settings Panel
            item(key = "settings_hero_and_network") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HalcyonCurvedHeroBackdrop(height = 192.dp)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = SettingsMaxContentWidth)
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                CarAdbLogoMark(
                                    size = 24.dp,
                                    primaryColor = colors.onHero,
                                    accentColor = colors.accent,
                                )
                                Text(
                                    text = stringResource(R.string.settings_title),
                                    color = colors.onHeroSecondary,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HalcyonStatusPill(
                                    text = stringResource(R.string.settings_hero_mode_pill),
                                    foregroundColor = Color(0xFF4AE8BC),
                                    backgroundColor = Color(0x2A00C896),
                                )
                                Text(
                                    text = BuildConfig.GIT_COMMIT,
                                    color = colors.onHeroSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "CarADB",
                                    color = colors.onHero,
                                    fontSize = 21.sp,
                                    lineHeight = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_hero_version_fmt,
                                        BuildConfig.VERSION_NAME,
                                        BuildConfig.VERSION_CODE,
                                    ),
                                    color = colors.onHeroSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        SettingsCenteredSlot {
                            HalcyonRecessedPanel(
                                title = stringResource(R.string.settings_panel_network),
                                meta = stringResource(R.string.settings_panel_network_meta),
                            ) {
                                SettingsCardGroup {
                                    SettingField.entries.forEachIndexed { index, field ->
                                        ArrowPreference(
                                            title = stringResource(field.titleRes),
                                            startAction = { PreferenceIcon(field.icon) },
                                            endActions = {
                                                Text(
                                                    text = field.displayValue(uiState),
                                                    modifier = Modifier.widthIn(max = 220.dp),
                                                    color = colors.text2,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 12.5.sp,
                                                    textAlign = TextAlign.End,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                            onClick = { editing = field },
                                        )
                                        if (index < SettingField.entries.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = colors.border,
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Display & Experience Panel
            item(key = "settings_display") {
                SettingsCenteredSlot {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.settings_panel_display),
                        meta = stringResource(R.string.settings_panel_display_meta),
                    ) {
                        SettingsCardGroup {
                            PopupAnchor {
                                OverlayDropdownPreference(
                                    title = stringResource(R.string.settings_mirror_quality_title),
                                    items = MirrorQualityPreset.entries.map { stringResource(it.labelRes) },
                                    selectedIndex = MirrorQualityPreset.entries.indexOf(uiState.mirrorQualityPreset),
                                    onSelectedIndexChange = { onMirrorQualityPresetSelected(MirrorQualityPreset.entries[it]) },
                                    startAction = { PreferenceIcon(MiuixIcons.Tune) },
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            PopupAnchor {
                                OverlayDropdownPreference(
                                    title = stringResource(R.string.settings_theme_mode_title),
                                    items = ThemeMode.entries.map { stringResource(it.labelRes) },
                                    selectedIndex = ThemeMode.entries.indexOf(uiState.themeMode),
                                    onSelectedIndexChange = { onThemeModeSelected(ThemeMode.entries[it]) },
                                    startAction = { PreferenceIcon(MiuixIcons.Theme) },
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            PopupAnchor {
                                OverlayDropdownPreference(
                                    title = stringResource(R.string.settings_language),
                                    items = AppLanguage.entries.map { stringResource(it.labelRes) },
                                    selectedIndex = AppLanguage.entries.indexOf(language),
                                    onSelectedIndexChange = {
                                        language = AppLanguage.entries[it]
                                        onLanguageSelected(language)
                                    },
                                    startAction = { PreferenceIcon(MiuixIcons.Translate) },
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Diagnostics & Maintenance Panel
            item(key = "settings_maintenance") {
                SettingsCenteredSlot {
                    HalcyonRecessedPanel(
                        title = stringResource(R.string.settings_panel_maintenance),
                        meta = stringResource(R.string.settings_panel_maintenance_meta),
                    ) {
                        SettingsCardGroup {
                            ArrowPreference(
                                title = stringResource(R.string.settings_diagnostics_title),
                                startAction = { PreferenceIcon(MiuixIcons.Report) },
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                onClick = onDiagnosticsClick,
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            ArrowPreference(
                                title = stringResource(R.string.settings_clear_recent_devices_title),
                                startAction = { PreferenceIcon(MiuixIcons.Clear) },
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                onClick = onClearRecentDevicesClicked,
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            ArrowPreference(
                                title = stringResource(R.string.settings_project_url_title),
                                startAction = { PreferenceIcon(MiuixIcons.Forward) },
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                onClick = { uriHandler.openUri(ProjectUrl) },
                            )
                        }
                    }
                }
            }
        }
    }

    editing?.let { field ->
        SettingEditor(
            field = field,
            initialValue = field.value(uiState),
            onDismiss = { editing = null },
            onSave = { value ->
                when (field) {
                    SettingField.Port -> onDefaultPortChanged(value)
                    SettingField.ConnectionTimeout -> onConnectionTimeoutChanged(value)
                    SettingField.CommandTimeout -> onCommandTimeoutChanged(value)
                    SettingField.ScanRanges -> onScanRangesChanged(value)
                }
                editing = null
            },
        )
    }
}

@Composable
private fun SettingsCenteredSlot(
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = SettingsMaxContentWidth)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsCardGroup(
    content: @Composable () -> Unit,
) {
    val colors = CarAdbTheme.colors
    val shape = RoundedCornerShape(AppDimens.CardRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(BorderStroke(1.dp, colors.border), shape),
    ) {
        content()
    }
}

private enum class SettingField(val titleRes: Int, val icon: ImageVector) {
    Port(R.string.settings_default_port_title, MiuixIcons.Link),
    ConnectionTimeout(R.string.settings_connection_timeout_title, MiuixIcons.Timer),
    CommandTimeout(R.string.settings_command_timeout_title, MiuixIcons.Timer),
    ScanRanges(R.string.settings_scan_ranges_title, MiuixIcons.Search);

    fun value(state: SettingsUiState): String = when (this) {
        Port -> state.defaultPort
        ConnectionTimeout -> state.connectionTimeoutSeconds
        CommandTimeout -> state.commandTimeoutSeconds
        ScanRanges -> state.scanRanges
    }

    @Composable
    fun displayValue(state: SettingsUiState): String = when (this) {
        ConnectionTimeout, CommandTimeout -> "${value(state)} ${stringResource(R.string.unit_seconds)}"
        else -> value(state).replace('\n', ' ')
    }
}

@Composable
private fun SettingEditor(field: SettingField, initialValue: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val context = LocalContext.current
    var draft by rememberSaveable(field) { mutableStateOf(initialValue) }
    val error = when (field) {
        SettingField.Port -> NetworkInputValidator.portError(draft)?.resolve(context)
        SettingField.ConnectionTimeout, SettingField.CommandTimeout -> when {
            draft.isBlank() -> stringResource(R.string.settings_timeout_required)
            draft.toIntOrNull() !in 1..300 -> stringResource(R.string.settings_timeout_range)
            else -> null
        }
        SettingField.ScanRanges -> ScanRangeParser.validationError(draft)?.resolve(context)
    }
    WindowDialog(show = true, onDismissRequest = onDismiss, title = stringResource(field.titleRes)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(
                modifier = Modifier.fillMaxWidth(),
                value = draft,
                onValueChange = { value ->
                    draft = when (field) {
                        SettingField.Port -> value.filter(Char::isDigit).take(5)
                        SettingField.ConnectionTimeout, SettingField.CommandTimeout -> value.filter(Char::isDigit).take(3)
                        SettingField.ScanRanges -> value.lineSequence().joinToString("\n") { it.trim().take(32) }
                    }
                },
                label = if (field == SettingField.ScanRanges) stringResource(R.string.settings_scan_ranges_placeholder) else "",
                useLabelAsPlaceholder = true,
                singleLine = field != SettingField.ScanRanges,
                minLines = 1,
                maxLines = if (field == SettingField.ScanRanges) 4 else 1,
                keyboardOptions = KeyboardOptions(keyboardType = if (field == SettingField.ScanRanges) KeyboardType.Text else KeyboardType.Number),
            )
            error?.let { Text(it, color = MiuixTheme.colorScheme.error, style = MiuixTheme.textStyles.footnote1) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_cancel)) }
                Button(onClick = { onSave(draft) }, enabled = error == null, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) {
                    Text(stringResource(R.string.action_confirm))
                }
            }
        }
    }
}

@Composable
private fun PreferenceIcon(icon: ImageVector) {
    val colors = CarAdbTheme.colors
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = colors.text2,
        )
    }
}

private const val ProjectUrl = "https://github.com/sky22333/skyadb"

@Preview(name = "Settings", showBackground = true, widthDp = 390)
@Composable
private fun SettingsContentPreview() {
    AdbManagerTheme {
        SettingsContent(
            uiState = SettingsUiState(),
            onDefaultPortChanged = {},
            onConnectionTimeoutChanged = {},
            onCommandTimeoutChanged = {},
            onScanRangesChanged = {},
            onThemeModeSelected = {},
            onMirrorQualityPresetSelected = {},
            onLanguageSelected = {},
            onClearRecentDevicesClicked = {},
            onDiagnosticsClick = {},
        )
    }
}
