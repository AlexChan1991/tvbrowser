package com.tv.tvbrowser

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import androidx.recyclerview.widget.RecyclerView

class KeywordAdapter(private val items: MutableList<KeywordItem>) :
    RecyclerView.Adapter<KeywordAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val editKeyword: EditText = view.findViewById(R.id.edit_keyword)
        val upButton: ImageButton = view.findViewById(R.id.up_button)
        val deleteButton: ImageButton = view.findViewById(R.id.delete_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_keyword, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        
        holder.editKeyword.tag?.let { holder.editKeyword.removeTextChangedListener(it as TextWatcher) }

        holder.editKeyword.setText(item.keyword)

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                item.keyword = s.toString()
            }
        }
        holder.editKeyword.addTextChangedListener(watcher)
        holder.editKeyword.tag = watcher

        holder.upButton.setOnClickListener {
            val currentPos = holder.adapterPosition
            if (currentPos > 0 && currentPos != RecyclerView.NO_POSITION) {
                val movingItem = items.removeAt(currentPos)
                items.add(0, movingItem)
                notifyItemMoved(currentPos, 0)
                notifyItemRangeChanged(0, currentPos + 1)
            }
        }

        holder.deleteButton.setOnClickListener {
            val currentPos = holder.adapterPosition
            if (currentPos != RecyclerView.NO_POSITION) {
                items.removeAt(currentPos)
                notifyItemRemoved(currentPos)
                notifyItemRangeChanged(currentPos, items.size - currentPos)
            }
        }
    }

    override fun getItemCount() = items.size
}
