package com.example.crypto_tracker.ui.news

import androidx.compose.foundation.ScrollState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedNews
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.cache.NewsCachePreferences
import com.example.crypto_tracker.data.model.NewsArticle
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.data.preferences.LanguagePreferences
import com.example.crypto_tracker.data.repository.INewsRepository
import com.example.crypto_tracker.data.repository.NewsRepository
import com.example.crypto_tracker.ui.home.HomeError
import com.example.crypto_tracker.ui.home.toHomeError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the list of one topic shows. */
sealed interface NewsContent {
    data object Loading : NewsContent

    /** Same reasons and wording as the market list: offline, or anything else. */
    data class Error(val reason: HomeError) : NewsContent

    /** [isStale]: older than the refresh interval and not (yet) replaced, e.g. while offline. */
    data class Articles(val articles: List<NewsArticle>, val savedAtMillis: Long, val isStale: Boolean) : NewsContent
}

data class NewsUiState(
    val topics: List<NewsTopic>,
    val selectedTopicId: String,
    val contents: Map<String, NewsContent> = emptyMap(),
    /** Logo address of each topic's coin, by topic id; a topic missing here gets a letter instead. */
    val topicLogos: Map<String, String> = emptyMap(),
    /** The one article open for reading, by its link. */
    val expandedUrl: String? = null,
    /** Topics being fetched right now. */
    val refreshing: Set<String> = emptySet()
) {
    val content: NewsContent get() = contents[selectedTopicId] ?: NewsContent.Loading
    val isRefreshing: Boolean get() = selectedTopicId in refreshing
}

/**
 * Owns the News tab: which topic is chosen, which article is open and the headlines of every topic opened so far.
 *
 * Saved headlines show at once. A topic is fetched only when it has none or they are older than
 * [AppConfig.News.REFRESH_INTERVAL_HOURS], and only when the user comes to the tab or picks the topic; there is
 * no polling, so the list never changes under someone who is reading. Other topics than the default are
 * fetched only when chosen.
 */
class NewsViewModel(
    private val repository: INewsRepository,
    topics: List<NewsTopic> = AppConfig.News.TOPICS,
    defaultTopicId: String = AppConfig.News.DEFAULT_TOPIC_ID,
    /** Market-list logos by coin id, as last saved; the news need no request of their own for them. */
    coinLogos: Map<String, String> = emptyMap()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NewsUiState(
            topics = topics,
            selectedTopicId = defaultTopicId,
            topicLogos = topics.mapNotNull { topic -> coinLogos[topic.coinId]?.let { topic.id to it } }.toMap()
        )
    )
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()

    /** Kept here, not in the screen, so the reading position survives a visit to another tab. */
    val scrollState = ScrollState(0)

    /** Language of what is on screen, and the requests made in it. */
    private var edition = repository.edition()
    private val fetches = mutableListOf<Job>()

    init {
        open(defaultTopicId, force = false)
    }

    /** Called each time the tab comes on screen: refreshes the chosen topic if its headlines got old. */
    fun onScreenShown() {
        dropOtherLanguage()
        open(_uiState.value.selectedTopicId, force = false)
    }

    /** This outlives a change of language, so headlines and requests of the previous one have to go. */
    private fun dropOtherLanguage() {
        val current = repository.edition()
        if (current == edition) return
        edition = current
        fetches.forEach { it.cancel() }
        fetches.clear()
        _uiState.update { it.copy(contents = emptyMap(), refreshing = emptySet(), expandedUrl = null) }
    }

    fun selectTopic(topicId: String) {
        val state = _uiState.value
        if (topicId == state.selectedTopicId || state.topics.none { it.id == topicId }) return
        _uiState.update { it.copy(selectedTopicId = topicId, expandedUrl = null) }
        open(topicId, force = false)
    }

    fun retry() = open(_uiState.value.selectedTopicId, force = true)

    /** Opens the article, closing any other; the same article again closes it. */
    fun toggleExpanded(url: String) {
        _uiState.update { it.copy(expandedUrl = if (it.expandedUrl == url) null else url) }
    }

    private fun open(topicId: String, force: Boolean) {
        val saved = repository.saved(topicId)
        val fresh = saved != null && repository.isFresh(saved)
        if (saved != null) setContent(topicId, saved.toContent(stale = !fresh))
        if (fresh && !force) return
        if (topicId in _uiState.value.refreshing) return

        if (saved == null) setContent(topicId, NewsContent.Loading)
        _uiState.update { it.copy(refreshing = it.refreshing + topicId) }
        fetches.removeAll { it.isCompleted }
        fetches += viewModelScope.launch {
            repository.fetch(topicId).fold(
                onSuccess = { setContent(topicId, it.toContent(stale = false)) },
                onFailure = { error ->
                    // Keep showing what is saved; only a topic with nothing to show gets the error screen.
                    val current = _uiState.value.contents[topicId]
                    if (current !is NewsContent.Articles) setContent(topicId, NewsContent.Error(error.toHomeError()))
                    else setContent(topicId, current.copy(isStale = true))
                }
            )
            _uiState.update { it.copy(refreshing = it.refreshing - topicId) }
        }
    }

    private fun setContent(topicId: String, content: NewsContent) {
        _uiState.update { state ->
            val stillOpen = (content as? NewsContent.Articles)?.articles?.any { it.url == state.expandedUrl } ?: true
            state.copy(
                contents = state.contents + (topicId to content),
                // A refresh that drops the article being read closes it rather than leaving a dangling state.
                expandedUrl = if (topicId == state.selectedTopicId && !stillOpen) null else state.expandedUrl
            )
        }
    }

    private fun CachedNews.toContent(stale: Boolean) = NewsContent.Articles(articles, savedAtMillis, stale)

    companion object {
        /** Production wiring. Tests construct [NewsViewModel] directly with a fake repository. */
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val logos = CoinCachePreferences(app).load()?.coins.orEmpty()
                    .mapNotNull { coin -> coin.imageUrl?.let { coin.id to it } }.toMap()
                NewsViewModel(NewsRepository(NewsCachePreferences(app), LanguagePreferences(app)::getLanguage), coinLogos = logos)
            }
        }
    }
}
