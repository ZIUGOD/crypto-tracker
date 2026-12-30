package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.effects.LocalSeason
import com.example.crypto_tracker.ui.effects.rememberEffectClock
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/** The name of the app, with its logo for the "C" and, in a season, an ornament on it. It takes no tap: an ad may be right above. */
@Composable
internal fun AppTitle(modifier: Modifier = Modifier) {
    val name = stringResource(R.string.app_name)
    val logo = painterResource(R.drawable.logo)
    val ornament = LocalSeason.current?.let { painterResource(it.ornament) }
    val clock = if (ornament != null) rememberEffectClock() else null
    // The logo grows with the text of the phone, as the letter it is.
    val unit = with(LocalDensity.current) { AppConfig.Design.TITLE_LOGO_SP.sp.toDp() } / LETTER_HEIGHT
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The ornament rises over the logo, and its room is kept all year, so nothing moves when it comes.
            .padding(start = 8.dp, end = 4.dp, top = unit * ORNAMENT_RISE)
            .clearAndSetSemantics {
                contentDescription = name
                heading()
            }
    ) {
        Spacer(
            modifier = Modifier
                .alignBy { (it.measuredHeight * (STROKE_HEIGHT + LETTER_HEIGHT) / LOGO_HEIGHT).roundToInt() }
                .size(width = unit * LOGO_WIDTH, height = unit * LOGO_HEIGHT)
                // A layer of its own: the ornament moves without drawing the rest of the screen again.
                .graphicsLayer {}
                .drawBehind {
                    with(logo) { draw(size) }
                    val scale = size.width / LOGO_WIDTH
                    if (ornament != null) translate(-LOGO_LEFT * scale, -(LOGO_TOP + ORNAMENT_ROOM) * scale) {
                        // Read only here, so each step of the clock draws the logo again and nothing else.
                        rotate(swayAt(clock?.floatValue ?: 0f), Offset(ORNAMENT_FOOT_X * scale, ORNAMENT_FOOT_Y * scale)) {
                            with(ornament) { draw(Size(ORNAMENT_SIDE * scale, ORNAMENT_SIDE * scale)) }
                        }
                    }
                }
        )
        Text(
            text = name.drop(1),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 3.dp).alignBy(FirstBaseline)
        )
    }
}

/**
 * How far the ornament leans after [seconds], in degrees: it rocks slowly all the time and gives a little shake now and
 * then. Upright without animations, when the clock stays below zero.
 */
internal fun swayAt(seconds: Float): Float {
    if (seconds <= 0f) return 0f
    val sinceShake = seconds % AppConfig.Effects.ORNAMENT_SHAKE_SECONDS
    val shake = AppConfig.Effects.ORNAMENT_SHAKE_DEGREES * exp(-3f * sinceShake) * sin(16f * sinceShake)
    return AppConfig.Effects.ORNAMENT_SWAY_DEGREES * sin(1.7f * seconds) + shake
}

// Measures of the drawings (logo.xml and logo_*.xml), in their own units.
private const val LOGO_WIDTH = 1014f
private const val LOGO_HEIGHT = 1289f

/** The strokes over the letter, and the letter itself, which stands on the line of the text. */
private const val STROKE_HEIGHT = 168f
private const val LETTER_HEIGHT = 954f

/** Where the logo is in the drawing of an ornament, which has [ORNAMENT_ROOM] more above. */
private const val LOGO_LEFT = 459f
private const val LOGO_TOP = 321f
private const val ORNAMENT_ROOM = 250f
private const val ORNAMENT_SIDE = 1932f

/** Where it sits on the logo, and what it rocks on. */
private const val ORNAMENT_FOOT_X = 966f
private const val ORNAMENT_FOOT_Y = 720f

/** How far the tallest ornament goes over the logo. */
private const val ORNAMENT_RISE = 571f
