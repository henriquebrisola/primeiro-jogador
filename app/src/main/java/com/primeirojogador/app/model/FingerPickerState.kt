package com.primeirojogador.app.model

data class TouchPoint(
    val x: Float,
    val y: Float
)

data class FingerTouch(
    val id: Long,
    val position: TouchPoint,
    val colorHex: Long
)

data class SelectedWinner(
    val fingerId: Long,
    val position: TouchPoint,
    val colorHex: Long,
    val selectedAtMillis: Long
)

enum class PickerPhase {
    IDLE,
    WAITING_FOR_PLAYERS,
    COUNTDOWN,
    SELECTED
}

data class FingerPickerState(
    val fingers: Map<Long, FingerTouch> = emptyMap(),
    val phase: PickerPhase = PickerPhase.IDLE,
    val countdownStartedAtMillis: Long? = null,
    val countdownDurationMillis: Long = DEFAULT_COUNTDOWN_DURATION_MS,
    val winner: SelectedWinner? = null,
    val allFingersLiftedAfterSelection: Boolean = false
) {
    fun countdownProgress(nowMillis: Long): Float {
        if (phase != PickerPhase.COUNTDOWN) return 0f
        val startedAt = countdownStartedAtMillis ?: return 0f
        if (countdownDurationMillis <= 0L) return 1f
        val elapsed = (nowMillis - startedAt).coerceAtLeast(0L)
        return (elapsed.toFloat() / countdownDurationMillis.toFloat()).coerceIn(0f, 1f)
    }

    companion object {
        const val MIN_PLAYERS = 2
        const val DEFAULT_COUNTDOWN_DURATION_MS = 2_500L
        const val DEFAULT_POST_SELECTION_COOLDOWN_MS = 900L
    }
}
