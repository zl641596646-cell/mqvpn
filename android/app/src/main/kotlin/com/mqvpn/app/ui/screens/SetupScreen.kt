// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mqvpn.app.data.DemoSettings
import com.mqvpn.app.data.ServerAddressField
import com.mqvpn.app.ui.MqvpnViewModel
import com.mqvpn.app.ui.PasteLinkButton
import com.mqvpn.app.ui.SettingsViewModel
import com.mqvpn.app.ui.components.UseOffSegmented
import com.mqvpn.app.ui.theme.LocalMqColors
import com.mqvpn.sdk.network.PathType

// Copy: mqvpn-desktop/src/screens/Setup.svelte; headline and VPN-permission note per the approved Android mock.
@Composable
fun SetupScreen(vm: MqvpnViewModel, settingsVm: SettingsViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalMqColors.current
    var step by rememberSaveable { mutableStateOf(0) }
    val draft by settingsVm.draft.collectAsStateWithLifecycle()
    val errors by settingsVm.fieldErrors.collectAsStateWithLifecycle()
    val available by vm.availableTransports.collectAsStateWithLifecycle()
    val s = draft ?: return

    // Shared with Settings via the ViewModel (same box, same text, one validity).
    val addrText by settingsVm.addressText.collectAsStateWithLifecycle()
    val addr = addrText
        ?: if (s.serverAddress.isBlank()) "" else ServerAddressField.format(s.serverAddress, s.serverPort)
    val keyShown by settingsVm.keyShown.collectAsStateWithLifecycle()
    val editable by settingsVm.isEditable.collectAsStateWithLifecycle()
    val parsed = ServerAddressField.parse(addr)

    Column(
        modifier.fillMaxSize().background(c.win).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 20.dp),
    ) {
        Text("第 ${step + 1} 步，共 3 步", color = c.t2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (step) {
                0 -> {
                    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        MqvpnMark(Modifier.size(96.dp))
                        Text(
                            "整合所有网络，\n获得更稳定、更强的连接。", color = c.text, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Bullet("同时使用 Wi‑Fi 和移动网络，提升速度")
                        Bullet("一条网络中断时，其他网络会立即接管，通话和下载尽量保持不中断")
                        Bullet("所有流量均进行端到端加密")
                    }
                }
                1 -> {
                    Heading("连接到你的服务器")
                    Text(
                        "请向服务器管理员获取以下两项信息。自建服务器可运行 mqvpn --genkey 生成密钥。",
                        color = c.t2, fontSize = 13.sp, lineHeight = 19.sp,
                    )
                    PasteLinkButton(settingsVm)
                    OutlinedTextField(
                        value = addr,
                        onValueChange = settingsVm::editAddress,
                        label = { Text("服务器地址") },
                        isError = addr.isNotEmpty() && parsed == null,
                        supportingText = { if (addr.isNotEmpty() && parsed == null) Text("请输入服务器地址，例如 vpn.example.com:443") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = s.authKey,
                        onValueChange = { t -> settingsVm.update { it.copy(authKey = t) } },
                        label = { Text("访问密钥") },
                        singleLine = true,
                        visualTransformation = if (keyShown) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = { TextButton(settingsVm::toggleKeyShown) { Text(if (keyShown) "隐藏" else "显示", color = c.accent, fontSize = 12.sp) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MqCard(padding = PaddingValues14) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (s.serverPin.isNotEmpty()) {
                                Text("已固定服务器密钥", color = c.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                TextButton({ settingsVm.update { it.copy(serverPin = "") } }, enabled = editable) {
                                    Text("移除", color = c.accent, fontSize = 12.sp)
                                }
                            } else {
                                Column(Modifier.weight(1f)) {
                                    Text("信任自签名证书", color = c.text, fontSize = 13.sp)
                                    Text(
                                        "仅用于你自己拥有的测试服务器。服务器配置正式证书后请关闭此选项。",
                                        color = c.t2, fontSize = 11.sp, lineHeight = 15.sp,
                                    )
                                }
                                Switch(s.insecure, { v -> settingsVm.update { it.copy(insecure = v) } })
                            }
                        }
                    }
                    Text("首次连接时，Android 会请求 VPN 权限。", color = c.t2, fontSize = 12.sp, lineHeight = 17.sp)
                }
                else -> {
                    Heading("你的网络连接")
                    Text(
                        "已检测到以下网络。主用网络承载流量；关闭则不参与连接。你可以随时在“网络路径”中修改。",
                        color = c.t2, fontSize = 13.sp, lineHeight = 19.sp,
                    )
                    for (t in TRANSPORTS) {
                        val found = t.type in available
                        val on = t.get(s)
                        MqCard(Modifier.alpha(if (found) 1f else 0.5f), PaddingValues14) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column {
                                    Text(t.name, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (found) t.sub else "不可用", color = c.t2, fontSize = 11.sp)
                                }
                                if (found) UseOffSegmented(on) { want ->
                                    // Turning the last connection Off would leave no path (never persistable): refuse.
                                    if (want || t.set(s, false).pathPolicyValid()) settingsVm.update { t.set(it, want) }
                                }
                            }
                        }
                    }
                    errors["paths"]?.let { Text(it, color = c.red, fontSize = 12.sp) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step == 0) {
                PrimaryButton("开始使用", true) { step = 1 }
                TextButton(onDone, Modifier.fillMaxWidth()) { Text("跳过设置", color = c.t2, fontSize = 13.sp) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        { step -= 1 },
                        colors = ButtonDefaults.buttonColors(containerColor = c.fill, contentColor = c.text),
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("上一步") }
                    if (step == 1) PrimaryButton("继续", parsed != null, Modifier.weight(1f)) { step = 2 }
                    else PrimaryButton("完成设置", s.pathPolicyValid(), Modifier.weight(1f), onDone)
                }
            }
        }
    }
}

internal class Transport(
    val type: PathType, val name: String, val sub: String,
    val get: (DemoSettings) -> Boolean, val set: (DemoSettings, Boolean) -> DemoSettings,
)

internal val TRANSPORTS = listOf(
    Transport(PathType.WIFI, "Wi‑Fi 无线网络", "无线网络", { it.pathWifi }, { d, v -> d.copy(pathWifi = v) }),
    Transport(PathType.CELLULAR, "移动网络", "可能使用移动数据", { it.pathCellular }, { d, v -> d.copy(pathCellular = v) }),
    Transport(PathType.ETHERNET, "以太网", "有线或 USB 网络", { it.pathEthernet }, { d, v -> d.copy(pathEthernet = v) }),
    Transport(PathType.BLUETOOTH, "蓝牙", "已配对手机的网络", { it.bluetoothPathEnabled }, { d, v -> d.copy(bluetoothPathEnabled = v) }),
)

@Composable
private fun Heading(text: String) =
    Text(text, color = LocalMqColors.current.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Bullet(text: String) {
    val c = LocalMqColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("✓", color = c.green, fontWeight = FontWeight.Bold)
        Text(text, color = c.text, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalMqColors.current
    Button(
        onClick, modifier.fillMaxWidth(), enabled = enabled, shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
    ) { Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 4.dp)) }
}

/** The mqvpn mark on its tile (website/public/img/mqvpn-mark-violet.svg, 64x64 source). */
@Composable
private fun MqvpnMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val k = size.width / 64f
        drawRoundRect(Color(0xFFE9E1FB), cornerRadius = CornerRadius(14.08f * k))
        fun pill(x: Float, y: Float, brush: Brush? = null, color: Color = Color.Unspecified) {
            val tl = Offset(x * k, y * k); val sz = Size(34f * k, 14f * k); val r = CornerRadius(7f * k)
            if (brush != null) drawRoundRect(brush, tl, sz, r) else drawRoundRect(color, tl, sz, r)
        }
        pill(8f, 14f, color = Color(0xFFB8A3F6))
        pill(
            22f, 36f,
            Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF5B21B6)), Offset(22f * k, 36f * k), Offset(56f * k, 50f * k)),
        )
        drawCircle(Color(0xFFFBFAFF), 4f * k, Offset(32f * k, 32f * k))
    }
}
