// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app.ui

import com.mqvpn.sdk.core.model.MqvpnConfig.Scheduler
import com.mqvpn.sdk.core.model.TunnelInfo

private fun Scheduler.label(): String = when (this) {
    Scheduler.MIN_RTT -> "最低延迟"
    Scheduler.WLB -> "负载均衡"
    Scheduler.WLB_UDP_PIN -> "UDP 负载均衡"
    Scheduler.BACKUP_FEC -> "备用前向纠错"
    Scheduler.FAILOVER -> "故障切换"
}

/** Dashboard line for the server's effective scheduler; null when there is nothing to say. */
fun serverSchedulerLine(info: TunnelInfo): String? {
    val server = info.serverScheduler
    val requested = info.requestedScheduler
    if (server == null) {
        return requested?.let { "服务器调度策略：未知（服务器未提供此信息）" }
    }
    val base = "服务器调度策略：${server.label()}"
    if (requested == null || requested == server) return base
    val why = if (server == Scheduler.BACKUP_FEC) {
        "服务器使用的备用前向纠错策略无法切换"
    } else {
        "请检查服务器端的 AllowClientScheduler 设置"
    }
    return "$base（你选择的${requested.label()}未生效：$why）"
}
