// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.app

import com.mqvpn.app.ui.BandwidthSample
import com.mqvpn.app.ui.BannerView
import com.mqvpn.app.ui.Tone
import com.mqvpn.app.ui.failoverBanner
import com.mqvpn.app.ui.fmtElapsed
import com.mqvpn.app.ui.fmtMbps
import com.mqvpn.app.ui.pathCardViews
import com.mqvpn.app.ui.statusView
import com.mqvpn.sdk.core.model.MqvpnError
import com.mqvpn.sdk.core.model.MqvpnState
import com.mqvpn.sdk.core.model.PathInfo
import com.mqvpn.sdk.core.model.ReconnectInfo
import com.mqvpn.sdk.core.model.TunnelInfo
import com.mqvpn.sdk.network.PathType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeriveTest {
    private val tunnel = TunnelInfo(
        assignedIp = "10.0.0.2", prefix = 24, serverIp = "10.0.0.1", serverPrefix = 24, mtu = 1280,
    )

    @Test fun connected() {
        val v = statusView(MqvpnState.Connected(tunnel), "00:12:41")
        assertEquals("已连接", v.title)
        assertEquals("流量保护中 · 00:12:41", v.sub)
        assertEquals(Tone.OK, v.tone)
        assertFalse(v.pulsing)
    }

    @Test fun disconnected() {
        val v = statusView(MqvpnState.Disconnected, null)
        assertEquals("未连接", v.title)
        assertEquals("点击连接按钮以保护网络流量", v.sub)
        assertFalse(v.pulsing)
    }

    @Test fun connectingAndReconnectingPulse() {
        for (s in listOf(MqvpnState.Connecting, MqvpnState.Reconnecting(ReconnectInfo(3)))) {
            val v = statusView(s, null)
            assertEquals("连接中…", v.title)
            assertEquals("正在联系服务器…", v.sub)
            assertTrue(v.pulsing)
        }
    }

    @Test fun errorShowsMessage() {
        val v = statusView(MqvpnState.Error(MqvpnError.AuthFailed("PSK authentication failed")), null)
        assertEquals("连接失败", v.title)
        assertEquals("PSK authentication failed", v.sub)
        assertEquals(Tone.WARN, v.tone)
    }

    private fun path(iface: String, status: Int = 1) = PathInfo(1, status, iface, 0, 0, 10)

    @Test fun pathCardsFixedOrderDimAndBar() {
        val sample = BandwidthSample(
            0, 0, 0,
            mapOf("wifi-1" to 40_000_000L, "cellular-2" to 10_000_000L),
            mapOf("wifi-1" to 5_000_000L),
        )
        val v = pathCardViews(
            listOf(path("wifi-1"), path("cellular-2", 3)),
            setOf(PathType.WIFI, PathType.CELLULAR), sample,
        )
        assertEquals(listOf(PathType.WIFI, PathType.CELLULAR, PathType.ETHERNET, PathType.BLUETOOTH), v.map { it.type })
        assertEquals(listOf("Wi-Fi", "移动网络", "以太网", "蓝牙"), v.map { it.name })
        assertEquals(listOf(true, true, false, false), v.map { it.available })
        assertEquals(listOf(true, false, false, false), v.map { it.active })
        assertEquals(listOf(true, true, false, false), v.map { it.connected }) // standby backup counts
        assertEquals(40_000_000L, v[0].rateBps) // download rate, as desktop Paths.svelte shows p.rate
        assertEquals(1f, v[0].barFraction, 0f)
        assertEquals(0.25f, v[1].barFraction, 0f)
        assertEquals("未连接已配对的设备", v[3].sub)
        assertEquals("未连接网线", v[2].sub)
    }

    @Test fun backupPathStaysListedAfterFailover() {
        // Wi-Fi failed (degraded), the standby cellular backup carries the traffic.
        val v = pathCardViews(
            listOf(path("wifi-1", 2), path("cellular-2", 3)),
            setOf(PathType.WIFI, PathType.CELLULAR), null,
        )
        assertEquals(listOf(false, true, false, false), v.map { it.connected })
    }

    private val wifiCell = setOf(PathType.WIFI, PathType.CELLULAR)

    @Test fun lostPrimaryUnderBackupNamesTheBackupAndItsReturnClears() {
        val up = listOf(path("wifi-1"), path("cellular-2", 3))
        val down = listOf(path("cellular-2", 3)) // Android removes the lost network's path
        val b = failoverBanner(up, down, setOf(PathType.WIFI), true, null)
        assertEquals(BannerView("Wi-Fi连接中断，流量已切换至移动网络。", Tone.WARN), b)
        assertEquals(b, failoverBanner(down, down, setOf(PathType.WIFI), true, b)) // no change keeps it
        assertNull(failoverBanner(down, up, setOf(PathType.WIFI), true, b))
        assertNull(failoverBanner(down, emptyList(), setOf(PathType.WIFI), true, b)) // the backup went too
    }

    @Test fun backupComingAndGoingRaisesNothing() {
        val both = listOf(path("wifi-1"), path("cellular-2", 3))
        val wifiOnly = listOf(path("wifi-1"))
        assertNull(failoverBanner(both, wifiOnly, setOf(PathType.WIFI), true, null))
        assertNull(failoverBanner(wifiOnly, both, setOf(PathType.WIFI), true, null))
    }

    @Test fun lostAndBackWhenSharing() {
        val both = listOf(path("wifi-1"), path("cellular-2"))
        val cellOnly = listOf(path("cellular-2"), path("wifi-1", 2))
        assertEquals(
            BannerView("Wi-Fi lost — traffic continues on Cellular.", Tone.WARN),
            failoverBanner(both, cellOnly, wifiCell, false, null),
        )
        assertEquals(
            BannerView("Wi-Fi已恢复，网络流量重新通过两条连接分担。", Tone.OK),
            failoverBanner(cellOnly, both, wifiCell, false, null),
        )
        assertEquals(
            "Wi-Fi、移动网络已恢复，网络流量重新通过两条连接分担。",
            failoverBanner(emptyList(), both, wifiCell, false, null)?.text,
        )
    }

    @Test fun noRemainingPathClearsAndAFreshConnectRaisesNothing() {
        val both = listOf(path("wifi-1"), path("cellular-2"))
        val old = BannerView("x", Tone.WARN)
        assertNull(failoverBanner(both, emptyList(), wifiCell, false, old))
        assertNull(failoverBanner(listOf(path("wifi-1", 0), path("cellular-2", 0)), both, emptySet(), false, null))
    }

    @Test fun noSampleMeansZeroBars() {
        val v = pathCardViews(emptyList(), setOf(PathType.WIFI), null)
        assertTrue(v.all { it.rateBps == 0L && it.barFraction == 0f })
    }

    @Test fun formats() {
        assertEquals("46.3", fmtMbps(46_300_000))
        assertEquals("123", fmtMbps(123_400_000))
        assertEquals("12:41", fmtElapsed(761))
        assertEquals("1:00:00", fmtElapsed(3600))
        assertEquals("00:45", fmtElapsed(45))
    }
}
