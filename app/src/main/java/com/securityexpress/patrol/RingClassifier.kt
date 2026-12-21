package com.securityexpress.patrol

internal enum class RingDecision {
    Ignored,
    Duplicate,
    Panic,
    Tamper
}

internal object RingClassifier {
    /** Second PHONE_STATE or screening event for the same attempt. */
    const val SAME_CALL_WINDOW_MS = 4_000L

    /** A new call from the same panel inside this window is a tamper breach. */
    const val TAMPER_WINDOW_MS = 35_000L

    fun classify(lastTimestamp: Long?, now: Long): RingDecision {
        if (lastTimestamp == null) return RingDecision.Panic
        val delta = now - lastTimestamp
        if (delta < 0) return RingDecision.Panic
        if (delta < SAME_CALL_WINDOW_MS) return RingDecision.Duplicate
        if (delta < TAMPER_WINDOW_MS) return RingDecision.Tamper
        return RingDecision.Panic
    }
}
