package com.cetap.app.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cetap.app.R
import com.cetap.app.ads.AdBanner
import com.cetap.app.billing.BillingUiState
import com.cetap.app.domain.FingerPickerEngine
import com.cetap.app.model.FingerPickerState
import com.cetap.app.model.FingerTouch
import com.cetap.app.model.PickerPhase
import com.cetap.app.model.SelectedWinner
import com.cetap.app.model.TouchPoint
import com.cetap.app.ui.theme.AppAccent
import com.cetap.app.ui.theme.AppBackground
import com.cetap.app.ui.theme.AppMutedText
import com.cetap.app.ui.theme.AppOnBackground
import com.cetap.app.ui.theme.AppSurface
import kotlinx.coroutines.delay

@Composable
fun FingerPickerScreen(
    modifier: Modifier = Modifier,
    engine: FingerPickerEngine = remember { FingerPickerEngine() },
    billingState: BillingUiState = BillingUiState(),
    onPurchaseRemoveAds: () -> Unit = {},
    onRestorePurchases: () -> Unit = {},
    onDismissBillingMessage: () -> Unit = {}
) {
    var pickerState by remember { mutableStateOf(engine.initialState()) }
    var nowMillis by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var cooldownReady by remember { mutableStateOf(false) }
    var showRemoveAdsDialog by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()
    val winnerBadgeText = stringResource(R.string.winner_badge)

    val winnerReveal = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "fingerPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseValue"
    )
    val idleOrbit by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idleOrbit"
    )

    // Frame-accurate countdown loop while waiting to pick a winner.
    LaunchedEffect(pickerState.phase, pickerState.countdownStartedAtMillis) {
        if (pickerState.phase == PickerPhase.COUNTDOWN) {
            while (pickerState.phase == PickerPhase.COUNTDOWN) {
                withFrameMillis {
                    val current = SystemClock.elapsedRealtime()
                    nowMillis = current
                    pickerState = engine.onTick(pickerState, current)
                }
            }
        }
    }

    // Celebrate when a winner is selected and track cooldown for starting a new round.
    LaunchedEffect(pickerState.winner?.selectedAtMillis) {
        val winner = pickerState.winner
        if (pickerState.phase == PickerPhase.SELECTED && winner != null) {
            cooldownReady = false
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            winnerReveal.snapTo(0f)
            winnerReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
            val remaining = FingerPickerState.DEFAULT_POST_SELECTION_COOLDOWN_MS -
                (SystemClock.elapsedRealtime() - winner.selectedAtMillis)
            if (remaining > 0L) {
                delay(remaining)
            }
            cooldownReady = true
        } else {
            cooldownReady = false
            winnerReveal.snapTo(0f)
        }
    }

    val countdownProgress = pickerState.countdownProgress(nowMillis)
    val canTapToRestart = pickerState.phase == PickerPhase.SELECTED &&
        pickerState.allFingersLiftedAfterSelection &&
        cooldownReady

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(engine) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Main)
                        val eventTime = SystemClock.elapsedRealtime()
                        nowMillis = eventTime

                        for (change in event.changes) {
                            val pointerId = change.id.value
                            val point = TouchPoint(change.position.x, change.position.y)

                            when {
                                change.pressed && !change.previousPressed -> {
                                    if (!change.isConsumed) {
                                        val beforeCount = pickerState.fingers.size
                                        pickerState = engine.onFingerDown(
                                            state = pickerState,
                                            pointerId = pointerId,
                                            position = point,
                                            nowMillis = eventTime
                                        )
                                        if (pickerState.fingers.size > beforeCount) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        change.consume()
                                    }
                                }

                                change.pressed && change.previousPressed -> {
                                    pickerState = engine.onFingerMove(
                                        state = pickerState,
                                        pointerId = pointerId,
                                        position = point
                                    )
                                    change.consume()
                                }

                                !change.pressed && change.previousPressed -> {
                                    pickerState = engine.onFingerUp(
                                        state = pickerState,
                                        pointerId = pointerId,
                                        nowMillis = eventTime
                                    )
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // Multi-touch visual canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (pickerState.phase == PickerPhase.IDLE) {
                drawIdleBackdrop(idleOrbit)
            }

            val winner = pickerState.winner
            if (pickerState.phase == PickerPhase.SELECTED && winner != null) {
                drawWinnerSpotlight(
                    winner = winner,
                    reveal = winnerReveal.value
                )
            }

            // Draw all fingers currently touching the screen
            pickerState.fingers.values.forEach { finger ->
                val isWinner = pickerState.phase == PickerPhase.SELECTED &&
                    winner?.fingerId == finger.id

                if (!isWinner) {
                    val isDimmed = pickerState.phase == PickerPhase.SELECTED
                    drawFingerTouch(
                        finger = finger,
                        pulse = pulse,
                        countdownProgress = if (pickerState.phase == PickerPhase.COUNTDOWN) {
                            countdownProgress
                        } else {
                            0f
                        },
                        isDimmed = isDimmed
                    )
                }
            }

            // Draw the selected winner on top so it always stands out unmistakably
            if (pickerState.phase == PickerPhase.SELECTED && winner != null) {
                drawSelectedWinner(
                    winner = winner,
                    reveal = winnerReveal.value,
                    pulse = pulse,
                    textMeasurer = textMeasurer,
                    badgeText = winnerBadgeText
                )
            }
        }

        // Idle instructions centered on screen
        androidx.compose.animation.AnimatedVisibility(
            visible = pickerState.phase == PickerPhase.IDLE,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Text(
                    text = stringResource(R.string.idle_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = AppOnBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.idle_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppMutedText,
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                )
            }
        }

        // Subtle "Remove Ads" button in the top-right while idle
        androidx.compose.animation.AnimatedVisibility(
            visible = !billingState.adsRemoved && pickerState.phase == PickerPhase.IDLE,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 14.dp, end = 16.dp)
        ) {
            OutlinedButton(
                onClick = { showRemoveAdsDialog = true },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AppSurface.copy(alpha = 0.85f),
                    contentColor = AppAccent
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = AppAccent.copy(alpha = 0.55f)
                )
            ) {
                Text(
                    text = stringResource(R.string.remove_ads_chip),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        // Top status pill during active touches or selection
        androidx.compose.animation.AnimatedVisibility(
            visible = pickerState.phase != PickerPhase.IDLE,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 20.dp, start = 20.dp, end = 20.dp)
        ) {
            StatusBanner(
                state = pickerState,
                canTapToRestart = canTapToRestart
            )
        }

        // Reset button when a winner is displayed
        androidx.compose.animation.AnimatedVisibility(
            visible = pickerState.phase == PickerPhase.SELECTED,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (billingState.adsRemoved) {
                        Modifier.navigationBarsPadding()
                    } else {
                        Modifier
                    }
                )
                .padding(bottom = 28.dp)
        ) {
            val accentColor = pickerState.winner?.let { Color(it.colorHex) } ?: AppAccent
            FilledTonalButton(
                onClick = { pickerState = engine.reset() },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = AppSurface.copy(alpha = 0.92f),
                    contentColor = AppOnBackground
                ),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(999.dp)
                )
            ) {
                Text(
                    text = stringResource(R.string.action_new_round),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
        }

        if (!billingState.adsRemoved) {
            AdBanner()
        }
    }

    if (showRemoveAdsDialog) {
        RemoveAdsDialog(
            billingState = billingState,
            onPurchaseClick = onPurchaseRemoveAds,
            onRestoreClick = onRestorePurchases,
            onDismiss = {
                showRemoveAdsDialog = false
                onDismissBillingMessage()
            }
        )
    }
}

@Composable
private fun StatusBanner(
    state: FingerPickerState,
    canTapToRestart: Boolean
) {
    val winnerColor = state.winner?.let { Color(it.colorHex) } ?: AppAccent

    val (title, subtitle, borderColor) = when (state.phase) {
        PickerPhase.WAITING_FOR_PLAYERS -> Triple(
            stringResource(R.string.waiting_one_finger),
            null,
            AppMutedText.copy(alpha = 0.35f)
        )

        PickerPhase.COUNTDOWN -> Triple(
            stringResource(R.string.countdown_status, state.fingers.size),
            null,
            AppAccent.copy(alpha = 0.6f)
        )

        PickerPhase.SELECTED -> Triple(
            stringResource(R.string.winner_title),
            if (canTapToRestart) {
                stringResource(R.string.winner_subtitle_ready)
            } else {
                stringResource(R.string.winner_subtitle_holding)
            },
            winnerColor.copy(alpha = 0.85f)
        )

        PickerPhase.IDLE -> Triple("", null, Color.Transparent)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(
                color = AppSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(24.dp)
            )
            .border(
                width = 1.25.dp,
                color = borderColor,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = AppOnBackground,
            textAlign = TextAlign.Center
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppMutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun DrawScope.drawIdleBackdrop(orbit: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseRadius = size.minDimension * 0.28f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                AppAccent.copy(alpha = 0.10f),
                Color.Transparent
            ),
            center = center,
            radius = baseRadius * 1.9f
        ),
        radius = baseRadius * 1.9f,
        center = center
    )

    val expandingRadius = baseRadius * (0.75f + orbit * 0.55f)
    val expandingAlpha = (1f - orbit) * 0.16f
    drawCircle(
        color = AppAccent.copy(alpha = expandingAlpha),
        radius = expandingRadius,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawFingerTouch(
    finger: FingerTouch,
    pulse: Float,
    countdownProgress: Float,
    isDimmed: Boolean
) {
    val center = Offset(finger.position.x, finger.position.y)
    val baseColor = Color(finger.colorHex)

    if (isDimmed) {
        val dimmedRadius = 32.dp.toPx()
        drawCircle(
            color = baseColor.copy(alpha = 0.18f),
            radius = dimmedRadius,
            center = center
        )
        drawCircle(
            color = baseColor.copy(alpha = 0.35f),
            radius = dimmedRadius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        return
    }

    val coreRadius = 42.dp.toPx()
    val outerRingRadius = 54.dp.toPx() + pulse * 6.dp.toPx()
    val glowRadius = 82.dp.toPx()

    // Soft radial aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                baseColor.copy(alpha = 0.35f),
                baseColor.copy(alpha = 0.0f)
            ),
            center = center,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = center
    )

    // Pulsing outer ring
    drawCircle(
        color = baseColor.copy(alpha = 0.65f),
        radius = outerRingRadius,
        center = center,
        style = Stroke(width = 3.dp.toPx())
    )

    // Solid main circle under fingertip
    drawCircle(
        color = baseColor,
        radius = coreRadius,
        center = center
    )

    // Inner bright highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.28f),
        radius = coreRadius * 0.48f,
        center = center
    )

    // Radial countdown progress arc around every touching finger
    if (countdownProgress > 0f) {
        val progressRadius = outerRingRadius + 7.dp.toPx()
        val arcTopLeft = Offset(center.x - progressRadius, center.y - progressRadius)
        val arcSize = Size(progressRadius * 2f, progressRadius * 2f)

        drawArc(
            color = Color.White.copy(alpha = 0.92f),
            startAngle = -90f,
            sweepAngle = 360f * countdownProgress,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawWinnerSpotlight(
    winner: SelectedWinner,
    reveal: Float
) {
    val center = Offset(winner.position.x, winner.position.y)
    val winnerColor = Color(winner.colorHex)
    val maxRadius = size.maxDimension * (0.45f + 0.55f * reveal)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                winnerColor.copy(alpha = 0.32f * reveal),
                winnerColor.copy(alpha = 0.10f * reveal),
                Color.Transparent
            ),
            center = center,
            radius = maxRadius.coerceAtLeast(1f)
        ),
        radius = maxRadius.coerceAtLeast(1f),
        center = center
    )
}

private fun DrawScope.drawSelectedWinner(
    winner: SelectedWinner,
    reveal: Float,
    pulse: Float,
    textMeasurer: TextMeasurer,
    badgeText: String
) {
    val center = Offset(winner.position.x, winner.position.y)
    val winnerColor = Color(winner.colorHex)

    // Expanding shockwave ring on selection reveal
    if (reveal < 1f) {
        val shockwaveRadius = 56.dp.toPx() + reveal * 170.dp.toPx()
        drawCircle(
            color = Color.White.copy(alpha = (1f - reveal) * 0.75f),
            radius = shockwaveRadius,
            center = center,
            style = Stroke(width = 5.dp.toPx() * (1f - reveal * 0.6f))
        )
    }

    val coreRadius = (48.dp.toPx() + reveal * 10.dp.toPx()) + pulse * 3.dp.toPx()
    val outerHaloRadius = coreRadius + 16.dp.toPx() + pulse * 8.dp.toPx()

    // Glowing halo ring
    drawCircle(
        color = winnerColor.copy(alpha = 0.50f),
        radius = outerHaloRadius,
        center = center,
        style = Stroke(width = 4.dp.toPx())
    )

    // Winner main disc
    drawCircle(
        color = winnerColor,
        radius = coreRadius,
        center = center
    )

    // Crisp white selection border
    drawCircle(
        color = Color.White,
        radius = coreRadius + 4.dp.toPx(),
        center = center,
        style = Stroke(width = 4.5.dp.toPx())
    )

    // Centered "1º" badge with luminance-aware contrast
    val badgeColor = if (winnerColor.luminance() > 0.55f) AppBackground else Color.White
    val textLayout = textMeasurer.measure(
        text = badgeText,
        style = TextStyle(
            color = badgeColor,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
    )
    drawText(
        textLayoutResult = textLayout,
        topLeft = Offset(
            x = center.x - textLayout.size.width / 2f,
            y = center.y - textLayout.size.height / 2f
        )
    )
}
