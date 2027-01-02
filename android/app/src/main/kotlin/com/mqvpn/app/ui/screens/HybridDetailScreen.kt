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
            "将 TCP 流量放到独立通道中，以便同时利用多条网络连接。服务器必须支持混合 TCP 模式，否则 TCP 连接将无法正常工作。",
            color = c.t2, fontSize = 13.sp, lineHeight = 19.sp,
        )
        EnumDropdownField(
            label = "TCP 模式",
            options = MqvpnConfig.HybridTcpMode.entries,
            selected = d.hybridTcpModeEnum(),
            displayName = { mode ->
                when (mode) {
                    MqvpnConfig.HybridTcpMode.AUTO -> "自动"
                    MqvpnConfig.HybridTcpMode.STREAM -> "流媒体优先"
                    MqvpnConfig.HybridTcpMode.RAW -> "原始 TCP"
                }
            },
            onSelect = { m -> settingsVm.update { it.copy(hybridTcpMode = m.name) } },
            enabled = editable,
        )
        Text("自动：按连接类型决定；流媒体：始终使用该通道；原始模式：不使用该通道。", color = c.t2, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
