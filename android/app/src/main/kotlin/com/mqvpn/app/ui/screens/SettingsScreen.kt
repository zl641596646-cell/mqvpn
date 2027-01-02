// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mqvpn.app.data.ServerAddressField
import com.mqvpn.app.data.SplitChoice
import com.mqvpn.app.data.applySplitChoice
import com.mqvpn.app.data.splitChoice
import com.mqvpn.app.ui.LogEvent
import com.mqvpn.app.ui.MqvpnViewModel
import com.mqvpn.app.ui.PasteLinkButton
import com.mqvpn.app.ui.SettingsViewModel
import com.mqvpn.app.ui.components.Hairline
import com.mqvpn.app.ui.components.LAST_PATH_CAPTION
import com.mqvpn.app.ui.components.SectionLabel
import com.mqvpn.app.ui.components.ToggleRow
import com.mqvpn.app.ui.eventText
import com.mqvpn.app.ui.serverSchedulerLine
import com.mqvpn.app.ui.theme.LocalMqColors
import com.mqvpn.app.ui.theme.MqColors
import com.mqvpn.sdk.core.MqvpnSdk
import com.mqvpn.sdk.core.model.MqvpnState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PRIVACY_POLICY_URL = "https://docs.mqvpn.org/privacy"

// Copy: mqvpn-desktop/src/screens/Settings.svelte (Private DNS / IPv6 rows dropped: no Android equivalent);
// Advanced rows and Event log per the approved Android mock. Everything is locked while a session is live.
@Composable
fun SettingsScreen(
    vm: MqvpnViewModel,
    settingsVm: SettingsViewModel,
    onNavigate: (String) -> Unit,
    onOpenPaths: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalMqColors.current
    val draft by settingsVm.draft.collectAsStateWithLifecycle()
    val errors by settingsVm.fieldErrors.collectAsStateWithLifecycle()
    val saveError by settingsVm.saveError.collectAsStateWithLifecycle()
    val editable by settingsVm.isEditable.collectAsStateWithLifecycle()
    val state by vm.vpnState.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val s = draft ?: return

    // Shared with Setup via the ViewModel, so an unparsable entry follows the user
    // across screens instead of silently reverting to the last saved server.
    val addrText by settingsVm.addressText.collectAsStateWithLifecycle()
    val addr = addrText
        ?: if (s.serverAddress.isBlank()) "" else ServerAddressField.format(s.serverAddress, s.serverPort)
    val keyShown by settingsVm.keyShown.collectAsStateWithLifecycle()
    var advOpen by rememberSaveable { mutableStateOf(false) }
    var logOpen by rememberSaveable { mutableStateOf(false) }
    var btBlocked by rememberSaveable { mutableStateOf(false) }
    val parsed = ServerAddressField.parse(addr)
    val info = (state as? MqvpnState.Connected)?.tunnelInfo
    val applied = info?.takeIf { it.requestedScheduler != null }?.let { it.serverScheduler == it.requestedScheduler }

    Column(
        modifier.fillMaxSize().background(c.win).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("设置", color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SectionLabel("谷歌商店")
            MqCard(padding = PaddingValuesRows) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "连接牛逼VPN后，点击下方入口下载 Google Play 商店安装包。",
                        color = c.t2, fontSize = 12.sp, lineHeight = 18.sp,
                    )
                    TextButton(
                        { uriHandler.openUri("https://google-play.en.uptodown.com/android") },
                        Modifier.fillMaxWidth(),
                    ) {
                        Text("下载 Google Play 商店", color = c.accent, fontSize = 14.sp)
                    }
                    Text(
                        "下载页面由第三方应用分发平台提供；安装前请确认设备兼容 Google 服务。",
                        color = c.t2, fontSize = 10.5.sp, lineHeight = 16.sp,
                    )
                }
            }
        }
        if (!editable) Text("请先断开连接，再修改设置。", color = c.t2, fontSize = 12.5.sp, lineHeight = 19.sp)
        saveError?.let { Text(it, color = c.red, fontSize = 12.sp) }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SectionLabel("可信免费 VPN 服务")
            MqCard(padding = PaddingValuesRows) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "当前没有找到经过核实、明确允许公众免费使用的 mqvpn 兼容节点。mqvpn 必须连接专用 mqvpn 服务器；不会把普通 VPN 服务冒充成可用节点。",
                        color = c.t2, fontSize = 12.sp, lineHeight = 18.sp,
                    )
                    Text(
                        "下面仅是正规服务商的独立免费 VPN 入口，不可直接导入本应用，也不会自动连接。只有取得服务商明确授权且协议兼容的服务器，才会加入节点列表。",
                        color = c.t2, fontSize = 12.sp, lineHeight = 18.sp,
                    )
                    Hairline()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("如何获得 mqvpn 连接", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "需要一台已安装 mqvpn 服务端的 Linux 服务器，并由管理员提供 mqvpn:// 连接链接或二维码。链接包含访问密钥，请像密码一样保管。连接后，本应用才能把手机的 Wi‑Fi、移动网络等路径合并使用。",
                            color = c.t2, fontSize = 11.sp, lineHeight = 16.sp,
                        )
                        TextButton({ uriHandler.openUri("https://docs.mqvpn.org/guide/getting-started") }, Modifier.fillMaxWidth()) {
                            Text("查看 mqvpn 官方服务器搭建指南", color = c.accent, fontSize = 12.sp)
                        }
                    }
                    Hairline()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Proton VPN Free", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("官方免费方案 · 不限流量 · 服务器由服务商自动分配", color = c.t2, fontSize = 11.sp)
                        TextButton({ uriHandler.openUri("https://protonvpn.com/free-vpn") }, Modifier.fillMaxWidth()) {
                            Text("打开 Proton VPN 官方页面", color = c.accent, fontSize = 12.sp)
                        }
                    }
                    Hairline()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Windscribe Free", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("官方免费方案 · 每月 10 GB（验证邮箱后）或 2 GB", color = c.t2, fontSize = 11.sp)
                        TextButton({ uriHandler.openUri("https://windscribe.com/features/use-for-free") }, Modifier.fillMaxWidth()) {
                            Text("打开 Windscribe 官方页面", color = c.accent, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SectionLabel("服务器")
            MqCard(padding = PaddingValuesRows) {
                Column {
                    PasteLinkButton(settingsVm)
                    Hairline()
                    Column(Modifier.padding(vertical = 8.dp)) {
                        OutlinedTextField(
                            value = addr,
                            onValueChange = settingsVm::editAddress,
                            label = { Text("地址") },
                            isError = parsed == null || errors.containsKey("serverAddress") || errors.containsKey("serverPort"),
                            supportingText = {
                                if (parsed == null) Text("请输入服务器地址，例如 vpn.example.com:443")
                                else (errors["serverAddress"] ?: errors["serverPort"])?.let { Text(it) }
                            },
                            singleLine = true,
                            enabled = editable,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Hairline()
                    Column(Modifier.padding(vertical = 8.dp)) {
                        OutlinedTextField(
                            value = s.tlsServerName,
                            onValueChange = { t -> settingsVm.update { it.copy(tlsServerName = t) } },
                            label = { Text("TLS 服务器名称") },
                            placeholder = { Text("与服务器地址相同") },
                            supportingText = { Text("如果通过 IP 地址连接，请填写服务器证书上的名称") },
                            singleLine = true,
                            enabled = editable,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Hairline()
                    Column(Modifier.padding(vertical = 8.dp)) {
                        OutlinedTextField(
                            value = s.authKey,
                            onValueChange = { t -> settingsVm.update { it.copy(authKey = t) } },
                            label = { Text("访问密钥") },
                            singleLine = true,
                            enabled = editable,
                            visualTransformation = if (keyShown) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = { TextButton(settingsVm::toggleKeyShown) { Text(if (keyShown) "隐藏" else "显示", color = c.accent, fontSize = 12.sp) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Hairline()
                    if (s.serverPin.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("已固定服务器密钥", color = c.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton({ settingsVm.update { it.copy(serverPin = "") } }, enabled = editable) {
                                Text("移除", color = c.accent, fontSize = 12.sp)
                            }
                        }
                    } else {
                        ToggleRow("信任自签名证书", "仅用于你自己管理的测试服务器", s.insecure, editable, last = true) { v ->
                            settingsVm.update { it.copy(insecure = v) }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            SectionLabel("连接保护")
            MqCard(padding = PaddingValuesRows) {
                Column {
                    ToggleRow("网络锁定开关", "VPN 意外断开时阻止所有网络流量，防止数据泄漏", s.killSwitch, editable, last = false) { v ->
                        settingsVm.update { it.copy(killSwitch = v) }
                    }
                    ToggleRow("自动重新连接", "无法连接服务器时，每 5 秒重试一次", s.autoReconnect, editable, last = true) { v ->
                        settingsVm.update { it.copy(autoReconnect = v) }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Disclosure("高级设置", advOpen) { advOpen = !advOpen }
            if (advOpen) MqCard(padding = PaddingValuesRows) {
                Column {
                    Column(Modifier.padding(vertical = 11.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("流量分配方式", color = c.text, fontSize = 13.sp)
                        val choice = s.splitChoice()
                        for ((opt, label, dim) in SPLIT_OPTIONS) {
                            SplitRadio(opt == choice, editable, label, dim, c) {
                                // Re-clicking the shown option must not rewrite a preserved legacy combo.
                                if (opt != choice) settingsVm.update { it.applySplitChoice(opt) }
                            }
                            if (opt == choice && applied != null) {
                                val note = if (applied) "✓ 已由服务器应用" else info?.let(::serverSchedulerLine) ?: "尚未由服务器应用"
                                Text(note, color = if (applied) c.t2 else c.orange, fontSize = 11.sp, modifier = Modifier.padding(start = 26.dp))
                            }
                            if (opt == SplitChoice.REDUNDANT && opt == choice) {
                                Text(
                                    "选择 UDP 端口 ›", color = c.accent, fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 26.dp).clickable { onNavigate("redundantDetail") },
                                )
                            }
                            if (opt == SplitChoice.BACKUP && opt == choice) {
                                Text(
                                    "选择备用连接 ›", color = c.accent, fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 26.dp).clickable(onClick = onOpenPaths),
                                )
                            }
                        }
                    }
                    Hairline()
                    ToggleRow(
                        "优化数据包顺序",
                        "重新排列通过不同网络到达的数据包" +
                            s.reorderPorts.trim().takeIf { it.isNotEmpty() }
                                ?.let { " (UDP port${if (',' in it) "s" else ""} $it)" }.orEmpty(),
                        s.reorderEnabled, editable, last = false, onOpen = { onNavigate("reorderDetail") },
                    ) { v -> settingsVm.update { it.copy(reorderEnabled = v) } }
                    errors["reorderPorts"]?.let { Text(it, color = c.red, fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp)) }
                    ToggleRow(
                        "TCP 加速",
                        "为 TCP 流量使用独立通道 — " + s.hybridTcpModeEnum().name.lowercase().replaceFirstChar(Char::uppercase),
                        s.hybridEnabled, editable, last = false, onOpen = { onNavigate("hybridDetail") },
                    ) { v -> settingsVm.update { it.copy(hybridEnabled = v) } }
                    ToggleRow(
                        "自动调整数据包大小",
                        "适用于会丢弃大型数据包的网络。服务器也必须启用 PMTUD。",
                        s.pmtud, editable, last = false,
                    ) { v -> settingsVm.update { it.copy(pmtud = v) } }
                    ToggleRow("蓝牙连接", "允许使用已配对手机的网络作为额外路径", s.bluetoothPathEnabled, editable, last = false) { v ->
                        // Same rule as Paths: never leave zero enabled connections.
                        if (v || s.copy(bluetoothPathEnabled = false).pathPolicyValid()) {
                            btBlocked = false
                            settingsVm.update { it.copy(bluetoothPathEnabled = v) }
                        } else btBlocked = true
                    }
                    if (btBlocked) Text(LAST_PATH_CAPTION, color = c.red, fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Column(Modifier.padding(vertical = 8.dp)) {
                        OutlinedTextField(
                            value = s.dnsServers,
                            onValueChange = { t -> settingsVm.update { it.copy(dnsServers = t) } },
                            label = { Text("DNS 服务器") },
                            placeholder = { Text("8.8.8.8, 1.1.1.1") },
                            supportingText = { Text(errors["dnsServers"] ?: "输入 IPv4 或 IPv6 地址，多个地址用逗号分隔。留空则使用默认设置。") },
                            isError = errors.containsKey("dnsServers"),
                            singleLine = true,
                            enabled = editable,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Disclosure("Event log (${events.size})", logOpen) { logOpen = !logOpen }
            if (logOpen) MqCard(padding = PaddingValuesRows) {
                Column {
                    if (events.isEmpty()) Text("暂无事件。", color = c.t2, fontSize = 12.sp, modifier = Modifier.padding(vertical = 11.dp))
                    events.forEachIndexed { i, e ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(clock(e.time), color = c.t2, fontSize = 11.sp)
                            Box(Modifier.size(7.dp).clip(CircleShape).background(levelDot(e.kind, c)))
                            Text(eventText(e.kind), color = c.text, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                        }
                        if (i != events.lastIndex) Hairline()
                    }
                }
            }
        }

        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.card)
                .clickable(enabled = editable) { onNavigate("setup") }.padding(12.dp),
            contentAlignment = Alignment.Center,
        ) { Text("重新运行设置向导", color = if (editable) c.accent else c.t2, fontSize = 13.sp, fontWeight = FontWeight.Medium) }

        // Google Play's User Data policy requires a privacy policy link inside the app.
        TextButton({ uriHandler.openUri(PRIVACY_POLICY_URL) }, Modifier.fillMaxWidth()) { Text("隐私政策", color = c.accent, fontSize = 12.sp) }
        Text(
            "mqvpn ${runCatching { MqvpnSdk.getVersion() }.getOrDefault("—")} · MASQUE over Multipath QUIC",
            color = c.t2, fontSize = 10.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        )
    }
}

private val SPLIT_OPTIONS = listOf(
    Triple(SplitChoice.THROUGHPUT, "高吞吐", "（推荐）— 根据每条连接的承载能力分配流量"),
    Triple(SplitChoice.LOW_LATENCY, "低延迟", "— 始终选择响应速度最快的网络"),
    Triple(
        SplitChoice.REDUNDANT, "冗余传输",
        "— 同时通过所有连接发送 UDP 上传数据，适用于可容忍重复数据的流媒体（SRT、RIST、RTP）；会消耗更多流量",
    ),
    Triple(SplitChoice.BACKUP, "备用", "— 备用连接保持空闲，直到其他连接失效"),
)

@Composable
private fun SplitRadio(selected: Boolean, enabled: Boolean, label: String, dim: String, c: MqColors, onClick: () -> Unit) {
    val ring = if (selected) c.accent else c.t2
    Row(
        Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.padding(top = 1.dp).size(16.dp).border(1.5.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
        }
        Text(
            buildAnnotatedString {
                append("$label ")
                pushStyle(SpanStyle(color = c.t2)); append(dim); pop()
            },
            color = c.text, fontSize = 12.5.sp, lineHeight = 17.sp,
        )
    }
}

@Composable
private fun Disclosure(label: String, open: Boolean, onToggle: () -> Unit) {
    Row(Modifier.clickable(onClick = onToggle).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(label)
        Text(if (open) "▼" else "▶", color = LocalMqColors.current.t2, fontSize = 10.sp)
    }
}

private fun clock(ms: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ms))

private fun levelDot(kind: LogEvent.Kind, c: MqColors): Color = when (kind) {
    is LogEvent.Kind.Error -> c.red
    is LogEvent.Kind.Reconnecting, is LogEvent.Kind.PathRemoved -> c.orange
    else -> c.t2
}
