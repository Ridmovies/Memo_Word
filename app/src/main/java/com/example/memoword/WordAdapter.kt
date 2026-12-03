package com.example.memoword

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class WordAdapter(
    private val onSpeak: (WordItem) -> Unit,
    private val onDelete: (Int) -> Unit
) : RecyclerView.Adapter<WordAdapter.WordViewHolder>() {

    private var items: List<WordItem> = emptyList()

    fun submitList(newItems: List<WordItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    class WordViewHolder(
        val container: LinearLayout,
        val wordText: TextView,
        val speakBtn: Button,
        val deleteBtn: Button
    ) : RecyclerView.ViewHolder(container)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WordViewHolder {
        val context = parent.context
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 10, 0, 10)
        }

        val wordText = TextView(context).apply {
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val speakBtn = Button(context).apply { text = "🔊" }
        val deleteBtn = Button(context).apply { text = "🗑" }

        row.addView(wordText)
        row.addView(speakBtn)
        row.addView(deleteBtn)

        val divider = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
            setBackgroundColor(Color.LTGRAY)
        }

        container.addView(row)
        container.addView(divider)

        return WordViewHolder(container, wordText, speakBtn, deleteBtn)
    }

    override fun onBindViewHolder(holder: WordViewHolder, position: Int) {
        val item = items[position]
        holder.wordText.text = "${item.english} — ${item.russian}"
        holder.speakBtn.setOnClickListener { onSpeak(item) }
        holder.deleteBtn.setOnClickListener {
            val currentPos = holder.bindingAdapterPosition
            if (currentPos != RecyclerView.NO_POSITION) {
                onDelete(currentPos)
            }
        }
    }

    override fun getItemCount(): Int = items.size
}
