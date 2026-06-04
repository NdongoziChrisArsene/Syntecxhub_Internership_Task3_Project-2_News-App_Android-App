package com.chrisarsene.newsapp

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ArticleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(articles: List<Article>)

    @Query("SELECT * FROM articles WHERE category = :category ORDER BY localId DESC")
    suspend fun getByCategory(category: String): List<Article>

    @Query("DELETE FROM articles WHERE category = :category")
    suspend fun clearCategory(category: String)

    @Query("SELECT * FROM articles ORDER BY localId DESC")
    suspend fun getAll(): List<Article>
}
