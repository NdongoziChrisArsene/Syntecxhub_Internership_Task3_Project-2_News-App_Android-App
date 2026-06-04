package com.chrisarsene.newsapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var viewModel: NewsViewModel
    private lateinit var adapter: NewsAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var errorCard: CardView
    private lateinit var tvError: TextView
    private lateinit var chipGroup: ChipGroup
    private lateinit var btnRetry: Button

    private val categories = listOf("general", "business", "technology", "sports", "health", "science", "entertainment")

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { exportArticles(it) } }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { importArticles(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        recyclerView = findViewById(R.id.recyclerView)
        progressBar = findViewById(R.id.progressBar)
        errorCard = findViewById(R.id.errorCard)
        tvError = findViewById(R.id.tvError)
        chipGroup = findViewById(R.id.chipGroup)
        btnRetry = findViewById(R.id.btnRetry)

        setupChips()
        setupAdapter()
        setupViewModel()

        btnRetry.setOnClickListener { viewModel.refresh() }
    }

    private fun setupChips() {
        categories.forEach { cat ->
            val chip = Chip(this).apply {
                text = cat.replaceFirstChar { it.uppercase() }
                isCheckable = true
                isChecked = cat == "general"
                setChipBackgroundColorResource(R.color.chip_selector)
                setTextColor(ContextCompat.getColorStateList(this@MainActivity, R.color.chip_text_selector))
                chipStrokeWidth = 1f
                setChipStrokeColorResource(R.color.colorPrimary)
            }
            chip.setOnClickListener {
                chipGroup.clearCheck()
                chip.isChecked = true
                viewModel.loadCategory(cat)
            }
            chipGroup.addView(chip)
        }
    }

    private fun setupAdapter() {
        adapter = NewsAdapter { article ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.url))
            startActivity(intent)
        }

        val layoutManager = LinearLayoutManager(this)
        recyclerView.layoutManager = layoutManager
        recyclerView.adapter = adapter
        recyclerView.setHasFixedSize(false)

        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val total = layoutManager.itemCount
                val lastVisible = layoutManager.findLastVisibleItemPosition()
                if (lastVisible >= total - 4) {
                    viewModel.loadNextPage()
                }
            }
        })
    }

    private fun setupViewModel() {
        val repo = NewsRepository(this)
        val factory = NewsViewModelFactory(repo)
        viewModel = ViewModelProvider(this, factory)[NewsViewModel::class.java]

        lifecycleScope.launch {
            viewModel.state.collectLatest { state ->
                when (state) {
                    is NewsUiState.Loading -> {
                        progressBar.isVisible = true
                        errorCard.isVisible = false
                        recyclerView.isVisible = false
                        adapter.setFooterLoading(false)
                    }
                    is NewsUiState.Appending -> {
                        adapter.setFooterLoading(true)
                    }
                    is NewsUiState.Success -> {
                        progressBar.isVisible = false
                        errorCard.isVisible = false
                        recyclerView.isVisible = true
                        adapter.setFooterLoading(false)
                        adapter.submitList(state.articles.toList())
                    }
                    is NewsUiState.Error -> {
                        progressBar.isVisible = false
                        adapter.setFooterLoading(false)
                        if (state.cached.isEmpty()) {
                            errorCard.isVisible = true
                            recyclerView.isVisible = false
                            tvError.text = state.message
                        } else {
                            errorCard.isVisible = false
                            recyclerView.isVisible = true
                            adapter.submitList(state.cached)
                            Toast.makeText(this@MainActivity, "Showing cached news", Toast.LENGTH_SHORT).show()
                        }
                    }
                    is NewsUiState.Idle -> Unit
                }
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        val searchItem = menu.findItem(R.id.action_search)
        val searchView = searchItem.actionView as SearchView
        searchView.queryHint = "Search articles…"
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(q: String?): Boolean {
                viewModel.search(q ?: "")
                searchView.clearFocus()
                return true
            }
            override fun onQueryTextChange(q: String?): Boolean {
                if (q.isNullOrBlank()) viewModel.loadCategory(viewModel.currentCategory)
                return true
            }
        })
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_export -> {
                exportLauncher.launch("news_export.json")
                true
            }
            R.id.action_import -> {
                importLauncher.launch(arrayOf("application/json"))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun exportArticles(uri: Uri) {
        lifecycleScope.launch {
            try {
                val articles = viewModel.getAllCached()
                val array = JSONArray()
                articles.forEach { a ->
                    val obj = JSONObject()
                    obj.put("title", a.title)
                    obj.put("description", a.description ?: "")
                    obj.put("url", a.url)
                    obj.put("urlToImage", a.urlToImage ?: "")
                    obj.put("publishedAt", a.publishedAt)
                    obj.put("sourceName", a.sourceName)
                    obj.put("category", a.category)
                    array.put(obj)
                }
                contentResolver.openOutputStream(uri)?.use {
                    it.write(array.toString(2).toByteArray())
                }
                Toast.makeText(this@MainActivity, "${articles.size} articles exported", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun importArticles(uri: Uri) {
        lifecycleScope.launch {
            try {
                val text = contentResolver.openInputStream(uri)?.use {
                    BufferedReader(InputStreamReader(it)).readText()
                } ?: return@launch

                val array = JSONArray(text)
                val imported = mutableListOf<Article>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    imported.add(
                        Article(
                            title = obj.optString("title"),
                            description = obj.optString("description"),
                            url = obj.optString("url"),
                            urlToImage = obj.optString("urlToImage").takeIf { it.isNotBlank() },
                            publishedAt = obj.optString("publishedAt"),
                            sourceName = obj.optString("sourceName"),
                            category = obj.optString("category", "general")
                        )
                    )
                }
                adapter.submitList(imported)
                recyclerView.isVisible = true
                errorCard.isVisible = false
                progressBar.isVisible = false
                Toast.makeText(this@MainActivity, "${imported.size} articles imported", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Import failed: invalid file", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
