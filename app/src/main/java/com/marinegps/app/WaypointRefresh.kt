package com.marinegps.app

internal fun acceptGpsSample(nowMs: Long, nanos: Long, previousNanos: Long?): Boolean =
    nanos > 0 && (previousNanos == null || nanos > previousNanos) &&
        freshFix(nowMs - nanos / 1_000_000L)

internal fun gpsQuality(accuracy: Float?): String = when {
    accuracy == null || !accuracy.isFinite() || accuracy < 0 -> "Unknown accuracy"
    accuracy <= 5f -> "Good"
    accuracy <= 15f -> "Moderate"
    else -> "Poor"
}

// Keep the user's place during normal updates. A new visible session or
// recovery from a stale fix starts at rank one unless the user is busy.
internal fun resetNearest(
    order: WaypointOrder, searching: Boolean, busy: Boolean,
    entering: Boolean, recovered: Boolean, atTop: Boolean, leaderChanged: Boolean
): Boolean = order == WaypointOrder.NEAREST && !searching && !busy &&
    (entering || recovered || (atTop && leaderChanged))
