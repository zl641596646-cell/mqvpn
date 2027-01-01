// SPDX-License-Identifier: Apache-2.0
package com.mqvpn.app.data

import java.util.Base64
import java.nio.charset.StandardCharsets

/**
 * Parses the public CSV feed published by VPN Gate.
 *
 * This is deliberately only a directory/profile parser. It does not claim that
 * a relay is reachable; only a completed OpenVPN session can establish that.
 */
object VpnGateDirectory {
    data class Relay(
        val hostName: String,
        val ip: String,
        val score: Long,
        val pingMs: Long,
        val speedBytesPerSecond: Long,
        val country: String,
        val countryCode: String,
        val sessions: Int,
        val uptime: Long,
        val openVpnProfile: String,
    )

    private val requiredColumns = listOf(
        "HostName", "IP", "Score", "Ping", "Speed", "CountryLong",
        "CountryShort", "NumVpnSessions", "Uptime", "OpenVPN_ConfigData_Base64",
    )

    /** Keeps entries with usable directory metrics and ranks lower latency first. */
    fun rank(relays: List<Relay>): List<Relay> =
        relays.asSequence()
            .filter { it.pingMs != Long.MAX_VALUE && it.pingMs >= 0L && it.speedBytesPerSecond > 0L }
            .sortedWith(compareBy<Relay> { it.pingMs }
                .thenByDescending { it.speedBytesPerSecond }
                .thenByDescending { it.score })
            .toList()

    fun parse(csv: String): List<Relay> {
        if (csv.isBlank()) return emptyList()
        val rows = parseCsv(csv)
        val headerRow = rows.firstOrNull { row ->
            row.firstOrNull()?.trim()?.removePrefix("#") == "HostName"
        } ?: return emptyList()
        val header = headerRow.map { it.trim().removePrefix("#") }
        val indexes = requiredColumns.associateWith { name -> header.indexOf(name) }
        if (indexes.values.any { it < 0 }) return emptyList()

        val result = ArrayList<Relay>()
        for (row in rows.drop(rows.indexOf(headerRow) + 1)) {
            fun field(name: String): String = row.getOrNull(indexes.getValue(name))?.trim().orEmpty()
            val ip = field("IP")
            if (!isIpv4(ip)) continue
            val encoded = field("OpenVPN_ConfigData_Base64")
            val profile = decodeProfile(encoded) ?: continue
            val ping = field("Ping").toLongOrNull() ?: Long.MAX_VALUE
            val speed = field("Speed").toLongOrNull() ?: 0L
            result += Relay(
                hostName = field("HostName"),
                ip = ip,
                score = field("Score").toLongOrNull() ?: 0L,
                pingMs = ping,
                speedBytesPerSecond = speed,
                country = field("CountryLong"),
                countryCode = field("CountryShort"),
                sessions = field("NumVpnSessions").toIntOrNull() ?: 0,
                uptime = field("Uptime").toLongOrNull() ?: 0L,
                openVpnProfile = profile,
            )
        }
        return result
    }

    private fun decodeProfile(encoded: String): String? {
        if (encoded.isBlank()) return null
        val decoded = try {
            String(Base64.getMimeDecoder().decode(encoded), StandardCharsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            return null
        }
        // Accept only a complete client profile with an actual remote endpoint.
        val hasClient = decoded.lineSequence().any { it.trim().equals("client", ignoreCase = true) }
        val hasRemote = decoded.lineSequence().any {
            val parts = it.trim().split(Regex("\\s+"), limit = 3)
            parts.size >= 3 && parts[0].equals("remote", ignoreCase = true)
        }
        return decoded.takeIf { hasClient && hasRemote && it.contains("<ca>", ignoreCase = true) }
    }

    private fun isIpv4(value: String): Boolean {
        val parts = value.split('.')
        return parts.size == 4 && parts.all {
            val n = it.toIntOrNull()
            n != null && n in 0..255 && (it == "0" || !it.startsWith('0'))
        }
    }

    /** RFC 4180-style CSV reader: quoted commas, escaped quotes and CRLF are supported. */
    private fun parseCsv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                quoted && ch == '"' && input.getOrNull(i + 1) == '"' -> {
                    cell.append('"'); i++
                }
                ch == '"' -> quoted = !quoted
                !quoted && ch == ',' -> {
                    row += cell.toString(); cell.setLength(0)
                }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    row += cell.toString(); cell.setLength(0)
                    if (row.any { it.isNotBlank() }) rows += row
                    row = mutableListOf()
                    if (ch == '\r' && input.getOrNull(i + 1) == '\n') i++
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (quoted) return emptyList()
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString()
            if (row.any { it.isNotBlank() }) rows += row
        }
        return rows
    }
}
