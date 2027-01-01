// SPDX-License-Identifier: Apache-2.0
package com.mqvpn.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads the public VPN Gate directory. A directory entry is not considered
 * connected/usable until the OpenVPN engine completes a real tunnel handshake.
 */
class VpnGateRepository(
    private val endpoint: String = API_URL,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
) {
    suspend fun refresh(): List<VpnGateDirectory.Relay> = withContext(Dispatchers.IO) {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "text/csv")
            setRequestProperty("User-Agent", "mqvpn-android/0.1")
        }
        try {
            val status = connection.responseCode
            check(status in 200..299) { "VPN Gate directory HTTP $status" }
            val csv = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val text = reader.readText()
                require(text.length <= MAX_RESPONSE_CHARS) { "VPN Gate directory response is too large" }
                text
            }
            VpnGateDirectory.parse(csv)
                .filter { it.pingMs != Long.MAX_VALUE && it.speedBytesPerSecond > 0L }
                .sortedWith(compareBy<VpnGateDirectory.Relay> { it.pingMs }
                    .thenByDescending { it.speedBytesPerSecond }
                    .thenByDescending { it.score })
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val API_URL = "https://www.vpngate.net/api/iphone/"
        private const val MAX_RESPONSE_CHARS = 12 * 1024 * 1024
    }
}
