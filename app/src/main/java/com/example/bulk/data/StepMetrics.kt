package com.example.bulk.data

/** Mean adult step length used for km when height is unknown. */
const val STRIDE_METERS = 0.762f

/** Walking stride ≈ 41.5% of height. */
internal const val STRIDE_HEIGHT_RATIO = 0.415f

internal const val MAX_COUNTER_BATCH = 800

fun strideMeters(heightCm: Int): Float {
    if (heightCm in 100..250) return heightCm / 100f * STRIDE_HEIGHT_RATIO
    return STRIDE_METERS
}

fun distanceMeters(steps: Int, heightCm: Int = 0): Float = steps * strideMeters(heightCm)

fun distanceKm(steps: Int, heightCm: Int = 0): Float = distanceMeters(steps, heightCm) / 1000f

internal fun isPlausibleCounterRaw(raw: Long): Boolean = raw in 0..Int.MAX_VALUE.toLong()

internal fun isCounterSpike(delta: Long): Boolean = delta > MAX_COUNTER_BATCH

internal fun isCounterReset(raw: Long, lastRaw: Long): Boolean = lastRaw >= 0L && raw < lastRaw

/** Rough walking energy: ~0.04 kcal per step. */
fun kcalForSteps(steps: Int): Int = (steps * 0.04f).toInt()

internal const val FLEX_UNLOCK_STEPS = 4_000

/** Typical daily-step curve: share of walkers you are ahead of (0–1). */
internal fun walkPercentile(steps: Int): Float {
    val points = PERCENTILE_POINTS
    val s = steps.coerceAtLeast(0)
    if (s >= points.last().first) return points.last().second
    for (i in 0 until points.lastIndex) {
        val (a, pa) = points[i]
        val (b, pb) = points[i + 1]
        if (s in a..b) {
            val t = (s - a).toFloat() / (b - a)
            return pa + (pb - pa) * t
        }
    }
    return 0f
}

internal fun walkPercent(steps: Int): Int =
    (walkPercentile(steps) * 100f).toInt().coerceIn(1, 99)

private val PERCENTILE_POINTS = listOf(
    0 to 0f, 1_000 to 0.08f, 2_000 to 0.18f, 3_000 to 0.32f,
    4_000 to 0.45f, 5_000 to 0.55f, 6_000 to 0.64f, 7_000 to 0.72f,
    8_000 to 0.78f, 9_000 to 0.83f, 10_000 to 0.88f, 11_000 to 0.91f,
    12_000 to 0.94f, 15_000 to 0.97f, 20_000 to 0.99f, 30_000 to 0.997f
)
