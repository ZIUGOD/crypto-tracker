package com.example.crypto_tracker.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Report
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatAmount
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Footnote
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import java.math.BigDecimal
import java.math.RoundingMode

/** What keeps people who never bought crypto away from it, each with a short and honest answer. */
private enum class Fear(val icon: ImageVector, @param:StringRes val question: Int, @param:StringRes val answer: Int) {
    NOT_UNDERSTANDING(Icons.Outlined.Psychology, R.string.fear_understand_title, R.string.fear_understand_text),
    LOSING_MONEY(Icons.AutoMirrored.Outlined.TrendingDown, R.string.fear_losing_title, R.string.fear_losing_text),
    SCAMS(Icons.Outlined.Report, R.string.fear_scam_title, R.string.fear_scam_text),
    WRONG_ADDRESS(Icons.AutoMirrored.Outlined.Send, R.string.fear_sending_title, R.string.fear_sending_text),
    LOSING_ACCESS(Icons.Outlined.Key, R.string.fear_access_title, R.string.fear_access_text),
    TOO_EXPENSIVE(Icons.Outlined.Payments, R.string.fear_expensive_title, R.string.fear_expensive_text)
}

/** How much bitcoin [money] is worth at [price], short enough to read, or null without a price. */
internal fun bitcoinFor(money: Double, price: Double): Double? =
    if (price <= 0.0) null
    else BigDecimal.valueOf(money).divide(BigDecimal.valueOf(price), AppConfig.Onboarding.EXAMPLE_DECIMALS, RoundingMode.HALF_UP)
        .toDouble().takeIf { it > 0.0 }

/**
 * For whoever wants to know crypto and is afraid of it: one question per fear, and the answer of the one that is open.
 * It never says what to buy, nor that buying is a good idea.
 *
 * @param bitcoin With a price of now, for an example in the user's currency. Null leaves the example out.
 */
@Composable
fun StartHereScreen(bitcoin: CryptoCoin?, onDone: () -> Unit) {
    var openFear by rememberSaveable { mutableStateOf<Fear?>(null) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = AppConfig.Design.MAX_CONTENT_WIDTH_DP.dp)
                    .fillMaxSize()
                    .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
            ) {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp)) {
                    Column(
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.start_here_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = stringResource(R.string.start_here_intro),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CardGroup {
                        Fear.entries.forEachIndexed { index, fear ->
                            FearCard(
                                fear = fear,
                                isOpen = fear == openFear,
                                example = if (fear == Fear.TOO_EXPENSIVE) bitcoinExample(bitcoin) else null,
                                shape = groupedShape(index, Fear.entries.size),
                                onToggle = { openFear = fear.takeIf { it != openFear } }
                            )
                        }
                    }
                    Footnote(stringResource(R.string.start_here_note))
                }
                Button(
                    onClick = onDone,
                    modifier = Modifier.padding(bottom = 16.dp).fillMaxWidth().heightIn(min = 56.dp)
                ) { Text(stringResource(R.string.welcome_close)) }
            }
        }
    }
}

@Composable
private fun bitcoinExample(bitcoin: CryptoCoin?): String? {
    val locale = appLocale()
    val money = AppConfig.Onboarding.EXAMPLE_MONEY
    val amount = bitcoin?.let { bitcoinFor(money, it.currentPrice) } ?: return null
    return stringResource(R.string.fear_expensive_example, formatSmartPrice(money, bitcoin.currency, locale), formatAmount(amount, locale))
}

@Composable
private fun FearCard(fear: Fear, isOpen: Boolean, example: String?, shape: Shape, onToggle: () -> Unit) {
    val state = stringResource(if (isOpen) R.string.start_here_open else R.string.start_here_closed)
    val arrowRotation by animateFloatAsState(if (isOpen) 180f else 0f, label = "arrowRotation")
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = fear.icon,
            title = stringResource(fear.question),
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = state },
            trailing = {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(arrowRotation)
                )
            }
        )
        AnimatedVisibility(visible = isOpen) {
            SelectionContainer {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(fear.answer),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (example != null) {
                        Text(
                            text = example,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
