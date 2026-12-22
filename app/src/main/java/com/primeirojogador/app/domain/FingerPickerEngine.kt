package com.primeirojogador.app.domain

import com.primeirojogador.app.model.FingerPalette
import com.primeirojogador.app.model.FingerPickerState
import com.primeirojogador.app.model.FingerTouch
import com.primeirojogador.app.model.PickerPhase
import com.primeirojogador.app.model.SelectedWinner
import com.primeirojogador.app.model.TouchPoint
import java.security.SecureRandom

/**
 * Pure state machine managing multi-touch finger tracking, countdown stability,
 * and fair random selection of the first player.
 */
class FingerPickerEngine(
    private val countdownDurationMillis: Long = FingerPickerState.DEFAULT_COUNTDOWN_DURATION_MS,
    private val postSelectionCooldownMillis: Long = FingerPickerState.DEFAULT_POST_SELECTION_COOLDOWN_MS,
    private val palette: List<Long> = FingerPalette.colors,
    private val randomIndex: (Int) -> Int = { bound -> SecureRandom().nextInt(bound) }
) {

    fun initialState(): FingerPickerState = FingerPickerState(
        countdownDurationMillis = countdownDurationMillis
    )

    fun onFingerDown(
        state: FingerPickerState,
        pointerId: Long,
        position: TouchPoint,
        nowMillis: Long
    ): FingerPickerState {
        if (state.phase == PickerPhase.SELECTED) {
            val winner = state.winner
            val cooldownElapsed = winner == null ||
                (nowMillis - winner.selectedAtMillis) >= postSelectionCooldownMillis
            return if (state.allFingersLiftedAfterSelection && cooldownElapsed) {
                startFreshRoundWithFinger(pointerId, position)
            } else {
                state
            }
        }

        if (pointerId in state.fingers) {
            return onFingerMove(state, pointerId, position)
        }

        val assignedColor = pickNextColor(state.fingers.values)
        val updatedFingers = state.fingers + (
            pointerId to FingerTouch(
                id = pointerId,
                position = position,
                colorHex = assignedColor
            )
        )

        return recomputeActivePhase(
            state = state.copy(fingers = updatedFingers),
            nowMillis = nowMillis
        )
    }

    fun onFingerMove(
        state: FingerPickerState,
        pointerId: Long,
        position: TouchPoint
    ): FingerPickerState {
        val existing = state.fingers[pointerId]
        val updatedFingers = if (existing != null) {
            state.fingers + (pointerId to existing.copy(position = position))
        } else {
            state.fingers
        }

        val updatedWinner = if (
            state.phase == PickerPhase.SELECTED &&
            state.winner?.fingerId == pointerId
        ) {
            state.winner.copy(position = position)
        } else {
            state.winner
        }

        return state.copy(
            fingers = updatedFingers,
            winner = updatedWinner
        )
    }

    fun onFingerUp(
        state: FingerPickerState,
        pointerId: Long,
        nowMillis: Long
    ): FingerPickerState {
        if (pointerId !in state.fingers) {
            return if (state.phase == PickerPhase.SELECTED && state.fingers.isEmpty()) {
                state.copy(allFingersLiftedAfterSelection = true)
            } else {
                state
            }
        }

        val updatedFingers = state.fingers - pointerId

        if (state.phase == PickerPhase.SELECTED) {
            return state.copy(
                fingers = updatedFingers,
                allFingersLiftedAfterSelection = state.allFingersLiftedAfterSelection ||
                    updatedFingers.isEmpty()
            )
        }

        return recomputeActivePhase(
            state = state.copy(fingers = updatedFingers),
            nowMillis = nowMillis
        )
    }

    fun onTick(
        state: FingerPickerState,
        nowMillis: Long
    ): FingerPickerState {
        if (state.phase != PickerPhase.COUNTDOWN) return state
        val startedAt = state.countdownStartedAtMillis ?: return state
        if (state.fingers.size < FingerPickerState.MIN_PLAYERS) {
            return recomputeActivePhase(state, nowMillis)
        }

        if (nowMillis - startedAt < state.countdownDurationMillis) {
            return state
        }

        val candidates = state.fingers.values.sortedBy { it.id }
        val chosenIndex = randomIndex(candidates.size).coerceIn(0, candidates.lastIndex)
        val chosenFinger = candidates[chosenIndex]

        return state.copy(
            phase = PickerPhase.SELECTED,
            countdownStartedAtMillis = null,
            winner = SelectedWinner(
                fingerId = chosenFinger.id,
                position = chosenFinger.position,
                colorHex = chosenFinger.colorHex,
                selectedAtMillis = nowMillis
            ),
            allFingersLiftedAfterSelection = false
        )
    }

    fun reset(): FingerPickerState = initialState()

    private fun startFreshRoundWithFinger(
        pointerId: Long,
        position: TouchPoint
    ): FingerPickerState {
        val finger = FingerTouch(
            id = pointerId,
            position = position,
            colorHex = palette.first()
        )
        return FingerPickerState(
            fingers = mapOf(pointerId to finger),
            phase = PickerPhase.WAITING_FOR_PLAYERS,
            countdownStartedAtMillis = null,
            countdownDurationMillis = countdownDurationMillis,
            winner = null,
            allFingersLiftedAfterSelection = false
        )
    }

    private fun recomputeActivePhase(
        state: FingerPickerState,
        nowMillis: Long
    ): FingerPickerState {
        return when {
            state.fingers.isEmpty() -> state.copy(
                phase = PickerPhase.IDLE,
                countdownStartedAtMillis = null,
                winner = null,
                allFingersLiftedAfterSelection = false
            )

            state.fingers.size < FingerPickerState.MIN_PLAYERS -> state.copy(
                phase = PickerPhase.WAITING_FOR_PLAYERS,
                countdownStartedAtMillis = null,
                winner = null,
                allFingersLiftedAfterSelection = false
            )

            else -> state.copy(
                phase = PickerPhase.COUNTDOWN,
                countdownStartedAtMillis = nowMillis,
                winner = null,
                allFingersLiftedAfterSelection = false
            )
        }
    }

    private fun pickNextColor(activeFingers: Collection<FingerTouch>): Long {
        val usedColors = activeFingers.mapTo(HashSet()) { it.colorHex }
        val unused = palette.firstOrNull { it !in usedColors }
        if (unused != null) return unused
        return palette[activeFingers.size % palette.size]
    }
}
