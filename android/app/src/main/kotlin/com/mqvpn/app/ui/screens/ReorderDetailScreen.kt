// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mqvpn.app.data.DemoSettings
import com.mqvpn.app.ui.EnumDropdownField
import com.mqvpn.app.ui.SettingsViewModel
import com.mqvpn.app.ui.WarningColor
import com.mqvpn.app.ui.components.DetailScreen
import com.mqvpn.app.ui.theme.LocalMqColors
import com.mqvpn.sdk.core.model.MqvpnConfig

@Composable
fun ReorderDetailScreen(settingsVm: SettingsViewModel, onBack: () -> Unit) {
    val c = LocalMqColors.current
    val s by settingsVm.draft.collectAsStateWithLifecycle()
    val errors by settingsVm.fieldErrors.collectAsStateWithLifecycle()
    val editable by settingsVm.isEditable.collectAsStateWithLifecycle()
    val d = s ?: return
    DetailScreen("数据包顺序优化", onBack) {
        Text(
            "对多条连接到达顺序不一致的数据包重新排序，让应用按正确顺序接收数据。此功能仅处理下方端口中的 UDP 流量。",
            color = c.t2, fontSize = 13.sp, lineHeight = 19.sp,
        )
        EnumDropdownField(
            label = "优化方案",
            options = MqvpnConfig.ReorderProfile.entries,
            selected = d.reorderProfileEnum(),
            displayName = { profile ->
                when (profile) {
                    MqvpnConfig.ReorderProfile.CELLULAR_BOND -> "蜂窝网络优化"
                    MqvpnConfig.ReorderProfile.FIBER_LTE -> "光纤与 LTE 优化"
                }
            },
            onSelect = { p -> settingsVm.update { it.copy(reorderProfile = p.name) } },
            enabled = editable,
        )
        OutlinedTextField(
            value = d.reorderPorts,
            onValueChange = { t -> settingsVm.update { it.copy(reorderPorts = t) } },
            label = { Text("UDP 端口") },
            supportingText = { Text(errors["reorderPorts"] ?: "使用英文逗号分隔，例如：443") },
            isError = errors.containsKey("reorderPorts"),
            singleLine = true,
            enabled = editable,
            modifier = Modifier.fillMaxWidth(),
        )
        if (d.distinctValidPortCount() > DemoSettings.MAX_REORDER_PORTS) {
            Text("仅前 ${DemoSettings.MAX_REORDER_PORTS} 个端口会生效", color = WarningColor, fontSize = 12.sp)
        }
        val invalid = d.invalidPortTokens()
        if (invalid.isNotEmpty()) {
            Text("以下无效端口已忽略：" + invalid.joinToString(", "), color = WarningColor, fontSize = 12.sp)
        }
    }
}
