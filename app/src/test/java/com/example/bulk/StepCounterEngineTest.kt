package com.example.bulk

import com.example.bulk.data.StepCounterEngine
import com.example.bulk.data.StepFilterConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class StepCounterEngineTest {

    private val defaultFakeConfig = StepFilterConfig(
        enabled = true,
        startSteps = 5_000,
        endSteps = 7_000,
        extraStepsPerCount = 2 // 3 physical steps = 1 counted step
    )

    @Test
    fun originalMode_countsOneToOneEverywhere() {
        val original = defaultFakeConfig.copy(enabled = false)
        val r1 = StepCounterEngine.processRawSteps(0, 0, 5_000, original)
        assertEquals(5_000, r1.addedCountedSteps)
        assertEquals(0, r1.newPendingSubSteps)

        val r2 = StepCounterEngine.processRawSteps(5_500, 2, 100, original)
        assertEquals(100, r2.addedCountedSteps)
        assertEquals(0, r2.newPendingSubSteps)
    }

    @Test
    fun fakeMode_before5000_countsOneToOne() {
        val r = StepCounterEngine.processRawSteps(4_995, 0, 5, defaultFakeConfig)
        assertEquals(5, r.addedCountedSteps)
        assertEquals(0, r.newPendingSubSteps)
    }

    @Test
    fun fakeMode_between5000And7000_requiresTwoExtraStepsPerOne() {
        // Walk 1 step at 5000 -> 0 counted, 1 pending
        val s1 = StepCounterEngine.processRawSteps(5_000, 0, 1, defaultFakeConfig)
        assertEquals(0, s1.addedCountedSteps)
        assertEquals(1, s1.newPendingSubSteps)

        // Walk 1 more step -> 0 counted, 2 pending
        val s2 = StepCounterEngine.processRawSteps(5_000, s1.newPendingSubSteps, 1, defaultFakeConfig)
        assertEquals(0, s2.addedCountedSteps)
        assertEquals(2, s2.newPendingSubSteps)

        // Walk 3rd step -> +1 counted (5001), 0 pending
        val s3 = StepCounterEngine.processRawSteps(5_000, s2.newPendingSubSteps, 1, defaultFakeConfig)
        assertEquals(1, s3.addedCountedSteps)
        assertEquals(0, s3.newPendingSubSteps)

        // 6000 raw steps from 5000 -> reaches 7000
        val batch = StepCounterEngine.processRawSteps(5_000, 0, 6_000, defaultFakeConfig)
        assertEquals(2_000, batch.addedCountedSteps)
        assertEquals(0, batch.newPendingSubSteps)
    }

    @Test
    fun fakeMode_after7000_resumesNormalCounting() {
        val r = StepCounterEngine.processRawSteps(7_000, 0, 250, defaultFakeConfig)
        assertEquals(250, r.addedCountedSteps)
        assertEquals(0, r.newPendingSubSteps)
    }

    @Test
    fun fakeMode_singleBatchCrossingAllThreeZones_matchesStepByStep() {
        // Start at 4990, walk 10 (to 5000) + 6000 (5000..7000) + 50 (7000..7050) = 6060 raw steps
        val batch = StepCounterEngine.processRawSteps(4_990, 0, 6_060, defaultFakeConfig)
        assertEquals(2_060, batch.addedCountedSteps) // 4990 + 2060 = 7050
        assertEquals(0, batch.newPendingSubSteps)

        // Verify step-by-step simulation produces identical result
        var counted = 4_990
        var pending = 0
        repeat(6_060) {
            val step = StepCounterEngine.processRawSteps(counted, pending, 1, defaultFakeConfig)
            counted += step.addedCountedSteps
            pending = step.newPendingSubSteps
        }
        assertEquals(7_050, counted)
        assertEquals(0, pending)
    }

    @Test
    fun fakeMode_customRangeAndExtraSteps_worksCorrectly() {
        val custom = StepFilterConfig(
            enabled = true,
            startSteps = 1_000,
            endSteps = 1_500,
            extraStepsPerCount = 1 // 2 physical steps = 1 counted step
        )
        // 500 counted steps in [1000, 1500) need 1000 raw steps
        val r = StepCounterEngine.processRawSteps(900, 0, 100 + 1_000 + 50, custom)
        assertEquals(100 + 500 + 50, r.addedCountedSteps)
        assertEquals(0, r.newPendingSubSteps)
    }

    @Test
    fun invalidRange_fallsBackToNormalCounting() {
        val invalid = StepFilterConfig(
            enabled = true,
            startSteps = 7_000,
            endSteps = 5_000,
            extraStepsPerCount = 2
        )
        val r = StepCounterEngine.processRawSteps(5_000, 0, 10, invalid)
        assertEquals(10, r.addedCountedSteps)
        assertEquals(0, r.newPendingSubSteps)
    }
}
