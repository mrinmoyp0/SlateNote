package com.slatenote.app.ink

/**
 * Unified Moto Pen / Android Stylus side-button gesture detector with debouncing across
 * KeyEvent (KEYCODE_STYLUS_BUTTON_*) and MotionEvent (ACTION_BUTTON_PRESS / buttonState),
 * supporting Single Click, Double Click, and Press-and-Hold.
 */
class StylusButtonGestureTracker(
    private val holdThresholdMs: Long = 320L,
    private val doubleClickWindowMs: Long = 310L,
    private val channelDedupeMs: Long = 28L,
    private val onSingleClick: () -> Unit,
    private val onDoubleClick: () -> Unit,
    private val onHoldStart: () -> Unit,
    private val onHoldEnd: () -> Unit
) {
    private var isPressed: Boolean = false
    private var pressDownTimeMs: Long = 0L
    private var lastEdgeTimeMs: Long = -10_000L
    private var holdActivated: Boolean = false
    private var waitingSecondClick: Boolean = false
    private var firstClickUpTimeMs: Long = 0L
    private var doubleClickEnabled: Boolean = true

    fun setDoubleClickEnabled(enabled: Boolean) {
        doubleClickEnabled = enabled
    }

    fun onButtonDown(nowMs: Long): Boolean {
        if (isPressed || (nowMs - lastEdgeTimeMs) < channelDedupeMs) {
            return false
        }
        isPressed = true
        pressDownTimeMs = nowMs
        lastEdgeTimeMs = nowMs
        holdActivated = false
        return true
    }

    fun onHoldTimerCheck(nowMs: Long): Boolean {
        if (!isPressed || holdActivated) return false
        if (nowMs - pressDownTimeMs >= holdThresholdMs) {
            holdActivated = true
            waitingSecondClick = false
            onHoldStart()
            return true
        }
        return false
    }

    fun activateHoldImmediately(): Boolean {
        if (!isPressed) return false
        if (!holdActivated) {
            holdActivated = true
            waitingSecondClick = false
            onHoldStart()
        }
        return true
    }

    /**
     * Call on button release. Returns true if a single-click timer should be scheduled.
     */
    fun onButtonUp(nowMs: Long): Boolean {
        if (!isPressed || (nowMs - lastEdgeTimeMs) < channelDedupeMs && (nowMs - pressDownTimeMs) < 12L) {
            if (!isPressed) return false
        }
        isPressed = false
        lastEdgeTimeMs = nowMs

        if (holdActivated || (nowMs - pressDownTimeMs) >= holdThresholdMs) {
            val wasHold = holdActivated
            holdActivated = false
            waitingSecondClick = false
            if (wasHold) {
                onHoldEnd()
            } else {
                onHoldStart()
                onHoldEnd()
            }
            return false
        }

        if (!doubleClickEnabled) {
            waitingSecondClick = false
            onSingleClick()
            return false
        }

        if (waitingSecondClick && (nowMs - firstClickUpTimeMs) <= doubleClickWindowMs) {
            waitingSecondClick = false
            onDoubleClick()
            return false
        }

        waitingSecondClick = true
        firstClickUpTimeMs = nowMs
        return true
    }

    fun onSingleClickTimeout(nowMs: Long): Boolean {
        if (waitingSecondClick && !isPressed && (nowMs - firstClickUpTimeMs) >= doubleClickWindowMs - 5L) {
            waitingSecondClick = false
            onSingleClick()
            return true
        }
        return false
    }

    fun reset() {
        val wasHold = holdActivated
        isPressed = false
        holdActivated = false
        waitingSecondClick = false
        if (wasHold) {
            onHoldEnd()
        }
    }

    fun isButtonHeldActive(): Boolean = isPressed && holdActivated
    fun isButtonDown(): Boolean = isPressed
}
