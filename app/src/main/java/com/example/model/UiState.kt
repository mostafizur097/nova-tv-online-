package com.example.model

enum class AppErrorType {
    NO_INTERNET,
    STREAM_UNAVAILABLE,
    UNSUPPORTED_FORMAT,
    PLAYBACK_FAILED,
    LOADING_CHANNEL,
    EMPTY_DIRECTORY,
    FIREBASE_FAILED,
    INVALID_PLAYLIST,
    UNAUTHORIZED_STREAM,
    NO_SEARCH_RESULTS
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(
        val type: AppErrorType,
        val message: String
    ) : UiState<Nothing>
}
