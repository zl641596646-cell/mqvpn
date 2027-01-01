// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mqvpn.app.ui.EnumDropdownField
import com.mqvpn.app.ui.SettingsViewModel
import com.mqvpn.app.ui.components.DetailScreen
import com.mqvpn.app.ui.theme.LocalMqColors
import com.mqvpn.sdk.core.model.MqvpnConfig

@Composable
fun HybridDetailScreen(settingsVm: SettingsViewModel, onBack: () -> Unit) {
    val c = LocalMqColors.current
    val s by settingsVm.draft.collectAsStateWithLifecycle()
    val editable by settingsVm.isEditable.collectAsStateWithLifecycle()
    val d = s ?: return
    DetailScreen("TCP 加速", onBack) {
        Text(
            "通过独立网络通道传输 TCP 流量，从而利用多条网络连接。服务器必须支持混合传输功能，否则 TCP 连接将无法使用。",
            color = c.t2, fontSize = 13.sp, lineHeight = 19.sp,
        )
        EnumDropdownField(
            label = "TCP 传输模式",
            options = MqvpnConfig.HybridTcpMode.entries,
            selected = d.hybridTcpModeEnum(),
            displayName = {
                when (it.name.uppercase()) {
                    "AUTO" -> "自动选择"
                    "STREAM" -> "流式传输"
                    "RAW" -> "原始传输"
                    else -> it.name
                }
            },
            onSelect = { m -> settingsVm.update { it.copy(hybridTcpMode = m.name) } },
            enabled = editable,
        )
        Text("自动模式会按连接情况选择；流式传输始终使用专用通道；原始传输不会使用该通道。",
            color = c.t2, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
