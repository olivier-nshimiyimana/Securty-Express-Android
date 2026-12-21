package com.securityexpress.patrol

import android.content.Context

internal object RingTracker {
    private const val PREFS = "ring_tracker"

    fun onRing(context: Context, rawNumber: String, now: Long = System.currentTimeMillis()): RingDecision {
        val key = PhoneNumbers.normalize(rawNumber) ?: return RingDecision.Ignored
        synchronized(this) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val stored = prefs.getLong(key, Long.MIN_VALUE)
            val last = if (stored == Long.MIN_VALUE) null else stored
            val decision = RingClassifier.classify(last, now)
            if (decision != RingDecision.Duplicate) {
                prefs.edit().putLong(key, now).commit()
            }
            return decision
        }
    }
}
