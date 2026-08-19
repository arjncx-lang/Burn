package com.example.bulk

import com.example.bulk.data.AccelStepDetector
import com.example.bulk.data.FLEX_UNLOCK_STEPS
import com.example.bulk.data.STRIDE_METERS
import com.example.bulk.data.isCounterReset
import com.example.bulk.data.isCounterSpike
import com.example.bulk.data.isPlausibleCounterRaw
import com.example.bulk.data.kcalForSteps
import com.example.bulk.data.pickWalkFact
import com.example.bulk.data.strideMeters
import com.example.bulk.data.walkPercent
import com.example.bulk.data.walkPercentile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.random.Random

class BurnLogicTest {

    @Test
    fun percentileIsMonotoneAndClamped() {
        assertEquals(0f, walkPercentile(0))
        val p4k = walkPercentile(FLEX_UNLOCK_STEPS)
        val p8k = walkPercentile(8_000)
        val p10k = walkPercentile(10_000)
        assertTrue(p4k > 0f && p4k < p8k && p8k < p10k)
        assertTrue(walkPercent(0) in 1..99)
        assertTrue(walkPercent(50_000) in 1..99)
    }

    @Test
    fun kcalScalesWithSteps() {
        assertEquals(0, kcalForSteps(0))
        assertEquals(400, kcalForSteps(10_000))
    }

    @Test
    fun walkFactsDoNotRepeatWhenPoolAllows() {
        val rng = Random(1)
        val first = pickWalkFact(500, 20, "", rng)
        val second = pickWalkFact(500, 20, first, rng)
        assertTrue(first.isNotBlank())
        assertTrue(second.isNotBlank())
        assertTrue(first != second)
    }

    @Test
    fun accelIgnoresStillnessAndPocketJiggle() {
        val d = AccelStepDetector()
        var steps = 0
        repeat(40) { i ->
            steps += d.onSample(0f, 0f, 9.8f, i * 20L)
        }
        assertEquals(0, steps)
        d.reset()
        steps = 0
        repeat(20) { i ->
            val z = 9.8f + if (i % 2 == 0) 0.2f else -0.2f
            steps += d.onSample(0f, 0f, z, i * 40L)
        }
        assertEquals(0, steps)
    }

    @Test
    fun strideUsesHeightWhenSet() {
        assertEquals(STRIDE_METERS, strideMeters(0))
        assertEquals(STRIDE_METERS, strideMeters(80))
        val s170 = strideMeters(170)
        assertTrue(s170 in 0.69f..0.72f)
        assertTrue(strideMeters(180) > s170)
    }

    @Test
    fun counterGuardDropsGarbageAndResets() {
        assertTrue(isPlausibleCounterRaw(12_000))
        assertTrue(!isPlausibleCounterRaw(-1))
        assertTrue(!isPlausibleCounterRaw(Int.MAX_VALUE.toLong() + 1))
        assertTrue(isCounterReset(10, 400L))
        assertTrue(!isCounterReset(401, 400L))
        assertTrue(isCounterSpike(801))
        assertTrue(!isCounterSpike(40))
    }

    @Test
    fun accelCountsARegularWalkAfterWarmup() {
        val d = AccelStepDetector(warmup = 8)
        var steps = 0
        val periodMs = 500L
        for (i in 0 until 250) {
            val t = i * 40L
            val phase = (t % periodMs) / periodMs.toFloat()
            val mag = 9.8f + 2.4f * sin(phase * Math.PI * 2).toFloat()
            steps += d.onSample(0f, mag, 0f, t)
        }
        assertTrue("expected a walk, got $steps", steps >= 8)
    }
}
