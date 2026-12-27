package com.sky22333.skyadb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sky22333.skyadb.model.ConnectionState
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.ui.theme.CarAdbTheme

@Composable
fun AppStatusBadge(
    state: ConnectionState,
    modifier: Modifier = Modifier,
) {
    val colors = CarAdbTheme.colors
    val (fg, bg) = when (state) {
        ConnectionState.Connected -> colors.success to colors.successContainer
        ConnectionState.Offline -> colors.warning to colors.warningContainer
        ConnectionState.Disconnected -> colors.text3 to colors.surface2
    }

    Box(
        modifier = modifier
            .background(color = bg, shape = RoundedCornerShape(AppDimens.PillRadius))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = stringResource(state.labelRes),
            color = fg,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}
