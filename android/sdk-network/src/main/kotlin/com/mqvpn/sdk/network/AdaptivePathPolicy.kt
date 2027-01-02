// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.sdk.network

/**
 * A bounded, explainable quality snapshot for one already-established VPN path.
 *
 * Metrics must come from the tunnel/transport, not from pinging an unrelated
 * public host. Percentages are in [0, 100], rates are non-negative.
 */
data class PathTelemetry(
    val pathId: Long,
    val validated: Boolean,
    val rttMs: Double,
    val packetLossPercent: Double,
    val jitterMs: Double,
    val throughputMbps: Double,
    val handshakeSuccessPercent: Double,
    val metered: Boolean = false,
    val lastFailureElapsedMs: Long? = null,
) {
    init {
        require(pathId >= 0)
        require(rttMs.isFinite() && rttMs >= 0.0)
        require(packetLossPercent.isFinite() && packetLossPercent in 0.0..100.0)
        require(jitterMs.isFinite() && jitterMs >= 0.0)
        require(throughputMbps.isFinite() && throughputMbps >= 0.0)
        require(handshakeSuccessPercent.isFinite() && handshakeSuccessPercent in 0.0..100.0)
        require(lastFailureElapsedMs == null || lastFailureElapsedMs >= 0)
    }
}

/** Result of scoring; lower-level telemetry is deliberately not hidden. */
data class PathScore(
    val pathId: Long,
    val score: Int,
    val eligible: Boolean,
    val reason: String,
)

/**
 * Deterministic v1 path intelligence.
 *
 * Hard failures always outrank scores. Otherwise score combines latency,
 * loss, jitter, throughput and handshake reliability. Metered paths receive
 * a small cost penalty, never an absolute ban. This class does not open
 * sockets, probe endpoints, or change the native tunnel by itself.
 */
object AdaptivePathScorer {
    fun score(path: PathTelemetry, nowElapsedMs: Long): PathScore {
        require(nowElapsedMs >= 0)
        if (!path.validated) return PathScore(path.pathId, 0, false, "网络尚未验证")
        if (path.handshakeSuccessPercent < MIN_HANDSHAKE_SUCCESS) {
            return PathScore(path.pathId, 0, false, "隧道握手成功率过低")
        }
        if (path.lastFailureElapsedMs != null &&
            nowElapsedMs - path.lastFailureElapsedMs < FAILURE_COOLDOWN_MS
        ) {
            return PathScore(path.pathId, 0, false, "刚发生连接故障，正在冷却")
        }

        val latency = quality(path.rttMs, 20.0, 500.0)
        val loss = 100.0 - path.packetLossPercent
        val jitter = quality(path.jitterMs, 5.0, 150.0)
        val throughput = quality(path.throughputMbps, 2.0, 100.0)
        val reliability = path.handshakeSuccessPercent
        val raw = latency * 0.25 + loss * 0.25 + jitter * 0.10 +
            throughput * 0.15 + reliability * 0.25
        val costPenalty = if (path.metered) METERED_PENALTY else 0
        val score = (raw.toInt() - costPenalty).coerceIn(0, 100)
        return PathScore(path.pathId, score, true, if (path.metered) "可用，按流量成本轻微降权" else "可用")
    }

    private fun quality(value: Double, excellent: Double, poor: Double): Double =
        ((poor - value) / (poor - excellent) * 100.0).coerceIn(0.0, 100.0)

    private const val MIN_HANDSHAKE_SUCCESS = 60.0
    private const val FAILURE_COOLDOWN_MS = 30_000L
    private const val METERED_PENALTY = 5
}

/** A recommendation; the caller must apply it on the serialized tunnel-control thread. */
data class PathDecision(
    val selectedPathId: Long?,
    val changed: Boolean,
    val reason: String,
    val scores: List<PathScore>,
)

/**
 * Stateful selector with hysteresis and minimum dwell time to prevent path flapping.
 * A missing/unhealthy current path fails over immediately; a healthy current
 * path is replaced only when the candidate wins by [minimumGain] after dwell.
 */
class AdaptivePathSelector(
    private val minimumGain: Int = 8,
    private val minimumDwellMs: Long = 15_000L,
) {
    init {
        require(minimumGain in 0..100)
        require(minimumDwellMs >= 0)
    }

    private var selectedPathId: Long? = null
    private var selectedSinceMs: Long = 0

    fun choose(paths: List<PathTelemetry>, nowElapsedMs: Long): PathDecision {
        require(nowElapsedMs >= 0)
        val scores = paths.map { AdaptivePathScorer.score(it, nowElapsedMs) }
        val best = scores.filter { it.eligible }.maxByOrNull { it.score }
        val current = scores.firstOrNull { it.pathId == selectedPathId && it.eligible }

        if (best == null) {
            val changed = selectedPathId != null
            selectedPathId = null
            return PathDecision(null, changed, "没有通过验证的可用路径", scores)
        }

        if (selectedPathId == null || current == null) {
            selectedPathId = best.pathId
            selectedSinceMs = nowElapsedMs
            return PathDecision(best.pathId, true, "选择当前评分最高的可用路径", scores)
        }

        if (best.pathId == current.pathId) {
            return PathDecision(current.pathId, false, "当前路径仍然最优", scores)
        }

        if (nowElapsedMs - selectedSinceMs < minimumDwellMs) {
            return PathDecision(current.pathId, false, "保持当前路径，避免频繁切换", scores)
        }

        if (best.score < current.score + minimumGain) {
            return PathDecision(current.pathId, false, "候选路径优势不足，继续保持", scores)
        }

        selectedPathId = best.pathId
        selectedSinceMs = nowElapsedMs
        return PathDecision(best.pathId, true, "候选路径质量明显更好，自动切换", scores)
    }

    fun reset() {
        selectedPathId = null
        selectedSinceMs = 0
    }

    companion object {
        const val DEFAULT_MINIMUM_GAIN = 8
        const val DEFAULT_MINIMUM_DWELL_MS = 15_000L
    }
}
