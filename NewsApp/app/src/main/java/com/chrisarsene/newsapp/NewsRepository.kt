package com.chrisarsene.newsapp

import android.content.Context

class NewsRepository(context: Context) {

    private val dao = NewsDatabase.getInstance(context).articleDao()
    private val apiKey = BuildConfig.NEWS_API_KEY

    suspend fun fetchHeadlines(category: String, page: Int): Result<List<Article>> {
        return try {
            val response = RetrofitClient.api.getTopHeadlines(category, page, apiKey = apiKey)
            val articles = response.articles
                .filter { it.title != null && it.url != null }
                .map {
                    Article(
                        title = it.title ?: "",
                        description = it.description,
                        url = it.url ?: "",
                        urlToImage = it.urlToImage,
                        publishedAt = it.publishedAt ?: "",
                        sourceName = it.source?.name ?: "",
                        category = category
                    )
                }
            if (page == 1) {
                dao.clearCategory(category)
                dao.insertAll(articles)
            } else {
                dao.insertAll(articles)
            }
            Result.success(articles)
        } catch (e: Exception) {
            if (page == 1) {
                val cached = dao.getByCategory(category)
                if (cached.isNotEmpty()) Result.success(cached)
                else Result.failure(Exception("No internet and no cached articles"))
            } else {
                Result.failure(Exception("Failed to load more"))
            }
        }
    }

    suspend fun search(query: String, page: Int): Result<List<Article>> {
        return try {
            val response = RetrofitClient.api.searchArticles(query, page, apiKey = apiKey)
            val articles = response.articles
                .filter { it.title != null && it.url != null }
                .map {
                    Article(
                        title = it.title ?: "",
                        description = it.description,
                        url = it.url ?: "",
                        urlToImage = it.urlToImage,
                        publishedAt = it.publishedAt ?: "",
                        sourceName = it.source?.name ?: "",
                        category = "search"
                    )
                }
            Result.success(articles)
        } catch (e: Exception) {
            Result.failure(Exception("Search failed: ${e.message}"))
        }
    }

    suspend fun getAllCached() = dao.getAll()
}
