package com.example.bulk.data

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Software pedometer from accelerometer samples.
 * Peak of linear magnitude, cadence-clamped, with a short warmup so pocket jiggle
 * does not count as a walk.
 */
class AccelStepDetector(
    private val threshold: Float = 1.15f,
    private val minStepMs: Long = 333L,
    private val maxStepMs: Long = 2_000L,
    private val warmup: Int = 8
) {
    private var lastMag = 0f
    private var rising = false
    private var lastPeakMs = 0L
    private var streak = 0
    private var armed = false

    fun reset() {
        lastMag = 0f
        rising = false
        lastPeakMs = 0L
        streak = 0
        armed = false
    }

    /**
     * @param tMs monotonic milliseconds (elapsed realtime or sensor timestamp / 1e6)
     * @return newly accepted steps this sample (0, 1, or warmup burst)
     */
    fun onSample(x: Float, y: Float, z: Float, tMs: Long): Int {
        val mag = sqrt(x * x + y * y + z * z) - GRAVITY
        val peaked = abs(mag) > threshold && mag < lastMag && rising
        if (!rising && mag > lastMag && abs(mag) > threshold) {
            rising = true
        } else if (peaked) {
            rising = false
            val dt = if (lastPeakMs == 0L) minStepMs else tMs - lastPeakMs
            if (dt < minStepMs) {
                lastMag = mag
                return 0
            }
            if (dt > maxStepMs && lastPeakMs != 0L) {
                streak = 1
                armed = false
                lastPeakMs = tMs
                lastMag = mag
                return 0
            }
            lastPeakMs = tMs
            streak++
            lastMag = mag
            return if (!armed) {
                if (streak >= warmup) {
                    armed = true
                    streak
                } else 0
            } else 1
        }
        lastMag = mag
        return 0
    }

    private companion object {
        const val GRAVITY = 9.80665f
    }
}
