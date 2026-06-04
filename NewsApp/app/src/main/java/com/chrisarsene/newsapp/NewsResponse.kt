package com.chrisarsene.newsapp

import com.google.gson.annotations.SerializedName

data class NewsResponse(
    val status: String,
    val totalResults: Int,
    val articles: List<RawArticle>
)

data class RawArticle(
    val title: String?,
    val description: String?,
    val url: String?,
    val urlToImage: String?,
    val publishedAt: String?,
    val source: RawSource?
)

data class RawSource(
    val name: String?
)
