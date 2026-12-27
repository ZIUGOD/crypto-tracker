package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.repository.FearGreed
import com.example.crypto_tracker.data.repository.FearGreedRepository
import com.example.crypto_tracker.data.repository.Mood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Apart from the prices: without the index the line is just not there. */
class FearGreedViewModel(private val repository: FearGreedRepository) : ViewModel() {
    private val _index = MutableStateFlow(if (AppConfig.FearGreed.SHOW) repository.saved() else null)
    val index = _index.asStateFlow()

    /** Call when the screen is shown; asks the source only when it should have a new value. */
    fun refresh() {
        if (AppConfig.FearGreed.SHOW) viewModelScope.launch { _index.value = repository.current() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { FearGreedViewModel(FearGreedRepository(checkNotNull(this[APPLICATION_KEY]))) }
        }
    }
}

/** "Fear & Greed 16 · Extreme fear", with its source beside it, as the source asks. */
@Composable
internal fun FearGreedLine(index: FearGreed, modifier: Modifier = Modifier) {
    val mood = stringResource(
        when (index.mood) {
            Mood.EXTREME_FEAR -> R.string.fear_greed_extreme_fear
            Mood.FEAR -> R.string.fear_greed_fear
            Mood.NEUTRAL -> R.string.fear_greed_neutral
            Mood.GREED -> R.string.fear_greed_greed
            Mood.EXTREME_GREED -> R.string.fear_greed_extreme_greed
        }
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.fear_greed_line, index.value, mood),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).alignByBaseline()
        )
        Text(
            text = AppConfig.FearGreed.SOURCE_NAME,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline()
        )
    }
}
