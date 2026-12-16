package com.tevish.gestures

import android.content.Context
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * Gesture handler for TEVISH (Phase 1).
 *
 * Eyes-free gesture controls:
 *   Single Tap            → "What is ahead?" (one-shot detection query)
 *   Double Tap            → Toggle continuous detection (active / paused)
 *   Swipe Right           → Trigger OCR / text reader
 *   Swipe Left            → Toggle Find Object mode
 *   Two-Finger Long Press → Emergency SOS trigger
 *
 * Conflict Prevention:
 *   - Uses [onSingleTapConfirmed] to strictly prevent double-taps from firing single-taps.
 *   - Completely suppresses single-finger gestures whenever two pointers are touching.
 *   - Two-finger long press requires sustained hold (1500ms) with minimal drift.
 */
class GestureManager(
    context: Context,
    private val listener: GestureListener
) {

    companion object {
        private const val TAG = "GestureManager"
        private const val SWIPE_DISTANCE_THRESHOLD = 120
        private const val SWIPE_VELOCITY_THRESHOLD = 150
        private const val TWO_FINGER_HOLD_TIME_MS = 1500L
        private const val MAX_DRIFT_DISTANCE_PX = 100f
    }

    interface GestureListener {
        fun onSingleTap()
        fun onDoubleTap()
        fun onSwipeRight()
        fun onSwipeLeft()
        fun onTwoFingerLongPress()
    }

    private var isTwoFingerGestureActive = false
    private var twoFingerStartTime = 0L
    private var initialX1 = 0f
    private var initialY1 = 0f
    private var hasTriggeredSos = false

    private val gestureDetector = GestureDetector(context,
        object : GestureDetector.SimpleOnGestureListener() {

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isTwoFingerGestureActive || hasTriggeredSos) return false
                Log.d(TAG, "Gesture confirmed: Single Tap")
                listener.onSingleTap()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isTwoFingerGestureActive || hasTriggeredSos) return false
                Log.d(TAG, "Gesture confirmed: Double Tap")
                listener.onDoubleTap()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || isTwoFingerGestureActive || hasTriggeredSos) return false

                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y

                // Must be predominantly horizontal
                if (abs(diffX) > abs(diffY) &&
                    abs(diffX) > SWIPE_DISTANCE_THRESHOLD &&
                    abs(velocityX) > SWIPE_VELOCITY_THRESHOLD
                ) {
                    if (diffX > 0) {
                        Log.d(TAG, "Gesture confirmed: Swipe Right (OCR)")
                        listener.onSwipeRight()
                    } else {
                        Log.d(TAG, "Gesture confirmed: Swipe Left (Find Object)")
                        listener.onSwipeLeft()
                    }
                    return true
                }
                return false
            }
        }
    )

    /**
     * Attach gesture detection to target touch surface.
     */
    fun attachToView(view: View) {
        view.setOnTouchListener { _, event ->
            // 1. Process two-finger gestures first
            val consumedByTwoFinger = handleTwoFingerEvents(event)

            // 2. Only pass to single-finger GestureDetector if no multi-touch gesture is active
            if (!isTwoFingerGestureActive && !consumedByTwoFinger) {
                gestureDetector.onTouchEvent(event)
            }

            true
        }

        view.isFocusable = true
        view.isClickable = true
    }

    private fun handleTwoFingerEvents(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    isTwoFingerGestureActive = true
                    twoFingerStartTime = System.currentTimeMillis()
                    initialX1 = event.getX(0)
                    initialY1 = event.getY(0)
                    hasTriggeredSos = false
                    Log.d(TAG, "Two fingers down detected")
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (isTwoFingerGestureActive && event.pointerCount == 2 && !hasTriggeredSos) {
                    val driftX = abs(event.getX(0) - initialX1)
                    val driftY = abs(event.getY(0) - initialY1)

                    if (driftX > MAX_DRIFT_DISTANCE_PX || driftY > MAX_DRIFT_DISTANCE_PX) {
                        // User is dragging two fingers, not holding in place
                        isTwoFingerGestureActive = false
                        return false
                    }

                    val elapsed = System.currentTimeMillis() - twoFingerStartTime
                    if (elapsed >= TWO_FINGER_HOLD_TIME_MS) {
                        hasTriggeredSos = true
                        Log.i(TAG, "Gesture confirmed: Two-finger long press (SOS)")
                        listener.onTwoFingerLongPress()
                        return true
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.pointerCount <= 2) {
                    isTwoFingerGestureActive = false
                }
            }
        }
        return isTwoFingerGestureActive
    }
}
