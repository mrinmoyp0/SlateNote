package com.slatenote.app.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StylusButtonGestureTrackerTest {

    @Test
    fun distinguishesSingleClickDoubleClickAndHoldWithoutDuplicateChannelTriggers() {
        val events = mutableListOf<String>()
        val tracker = StylusButtonGestureTracker(
            holdThresholdMs = 320L,
            doubleClickWindowMs = 300L,
            channelDedupeMs = 25L,
            onSingleClick = { events.add("single") },
            onDoubleClick = { events.add("double") },
            onHoldStart = { events.add("hold_start") },
            onHoldEnd = { events.add("hold_end") }
        )

        // Single click (also verify duplicate Key+Motion down 10ms apart is deduped)
        assertThat(tracker.onButtonDown(1000L)).isTrue()
        assertThat(tracker.onButtonDown(1010L)).isFalse()
        assertThat(tracker.onButtonUp(1120L)).isTrue()
        assertThat(tracker.onSingleClickTimeout(1430L)).isTrue()
        assertThat(events).containsExactly("single").inOrder()

        events.clear()
        // Double click
        tracker.onButtonDown(2000L)
        tracker.onButtonUp(2090L)
        tracker.onButtonDown(2210L)
        assertThat(tracker.onButtonUp(2300L)).isFalse()
        assertThat(events).containsExactly("double").inOrder()

        events.clear()
        // Press & hold >= 320ms
        tracker.onButtonDown(3000L)
        assertThat(tracker.onHoldTimerCheck(3330L)).isTrue()
        assertThat(tracker.onButtonUp(3700L)).isFalse()
        assertThat(events).containsExactly("hold_start", "hold_end").inOrder()
    }
}
