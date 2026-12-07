package com.example.bulk.data

/**
 * Configuration for the optional weighted ("Fake Steps") counting mode.
 *
 * When [enabled] is false ("Original" mode), every physical step counts 1:1.
 * When [enabled] is true, physical steps below [startSteps] count 1:1,
 * steps in [startSteps, endSteps) require (1 + [extraStepsPerCount]) physical
 * steps to count as 1 step, and steps at or above [endSteps] resume 1:1.
 */
data class StepFilterConfig(
    val enabled: Boolean = false,
    val startSteps: Int = DEFAULT_START_STEPS,
    val endSteps: Int = DEFAULT_END_STEPS,
    val extraStepsPerCount: Int = DEFAULT_EXTRA_STEPS
) {
    val stepsPerCount: Int
        get() = 1 + extraStepsPerCount.coerceAtLeast(0)

    val isValid: Boolean
        get() = enabled && startSteps >= 0 && endSteps > startSteps && extraStepsPerCount >= 1

    companion object {
        const val DEFAULT_START_STEPS = 5_000
        const val DEFAULT_END_STEPS = 7_000
        const val DEFAULT_EXTRA_STEPS = 2
    }
}

data class StepProcessResult(
    val addedCountedSteps: Int,
    val newPendingSubSteps: Int
)

object StepCounterEngine {

    /**
     * Converts [rawDelta] physical steps into counted steps given the user's
     * [currentCountedTotal] for today and [pendingSubSteps] carried over
     * inside the weighted zone.
     */
    fun processRawSteps(
        currentCountedTotal: Int,
        pendingSubSteps: Int,
        rawDelta: Int,
        config: StepFilterConfig
    ): StepProcessResult {
        if (rawDelta <= 0) {
            val clampedPending = if (config.isValid && currentCountedTotal in config.startSteps until config.endSteps) {
                pendingSubSteps.coerceIn(0, config.stepsPerCount - 1)
            } else {
                0
            }
            return StepProcessResult(addedCountedSteps = 0, newPendingSubSteps = clampedPending)
        }

        if (!config.isValid) {
            return StepProcessResult(addedCountedSteps = rawDelta, newPendingSubSteps = 0)
        }

        val stepCost = config.stepsPerCount
        var remaining = rawDelta
        var counted = currentCountedTotal.coerceAtLeast(0)
        var pending = if (counted in config.startSteps until config.endSteps) {
            pendingSubSteps.coerceIn(0, stepCost - 1)
        } else {
            0
        }
        var added = 0

        // Phase 1: Normal 1:1 counting before startSteps
        if (counted < config.startSteps && remaining > 0) {
            val canTake = minOf(remaining, config.startSteps - counted)
            added += canTake
            counted += canTake
            remaining -= canTake
            pending = 0
        }

        // Phase 2: Weighted counting inside [startSteps, endSteps)
        if (counted in config.startSteps until config.endSteps && remaining > 0) {
            val needCounted = config.endSteps - counted
            val rawNeededToExit = needCounted.toLong() * stepCost - pending
            if (remaining.toLong() >= rawNeededToExit) {
                added += needCounted
                counted = config.endSteps
                remaining -= rawNeededToExit.toInt()
                pending = 0
            } else {
                val totalSub = pending + remaining
                val gained = totalSub / stepCost
                pending = totalSub % stepCost
                added += gained
                counted += gained
                remaining = 0
            }
        }

        // Phase 3: Normal 1:1 counting at or above endSteps
        if (counted >= config.endSteps && remaining > 0) {
            added += remaining
            remaining = 0
            pending = 0
        }

        return StepProcessResult(
            addedCountedSteps = added,
            newPendingSubSteps = pending
        )
    }
}
