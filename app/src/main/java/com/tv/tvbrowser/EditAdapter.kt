package com.tv.tvbrowser

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import androidx.recyclerview.widget.RecyclerView

class EditAdapter(private val items: MutableList<EditItem>) :
    RecyclerView.Adapter<EditAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val editName: EditText = view.findViewById(R.id.edit_name)
        val editUrl: EditText = view.findViewById(R.id.edit_url)
        val upButton: ImageButton = view.findViewById(R.id.up_button)
        val deleteButton: ImageButton = view.findViewById(R.id.delete_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_edit, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        
        // Remove existing watchers to avoid recursive calls and old item updates
        holder.editName.tag?.let { holder.editName.removeTextChangedListener(it as TextWatcher) }
        holder.editUrl.tag?.let { holder.editUrl.removeTextChangedListener(it as TextWatcher) }

        holder.editName.setText(item.name)
        holder.editUrl.setText(item.url)

        val nameWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                item.name = s.toString()
            }
        }
        holder.editName.addTextChangedListener(nameWatcher)
        holder.editName.tag = nameWatcher

        val urlWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                item.url = s.toString()
            }
        }
        holder.editUrl.addTextChangedListener(urlWatcher)
        holder.editUrl.tag = urlWatcher

        // 置顶功能
        holder.upButton.setOnClickListener {
            val currentPos = holder.adapterPosition
            if (currentPos > 0 && currentPos != RecyclerView.NO_POSITION) {
                val movingItem = items.removeAt(currentPos)
                items.add(0, movingItem)
                // 通知适配器数据已移动，UI 会自动更新顺序
                notifyItemMoved(currentPos, 0)
                // 修正受影响的 item 范围
                notifyItemRangeChanged(0, currentPos + 1)
            }
        }

        // 删除功能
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
