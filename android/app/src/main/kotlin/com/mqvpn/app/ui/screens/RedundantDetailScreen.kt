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
import com.mqvpn.app.ui.SettingsViewModel
import com.mqvpn.app.ui.components.DetailScreen
import com.mqvpn.app.ui.theme.LocalMqColors

@Composable
fun RedundantDetailScreen(settingsVm: SettingsViewModel, onBack: () -> Unit) {
    val c = LocalMqColors.current
    val s by settingsVm.draft.collectAsStateWithLifecycle()
    val errors by settingsVm.fieldErrors.collectAsStateWithLifecycle()
    val editable by settingsVm.isEditable.collectAsStateWithLifecycle()
    val d = s ?: return
    DetailScreen("冗余传输", onBack) {
        Text(
            "通过多条网络连接同时发送 UDP 数据包副本，在某条连接中断时帮助直播等实时业务保持运行。使用两条连接时流量最多约为两倍，三条连接时最多约为三倍。",
            color = c.t2, fontSize = 13.sp, lineHeight = 19.sp,
        )
        OutlinedTextField(
            value = d.redundantPorts,
            onValueChange = { t -> settingsVm.update { it.copy(redundantPorts = t) } },
            label = { Text("UDP 端口") },
            supportingText = {
                Text(errors["redundantPorts"] ?: "留空表示复制所有 UDP 流量。最多填写 ${DemoSettings.MAX_REDUNDANT_PORTS} 个端口，使用英文逗号分隔。")
            },
            isError = errors.containsKey("redundantPorts"),
            singleLine = true,
            enabled = editable,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
