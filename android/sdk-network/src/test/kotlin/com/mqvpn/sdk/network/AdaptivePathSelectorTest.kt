// SPDX-License-Identifier: Apache-2.0
// Copyright (c) 2026 mp0rta and mqvpn contributors

package com.mqvpn.sdk.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptivePathSelectorTest {
    private fun path(
        id: Long,
        rtt: Double = 30.0,
        loss: Double = 0.0,
        jitter: Double = 5.0,
        throughput: Double = 80.0,
        reliability: Double = 100.0,
        validated: Boolean = true,
        metered: Boolean = false,
        lastFailure: Long? = null,
    ) = PathTelemetry(id, validated, rtt, loss, jitter, throughput, reliability, metered, lastFailure)

    @Test
    fun `unvalidated or unreliable paths are never selected`() {
        val decision = AdaptivePathSelector().choose(
            listOf(path(1, validated = false), path(2, reliability = 20.0)), 1_000,
        )
        assertEquals(null, decision.selectedPathId)
        assertTrue(decision.scores.none { it.eligible })
    }

    @Test
    fun `recently failed path is cooled down`() {
        val decision = AdaptivePathSelector().choose(
            listOf(path(1, lastFailure = 90_000), path(2)), 100_000,
        )
        assertEquals(2L, decision.selectedPathId)
    }

    @Test
    fun `metered path is penalized but not forbidden`() {
        val free = AdaptivePathScorer.score(path(1), 100_000)
        val metered = AdaptivePathScorer.score(path(2, metered = true), 100_000)
        assertTrue(metered.eligible)
        assertEquals(5, free.score - metered.score)
    }

    @Test
    fun `selector does not flap before dwell time`() {
        val selector = AdaptivePathSelector(minimumGain = 1, minimumDwellMs = 15_000)
        assertEquals(1L, selector.choose(listOf(path(1), path(2, rtt = 10.0)), 1_000).selectedPathId)
        val decision = selector.choose(listOf(path(1), path(2, rtt = 10.0)), 10_000)
        assertEquals(1L, decision.selectedPathId)
        assertFalse(decision.changed)
    }

    @Test
    fun `selector switches after dwell when quality gain is sufficient`() {
        val selector = AdaptivePathSelector(minimumGain = 1, minimumDwellMs = 1_000)
        selector.choose(listOf(path(1), path(2, rtt = 400.0)), 1_000)
        val decision = selector.choose(listOf(path(1, rtt = 400.0), path(2)), 3_000)
        assertEquals(2L, decision.selectedPathId)
        assertTrue(decision.changed)
    }

    @Test
    fun `unhealthy current path fails over immediately`() {
        val selector = AdaptivePathSelector()
        selector.choose(listOf(path(1), path(2, rtt = 200.0)), 1_000)
        val decision = selector.choose(listOf(path(1, validated = false), path(2)), 2_000)
        assertEquals(2L, decision.selectedPathId)
        assertTrue(decision.changed)
    }

    @Test
    fun `empty candidate set clears selected path`() {
        val selector = AdaptivePathSelector()
        selector.choose(listOf(path(1)), 1_000)
        val decision = selector.choose(emptyList(), 2_000)
        assertEquals(null, decision.selectedPathId)
        assertTrue(decision.changed)
    }
}
