// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app

import com.mqvpn.app.ui.serverSchedulerLine
import com.mqvpn.sdk.core.model.MqvpnConfig.Scheduler
import com.mqvpn.sdk.core.model.TunnelInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SchedulerStatusTest {

    private fun info(server: Scheduler?, requested: Scheduler?) = TunnelInfo(
        assignedIp = "10.0.0.2", prefix = 24, serverIp = "10.0.0.1", serverPrefix = 24, mtu = 1280,
        serverScheduler = server, requestedScheduler = requested,
    )

    @Test
    fun `no server report and no request shows nothing`() {
        assertNull(serverSchedulerLine(info(null, null)))
    }

    @Test
    fun `no server report but a request shows unknown`() {
        assertEquals(
            "服务器调度策略：未知（服务器未提供此信息）",
            serverSchedulerLine(info(null, Scheduler.WLB)),
        )
    }

    @Test
    fun `no request shows the server scheduler`() {
        assertEquals("服务器调度策略：最低延迟", serverSchedulerLine(info(Scheduler.MIN_RTT, null)))
        assertEquals("服务器调度策略：UDP 负载均衡", serverSchedulerLine(info(Scheduler.WLB_UDP_PIN, null)))
    }

    @Test
    fun `request equal to the server scheduler shows it plainly`() {
        assertEquals("服务器调度策略：负载均衡", serverSchedulerLine(info(Scheduler.WLB, Scheduler.WLB)))
    }

    @Test
    fun `server backup_fec with a different request says it cannot be switched`() {
        assertEquals(
            "服务器调度策略：备用前向纠错（你选择的负载均衡未生效：服务器使用的备用前向纠错策略无法切换）",
            serverSchedulerLine(info(Scheduler.BACKUP_FEC, Scheduler.WLB)),
        )
    }

    @Test
    fun `other mismatch points at AllowClientScheduler`() {
        assertEquals(
            "服务器调度策略：最低延迟（你选择的负载均衡未生效：请检查服务器端的 AllowClientScheduler 设置）",
            serverSchedulerLine(info(Scheduler.MIN_RTT, Scheduler.WLB)),
        )
    }
}
