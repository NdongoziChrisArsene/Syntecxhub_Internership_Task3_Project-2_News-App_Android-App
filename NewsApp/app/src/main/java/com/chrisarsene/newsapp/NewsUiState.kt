package com.chrisarsene.newsapp

sealed class NewsUiState {
    object Idle : NewsUiState()
    object Loading : NewsUiState()
    object Appending : NewsUiState()
    data class Success(val articles: List<Article>, val hasMore: Boolean) : NewsUiState()
    data class Error(val message: String, val cached: List<Article> = emptyList()) : NewsUiState()
}
