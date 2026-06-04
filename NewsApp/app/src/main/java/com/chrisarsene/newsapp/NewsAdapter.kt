package com.chrisarsene.newsapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions

class NewsAdapter(
    private val onClick: (Article) -> Unit
) : ListAdapter<Article, RecyclerView.ViewHolder>(ArticleDiff()) {

    private var showFooterSpinner = false

    companion object {
        private const val TYPE_ARTICLE = 0
        private const val TYPE_FOOTER = 1
    }

    inner class ArticleViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvSource: TextView = view.findViewById(R.id.tvSource)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
        val tvDesc: TextView = view.findViewById(R.id.tvDesc)
        val ivThumbnail: ImageView = view.findViewById(R.id.ivThumbnail)
    }

    inner class FooterViewHolder(view: View) : RecyclerView.ViewHolder(view)

    override fun getItemViewType(position: Int): Int {
        return if (position == itemCount - 1 && showFooterSpinner) TYPE_FOOTER else TYPE_ARTICLE
    }

    override fun getItemCount(): Int {
        return super.getItemCount() + if (showFooterSpinner) 1 else 0
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_ARTICLE) {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_article, parent, false)
            ArticleViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_footer, parent, false)
            FooterViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is ArticleViewHolder) {
            val article = getItem(position)
            holder.tvTitle.text = article.title
            holder.tvDesc.text = article.description ?: ""
            holder.tvSource.text = article.sourceName
            holder.tvDate.text = formatDate(article.publishedAt)

            if (!article.urlToImage.isNullOrBlank()) {
                holder.ivThumbnail.visibility = View.VISIBLE
                Glide.with(holder.itemView.context)
                    .load(article.urlToImage)
                    .transition(DrawableTransitionOptions.withCrossFade())
                    .placeholder(R.drawable.bg_image_placeholder)
                    .error(R.drawable.bg_image_placeholder)
                    .into(holder.ivThumbnail)
            } else {
                holder.ivThumbnail.visibility = View.GONE
            }

            holder.itemView.setOnClickListener { onClick(article) }
        }
    }

    fun setFooterLoading(show: Boolean) {
        if (showFooterSpinner == show) return
        showFooterSpinner = show
        notifyDataSetChanged()
    }

    private fun formatDate(raw: String): String {
        return try {
            val input = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.getDefault())
            val output = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault())
            output.format(input.parse(raw) ?: return raw)
        } catch (e: Exception) {
            raw.take(10)
        }
    }

    class ArticleDiff : DiffUtil.ItemCallback<Article>() {
        override fun areItemsTheSame(a: Article, b: Article) = a.url == b.url
        override fun areContentsTheSame(a: Article, b: Article) = a == b
    }
}
