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
import androidx.compose.ui.geometry.Size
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
import kotlin.math.roundToInt

/** The name of the app, with its logo for the "C" and, in a season, an ornament on it. It takes no tap: an ad may be right above. */
@Composable
internal fun AppTitle(modifier: Modifier = Modifier) {
    val name = stringResource(R.string.app_name)
    val logo = painterResource(R.drawable.logo)
    val ornament = LocalSeason.current?.let { painterResource(it.ornament) }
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
                .drawBehind {
                    with(logo) { draw(size) }
                    val scale = size.width / LOGO_WIDTH
                    if (ornament != null) translate(-LOGO_LEFT * scale, -(LOGO_TOP + ORNAMENT_ROOM) * scale) {
                        with(ornament) { draw(Size(ORNAMENT_SIDE * scale, ORNAMENT_SIDE * scale)) }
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

/** How far the tallest ornament goes over the logo. */
private const val ORNAMENT_RISE = 571f
