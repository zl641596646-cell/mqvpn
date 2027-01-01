// SPDX-License-Identifier: Apache-2.0
package com.mqvpn.app.data

import android.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnGateDirectoryTest {
    private fun csv(profile: String): String {
        val encoded = Base64.encodeToString(profile.toByteArray(), Base64.NO_WRAP)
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
}
