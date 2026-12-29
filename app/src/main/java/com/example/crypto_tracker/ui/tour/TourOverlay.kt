package com.example.crypto_tracker.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.SwitchCard
import com.example.crypto_tracker.ui.simple.SimpleModeState

/**
 * Darkens the app but for what [step] points at, and explains it on a card beside that. A tap on the lit part goes on,
 * like the button; Back leaves the tour.
 *
 * @param onNext Goes to the next step, or ends the tour after the last one.
 * @param onStartHere Ends the tour on the "Start here" screen.
 * @param simpleMode Offered on the last step.
 */
@Composable
fun TourOverlay(
    step: TourStep,
    targets: TourTargets,
    simpleMode: SimpleModeState,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onStartHere: () -> Unit
) {
    BackHandler(onBack = onSkip)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val margin = with(LocalDensity.current) { AppConfig.Onboarding.TOUR_HOLE_MARGIN_DP.dp.toPx() }
    var size by remember { mutableStateOf(Size.Zero) }
    // Never past the edges of the window, where its outline would be cut.
    val hole = targets.bounds[step]?.translate(-origin.x, -origin.y)?.inflate(margin)
        ?.intersect(Rect(Offset.Zero, size).deflate(margin / 2))?.takeIf { !it.isEmpty }
    val shownHole by rememberUpdatedState(hole)
    val next by rememberUpdatedState(onNext)
    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = AppConfig.Onboarding.TOUR_SCRIM_ALPHA)
    val ring = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                origin = it.positionInWindow()
                size = it.size.toSize()
            }
            // Takes every touch, so nothing behind it is opened by accident.
            .pointerInput(Unit) { detectTapGestures { if (shownHole?.contains(it) == true) next() } }
            .drawBehind {
                val corner = CornerRadius(AppConfig.Design.GROUP_CORNER_DP.dp.toPx())
                val path = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, this@drawBehind.size))
                    if (hole != null) addRoundRect(RoundRect(hole, corner))
                }
                drawPath(path, scrim)
                if (hole != null) drawRoundRect(ring, hole.topLeft, hole.size, corner, Stroke(2.dp.toPx()))
            }
    ) {
        val height = constraints.maxHeight.toFloat()
        val isBelow = hole != null && hasMoreRoomBelow(hole.top, hole.bottom, height)
        // Keeps the card out of the lit part, on the side with more room.
        val beside = with(LocalDensity.current) {
            when {
                hole == null -> Modifier
                isBelow -> Modifier.padding(top = hole.bottom.coerceIn(0f, height).toDp())
                else -> Modifier.padding(bottom = (height - hole.top).coerceIn(0f, height).toDp())
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().then(beside).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
            contentAlignment = when {
                hole == null -> Alignment.Center
                isBelow -> Alignment.TopCenter
                else -> Alignment.BottomCenter
            }
        ) { StepCard(step, simpleMode, onNext, onSkip, onStartHere) }
    }
}

/** Whether there is more room under something from [top] to [bottom] than over it, in a window of [height]. */
internal fun hasMoreRoomBelow(top: Float, bottom: Float, height: Float): Boolean = height - bottom >= top

@Composable
private fun StepCard(step: TourStep, simpleMode: SimpleModeState, onNext: () -> Unit, onSkip: () -> Unit, onStartHere: () -> Unit) {
    Surface(
        modifier = Modifier.widthIn(max = AppConfig.Onboarding.TOUR_CARD_MAX_WIDTH_DP.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)) {
            Column(
                // Only the text scrolls: the buttons stay in view with large fonts and in landscape.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.tour_progress, step.ordinal + 1, TourStep.entries.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(step.title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(step.text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (step.next == null) {
                    SwitchCard(
                        icon = Icons.Outlined.Spa,
                        title = stringResource(R.string.simple_mode_title),
                        description = stringResource(R.string.simple_mode_description),
                        checked = simpleMode.isOn,
                        onCheckedChange = { simpleMode.isOn = it }
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                if (step.next != null) {
                    TextButton(onClick = onSkip) { Text(stringResource(R.string.tour_skip)) }
                    Button(onClick = onNext) { Text(stringResource(R.string.tour_next)) }
                } else {
                    TextButton(onClick = onNext) { Text(stringResource(R.string.tour_end)) }
                    Button(onClick = onStartHere) { Text(stringResource(R.string.tour_open_start_here)) }
                }
            }
        }
    }
}
