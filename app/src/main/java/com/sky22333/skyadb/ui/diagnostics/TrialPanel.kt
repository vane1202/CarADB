package com.sky22333.skyadb.ui.diagnostics

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sky22333.skyadb.BuildConfig
import com.sky22333.skyadb.R
import com.sky22333.skyadb.diagnostics.TrialLog
import com.sky22333.skyadb.ui.components.Button
import com.sky22333.skyadb.ui.components.SectionHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun TrialPanel(details: Boolean = false) {
    if (!BuildConfig.DEBUG) return
    val state by TrialLog.status.collectAsState()
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun save(uri: Uri?) {
        busy = true
        scope.launch {
            try {
                val name = TrialLog.export(uri)
                message = if (uri == null) resources.getString(R.string.trial_saved, name)
                    else resources.getString(R.string.trial_done)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = resources.getString(R.string.trial_error)
            } finally {
                busy = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        if (it != null) save(it)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.trial_title), stringResource(R.string.trial_count, state.count))
        if (state.failed) Text(stringResource(R.string.trial_warning))
        if (details) state.recent.forEach { Text(it, style = MiuixTheme.textStyles.body2) }
        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy && state.count > 0, onClick = {
            if (Build.VERSION.SDK_INT >= 29) save(null) else picker.launch(TrialLog.filename())
        }) { Text(stringResource(if (busy) R.string.trial_busy else R.string.trial_export)) }
        if (message.isNotEmpty()) Text(message, color = MiuixTheme.colorScheme.primary)
    }
}
