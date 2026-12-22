package com.primeirojogador.app.domain

import com.primeirojogador.app.model.PickerPhase
import com.primeirojogador.app.model.TouchPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerPickerEngineTest {

    private fun createEngine(selectedIndex: Int = 0): FingerPickerEngine =
        FingerPickerEngine(
            countdownDurationMillis = 2_000L,
            postSelectionCooldownMillis = 800L,
            randomIndex = { selectedIndex }
        )

    @Test
    fun singleFingerEntersWaitingPhaseWithoutStartingCountdown() {
        val engine = createEngine()
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 1L, position = TouchPoint(100f, 200f), nowMillis = 1_000L)

        assertEquals(PickerPhase.WAITING_FOR_PLAYERS, state.phase)
        assertEquals(1, state.fingers.size)
        assertNull(state.countdownStartedAtMillis)
        assertNull(state.winner)
    }

    @Test
    fun twoFingersStartCountdownWithDistinctColors() {
        val engine = createEngine()
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 1L, position = TouchPoint(100f, 200f), nowMillis = 1_000L)
        state = engine.onFingerDown(state, pointerId = 2L, position = TouchPoint(300f, 400f), nowMillis = 1_300L)

        assertEquals(PickerPhase.COUNTDOWN, state.phase)
        assertEquals(2, state.fingers.size)
        assertEquals(1_300L, state.countdownStartedAtMillis)
        assertNotEquals(state.fingers[1L]?.colorHex, state.fingers[2L]?.colorHex)
    }

    @Test
    fun addingThirdFingerResetsCountdown() {
        val engine = createEngine()
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 1L, position = TouchPoint(10f, 10f), nowMillis = 1_000L)
        state = engine.onFingerDown(state, pointerId = 2L, position = TouchPoint(20f, 20f), nowMillis = 1_200L)
        state = engine.onFingerDown(state, pointerId = 3L, position = TouchPoint(30f, 30f), nowMillis = 2_500L)

        assertEquals(PickerPhase.COUNTDOWN, state.phase)
        assertEquals(3, state.fingers.size)
        assertEquals(2_500L, state.countdownStartedAtMillis)
    }

    @Test
    fun tickSelectsWinnerOnceCountdownCompletes() {
        val engine = createEngine(selectedIndex = 1)
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 10L, position = TouchPoint(50f, 60f), nowMillis = 1_000L)
        state = engine.onFingerDown(state, pointerId = 20L, position = TouchPoint(150f, 260f), nowMillis = 1_500L)

        // Before countdown completes, still in countdown
        state = engine.onTick(state, nowMillis = 3_499L)
        assertEquals(PickerPhase.COUNTDOWN, state.phase)
        assertNull(state.winner)

        // At countdown completion, second sorted candidate (pointerId = 20L) wins
        state = engine.onTick(state, nowMillis = 3_500L)
        assertEquals(PickerPhase.SELECTED, state.phase)
        assertNotNull(state.winner)
        assertEquals(20L, state.winner?.fingerId)
        assertEquals(TouchPoint(150f, 260f), state.winner?.position)
        assertFalse(state.allFingersLiftedAfterSelection)
    }

    @Test
    fun winnerFollowsFingerMovementAndRemainsVisibleWhenLifted() {
        val engine = createEngine(selectedIndex = 0)
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 1L, position = TouchPoint(100f, 100f), nowMillis = 0L)
        state = engine.onFingerDown(state, pointerId = 2L, position = TouchPoint(200f, 200f), nowMillis = 100L)
        state = engine.onTick(state, nowMillis = 2_100L)

        // Winner moves their finger
        state = engine.onFingerMove(state, pointerId = 1L, position = TouchPoint(125f, 140f))
        assertEquals(TouchPoint(125f, 140f), state.winner?.position)

        // Both players lift their fingers -> winner remains displayed at last position
        state = engine.onFingerUp(state, pointerId = 1L, nowMillis = 2_200L)
        state = engine.onFingerUp(state, pointerId = 2L, nowMillis = 2_300L)

        assertEquals(PickerPhase.SELECTED, state.phase)
        assertEquals(TouchPoint(125f, 140f), state.winner?.position)
        assertTrue(state.allFingersLiftedAfterSelection)
    }

    @Test
    fun newTouchStartsFreshRoundOnlyAfterAllFingersLiftedAndCooldownElapsed() {
        val engine = createEngine(selectedIndex = 0)
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 1L, position = TouchPoint(10f, 10f), nowMillis = 0L)
        state = engine.onFingerDown(state, pointerId = 2L, position = TouchPoint(20f, 20f), nowMillis = 100L)
        state = engine.onTick(state, nowMillis = 2_100L)
        state = engine.onFingerUp(state, pointerId = 1L, nowMillis = 2_200L)
        state = engine.onFingerUp(state, pointerId = 2L, nowMillis = 2_250L)

        // Touch during cooldown (< 800ms after 2_100L) is ignored
        state = engine.onFingerDown(state, pointerId = 3L, position = TouchPoint(50f, 50f), nowMillis = 2_500L)
        assertEquals(PickerPhase.SELECTED, state.phase)

        // Touch after cooldown (>= 2_900L) starts a fresh round immediately
        state = engine.onFingerDown(state, pointerId = 4L, position = TouchPoint(80f, 90f), nowMillis = 3_000L)
        assertEquals(PickerPhase.WAITING_FOR_PLAYERS, state.phase)
        assertEquals(1, state.fingers.size)
        assertNull(state.winner)
    }

    @Test
    fun liftingBackToOneFingerCancelsCountdown() {
        val engine = createEngine()
        var state = engine.initialState()

        state = engine.onFingerDown(state, pointerId = 1L, position = TouchPoint(10f, 10f), nowMillis = 0L)
        state = engine.onFingerDown(state, pointerId = 2L, position = TouchPoint(20f, 20f), nowMillis = 100L)
        state = engine.onFingerUp(state, pointerId = 2L, nowMillis = 500L)

        assertEquals(PickerPhase.WAITING_FOR_PLAYERS, state.phase)
        assertNull(state.countdownStartedAtMillis)

        state = engine.onFingerUp(state, pointerId = 1L, nowMillis = 700L)
        assertEquals(PickerPhase.IDLE, state.phase)
        assertTrue(state.fingers.isEmpty())
    }
}
