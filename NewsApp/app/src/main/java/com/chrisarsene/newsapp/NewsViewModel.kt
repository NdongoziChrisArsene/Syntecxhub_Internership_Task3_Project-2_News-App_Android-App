package com.chrisarsene.newsapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class NewsViewModel(private val repo: NewsRepository) : ViewModel() {

    private val _state = MutableStateFlow<NewsUiState>(NewsUiState.Idle)
    val state: StateFlow<NewsUiState> = _state

    private val loadedArticles = mutableListOf<Article>()
    var currentCategory = "general"
        private set
    private var currentPage = 1
    private var isLastPage = false
    private var isLoading = false

    init {
        loadCategory("general")
    }

    fun loadCategory(category: String) {
        currentCategory = category
        currentPage = 1
        isLastPage = false
        loadedArticles.clear()
        _state.value = NewsUiState.Loading
        fetchPage()
    }

    fun loadNextPage() {
        if (isLoading || isLastPage) return
        currentPage++
        _state.value = NewsUiState.Appending
        fetchPage()
    }

    fun search(query: String) {
        if (query.isBlank()) {
            loadCategory(currentCategory)
            return
        }
        loadedArticles.clear()
        currentPage = 1
        isLastPage = false
        _state.value = NewsUiState.Loading
        viewModelScope.launch {
            isLoading = true
            val result = repo.search(query, currentPage)
            isLoading = false
            result.fold(
                onSuccess = { articles ->
                    loadedArticles.addAll(articles)
                    isLastPage = articles.size < 20
                    _state.value = NewsUiState.Success(loadedArticles.toList(), !isLastPage)
                },
                onFailure = {
                    _state.value = NewsUiState.Error(it.message ?: "Search failed")
                }
            )
        }
    }

    fun refresh() = loadCategory(currentCategory)

    private fun fetchPage() {
        viewModelScope.launch {
            isLoading = true
            val result = repo.fetchHeadlines(currentCategory, currentPage)
            isLoading = false
            result.fold(
                onSuccess = { articles ->
                    loadedArticles.addAll(articles)
                    isLastPage = articles.size < 20
                    _state.value = NewsUiState.Success(loadedArticles.toList(), !isLastPage)
                },
                onFailure = { error ->
                    if (currentPage == 1) {
                        _state.value = NewsUiState.Error(error.message ?: "Failed to load news")
                    } else {
                        currentPage--
                        _state.value = NewsUiState.Success(loadedArticles.toList(), true)
                    }
                }
            )
        }
    }

    suspend fun getAllCached() = repo.getAllCached()
}
