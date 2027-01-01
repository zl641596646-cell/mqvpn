// SPDX-License-Identifier: Apache-2.0
package com.mqvpn.app.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnGateDirectoryTest {
    private fun csv(profile: String): String {
        val encoded = Base64.getEncoder().encodeToString(profile.toByteArray())
        return """#HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,OpenVPN_ConfigData_Base64
"relay, one",1.2.3.4,123,45,9000,"United, States",US,2,1000,$encoded
"""
    }

    @Test fun parsesQuotedFieldsAndOpenVpnProfile() {
        val profile = "client\nremote 1.2.3.4 1194 udp\n<ca>\nCERT\n</ca>\n"
        val relays = VpnGateDirectory.parse(csv(profile))
        assertEquals(1, relays.size)
        assertEquals("relay, one", relays.single().hostName)
        assertEquals("United, States", relays.single().country)
        assertEquals(45L, relays.single().pingMs)
        assertTrue(relays.single().openVpnProfile.contains("remote 1.2.3.4"))
    }

    @Test fun rejectsRowsWithoutACompleteClientProfile() {
        assertTrue(VpnGateDirectory.parse(csv("client\nremote 1.2.3.4 1194 udp\n")).isEmpty())
    }

    @Test fun rejectsInvalidIpv4AndMalformedCsv() {
        val profile = "client\nremote 1.2.3.4 1194 udp\n<ca>\nx\n</ca>"
        val malformed = csv(profile).replace("1.2.3.4", "999.2.3.4")
        assertTrue(VpnGateDirectory.parse(malformed).isEmpty())
        assertTrue(VpnGateDirectory.parse("\"unterminated").isEmpty())
    }
    @Test fun ranksOnlyUsableRelaysByLatencyThenSpeedThenScore() {
        fun relay(ip: String, ping: Long, speed: Long, score: Long) =
            VpnGateDirectory.Relay(
                hostName = ip, ip = ip, score = score, pingMs = ping,
                speedBytesPerSecond = speed, country = "Test", countryCode = "TS",
                sessions = 0, uptime = 0L, openVpnProfile = "client",
            )

        val ranked = VpnGateDirectory.rank(listOf(
            relay("1.1.1.1", 80, 1_000, 10),
            relay("1.1.1.2", 30, 500, 10),
            relay("1.1.1.3", 30, 900, 5),
            relay("1.1.1.4", 30, 900, 8),
            relay("1.1.1.5", Long.MAX_VALUE, 9_999, 99),
            relay("1.1.1.6", 10, 0, 99),
            relay("1.1.1.7", -1, 9_999, 99),
        ))

        assertEquals(
            listOf("1.1.1.4", "1.1.1.3", "1.1.1.2", "1.1.1.1"),
            ranked.map { it.ip },
        )
    }

}
