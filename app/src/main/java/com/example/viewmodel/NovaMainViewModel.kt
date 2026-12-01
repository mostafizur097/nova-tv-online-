package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AppErrorType
import com.example.model.AppLanguage
import com.example.model.Channel
import com.example.model.HomeSection
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.repository.ChannelRepository
import com.example.repository.ChannelSourceManager
import com.example.repository.PreferencesRepository
import com.example.repository.PublicStreamCatalog
import com.example.utils.ChannelFilterEngine
import com.example.utils.ChannelSearchQuery
import com.example.utils.M3uPlaylistParser
import com.example.utils.NetworkMonitor
import com.example.utils.PlaylistParseResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PlaylistImportState {
    data object Idle : PlaylistImportState
    data object Validating : PlaylistImportState
    data class Success(val count: Int, val rejectedCount: Int) : PlaylistImportState
    data class Error(val type: AppErrorType, val message: String) : PlaylistImportState
}

class NovaMainViewModel(
    private val channelRepository: ChannelRepository,
    private val preferencesRepository: PreferencesRepository,
    private val sourceManager: ChannelSourceManager,
    private val networkMonitor: NetworkMonitor,
    private val currentUserId: String?
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _localFavoriteIds = MutableStateFlow(preferencesRepository.getLocalFavoriteIds())
    private val _localHistoryIds = MutableStateFlow(preferencesRepository.getLocalHistoryIds())
    private val _localImportedChannels = MutableStateFlow(preferencesRepository.getLocalImportedChannels())

    private val _themeMode = MutableStateFlow(preferencesRepository.getThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _language = MutableStateFlow(preferencesRepository.getLanguage())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _autoPlay = MutableStateFlow(preferencesRepository.isAutoPlayEnabled())
    val autoPlay: StateFlow<Boolean> = _autoPlay.asStateFlow()

    private val _preferHttpsOnly = MutableStateFlow(preferencesRepository.isHttpsOnlyEnabled())
    val preferHttpsOnly: StateFlow<Boolean> = _preferHttpsOnly.asStateFlow()

    private val _recentSearches = MutableStateFlow(preferencesRepository.getRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _searchQuery = MutableStateFlow(ChannelSearchQuery())
    val searchQuery: StateFlow<ChannelSearchQuery> = _searchQuery.asStateFlow()

    private val _importState = MutableStateFlow<PlaylistImportState>(PlaylistImportState.Idle)
    val importState: StateFlow<PlaylistImportState> = _importState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val remoteChannelsFlow = channelRepository.observeRemoteChannels(currentUserId)
    private val remoteImportedFlow = channelRepository.observeImportedChannels(currentUserId)
        .catch { error ->
            unwrapFirestoreOrThrow(error)
            emit(emptyList())
        }
    private val remoteFavoritesFlow = channelRepository.observeFavorites(currentUserId)
        .catch { error ->
            unwrapFirestoreOrThrow(error)
            emit(emptyList())
        }
    private val remoteHistoryFlow = channelRepository.observeHistory(currentUserId)
        .catch { error ->
            unwrapFirestoreOrThrow(error)
            emit(emptyList())
        }

    val allChannels: StateFlow<List<Channel>> = combine(
        remoteChannelsFlow,
        remoteImportedFlow,
        _localImportedChannels
    ) { remote, remoteImported, localImported ->
        val merged = linkedMapOf<String, Channel>()
        PublicStreamCatalog.verifiedPublicChannels.forEach { merged[it.id] = it }
        remote.filter { it.active }.forEach { merged[it.id] = it }
        val importedSource = if (!currentUserId.isNullOrBlank() && remoteImported.isNotEmpty()) {
            remoteImported
        } else {
            localImported
        }
        importedSource.forEach { merged[it.id] = it }
        merged.values.toList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PublicStreamCatalog.verifiedPublicChannels + _localImportedChannels.value
    )

    val favoriteIds: StateFlow<Set<String>> = combine(
        remoteFavoritesFlow,
        _localFavoriteIds
    ) { remoteFavs, localFavs ->
        if (!currentUserId.isNullOrBlank()) {
            remoteFavs.map { it.channelId.ifBlank { it.id } }.toSet()
        } else {
            localFavs
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = _localFavoriteIds.value
    )

    val favoriteChannels: StateFlow<List<Channel>> = combine(
        allChannels,
        remoteFavoritesFlow,
        favoriteIds
    ) { channels, remoteFavs, favIds ->
        val channelById = channels.associateBy { it.id }
        val fromCatalog = favIds.mapNotNull { channelById[it] }
        if (!currentUserId.isNullOrBlank()) {
            val missingFromCatalog = remoteFavs
                .filter { rec -> rec.channelId !in channelById }
                .map { it.toChannel() }
            fromCatalog + missingFromCatalog
        } else {
            fromCatalog
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val historyChannels: StateFlow<List<Channel>> = combine(
        allChannels,
        remoteHistoryFlow,
        _localHistoryIds
    ) { channels, remoteHistory, localHistoryIds ->
        val channelById = channels.associateBy { it.id }
        if (!currentUserId.isNullOrBlank() && remoteHistory.isNotEmpty()) {
            remoteHistory.map { rec -> channelById[rec.channelId] ?: rec.toChannel() }
        } else {
            localHistoryIds.mapNotNull { channelById[it] }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val dashboardSectionsState: StateFlow<UiState<List<HomeSection>>> = combine(
        allChannels,
        historyChannels,
        favoriteChannels
    ) { channels, history, favorites ->
        if (channels.isEmpty()) {
            UiState.Error(AppErrorType.EMPTY_DIRECTORY, "No active channels available")
        } else {
            UiState.Success(
                ChannelFilterEngine.buildDashboardSections(
                    allChannels = channels,
                    historyChannels = history,
                    favoriteChannels = favorites
                )
            )
        }
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(AppErrorType.FIREBASE_FAILED, (firestoreError ?: error).localizedMessage ?: "Sync error"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    val filteredSearchResults: StateFlow<List<Channel>> = combine(
        allChannels,
        favoriteIds,
        _searchQuery
    ) { channels, favs, query ->
        ChannelFilterEngine.filterChannels(channels, favs, query)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PublicStreamCatalog.verifiedPublicChannels
    )

    init {
        if (!currentUserId.isNullOrBlank()) {
            viewModelScope.launch {
                channelRepository.observePreferences(currentUserId).collect { remotePrefs ->
                    if (remotePrefs != null) {
                        val mode = ThemeMode.safeParse(remotePrefs.themeMode)
                        val lang = AppLanguage.fromCode(remotePrefs.languageCode)
                        _themeMode.value = mode
                        _language.value = lang
                        _autoPlay.value = remotePrefs.autoPlay
                        _preferHttpsOnly.value = remotePrefs.preferHttpsOnly
                        preferencesRepository.setThemeMode(mode)
                        preferencesRepository.setLanguage(lang)
                        preferencesRepository.setAutoPlayEnabled(remotePrefs.autoPlay)
                        preferencesRepository.setHttpsOnlyEnabled(remotePrefs.preferHttpsOnly)
                    }
                }
            }
        }
    }

    fun syncUserProfile(displayName: String, photoUrl: String?) {
        if (currentUserId.isNullOrBlank()) return
        viewModelScope.launch {
            channelRepository.ensureUserProfile(displayName, photoUrl)
        }
    }

    fun toggleFavorite(channel: Channel) {
        val currentlyFav = channel.id in favoriteIds.value
        viewModelScope.launch {
            if (currentUserId.isNullOrBlank()) {
                _localFavoriteIds.value = preferencesRepository.toggleLocalFavorite(channel.id)
            } else {
                val res = channelRepository.setFavorite(channel, !currentlyFav)
                if (res.isFailure) {
                    _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update favorite"
                }
            }
        }
    }

    fun recordWatched(channel: Channel) {
        viewModelScope.launch {
            _localHistoryIds.value = preferencesRepository.recordLocalHistory(channel.id)
            if (!currentUserId.isNullOrBlank()) {
                channelRepository.recordWatchHistory(channel)
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            _localHistoryIds.value = emptyList()
            val res = channelRepository.clearHistory()
            if (res.isFailure) {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to clear history"
            }
        }
    }

    fun updateSearchText(text: String) {
        _searchQuery.update { it.copy(text = text) }
    }

    fun commitSearchToRecent(text: String) {
        if (text.isNotBlank()) {
            preferencesRepository.addRecentSearch(text)
            _recentSearches.value = preferencesRepository.getRecentSearches()
        }
    }

    fun clearRecentSearches() {
        preferencesRepository.clearRecentSearches()
        _recentSearches.value = emptyList()
    }

    fun setSearchFilters(
        country: String? = _searchQuery.value.country,
        language: String? = _searchQuery.value.language,
        category: String? = _searchQuery.value.category,
        favoritesOnly: Boolean = _searchQuery.value.favoritesOnly,
        sortAlphabetically: Boolean = _searchQuery.value.sortAlphabetically
    ) {
        _searchQuery.update {
            it.copy(
                country = country,
                language = language,
                category = category,
                favoritesOnly = favoritesOnly,
                sortAlphabetically = sortAlphabetically
            )
        }
    }

    fun clearSearchFilters() {
        _searchQuery.value = ChannelSearchQuery()
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        persistPreferences()
    }

    fun setLanguage(language: AppLanguage) {
        _language.value = language
        persistPreferences()
    }

    fun setAutoPlay(enabled: Boolean) {
        _autoPlay.value = enabled
        persistPreferences()
    }

    fun setPreferHttpsOnly(enabled: Boolean) {
        _preferHttpsOnly.value = enabled
        persistPreferences()
    }

    private fun persistPreferences() {
        viewModelScope.launch {
            channelRepository.savePreferences(
                themeMode = _themeMode.value,
                language = _language.value,
                autoPlay = _autoPlay.value,
                preferHttpsOnly = _preferHttpsOnly.value
            )
        }
    }

    fun importPlaylistFromUrl(url: String, allowHttpException: Boolean) {
        viewModelScope.launch {
            _importState.value = PlaylistImportState.Validating
            val result = sourceManager.importFromUrl(url, allowHttpException)
            handleImportResult(result)
        }
    }

    fun importPlaylistFromUri(uri: Uri, allowHttpException: Boolean) {
        viewModelScope.launch {
            _importState.value = PlaylistImportState.Validating
            val result = sourceManager.importFromUri(uri, allowHttpException)
            handleImportResult(result)
        }
    }

    fun importPlaylistFromText(rawText: String, allowHttpException: Boolean) {
        viewModelScope.launch {
            _importState.value = PlaylistImportState.Validating
            val result = M3uPlaylistParser.parse(
                rawContent = rawText,
                sourceName = "Pasted M3U Playlist",
                allowHttpException = allowHttpException
            )
            handleImportResult(result)
        }
    }

    private suspend fun handleImportResult(result: PlaylistParseResult) {
        if (!result.isSuccess) {
            _importState.value = PlaylistImportState.Error(
                type = AppErrorType.INVALID_PLAYLIST,
                message = result.errorMessage ?: "Invalid playlist"
            )
            return
        }
        val res = channelRepository.saveImportedChannels(result.channels)
        _localImportedChannels.value = preferencesRepository.getLocalImportedChannels()
        if (res.isSuccess) {
            _importState.value = PlaylistImportState.Success(
                count = result.channels.size,
                rejectedCount = result.rejectedCount
            )
        } else {
            _importState.value = PlaylistImportState.Error(
                type = AppErrorType.FIREBASE_FAILED,
                message = res.exceptionOrNull()?.localizedMessage ?: "Failed to save channels"
            )
        }
    }

    fun clearImportedChannels() {
        viewModelScope.launch {
            channelRepository.clearImportedChannels()
            _localImportedChannels.value = emptyList()
        }
    }

    fun resetImportState() {
        _importState.value = PlaylistImportState.Idle
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun unwrapFirestoreOrThrow(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error", firestoreError ?: error)
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.release()
    }

    companion object {
        private const val TAG = "NovaMainVM"
    }
}
