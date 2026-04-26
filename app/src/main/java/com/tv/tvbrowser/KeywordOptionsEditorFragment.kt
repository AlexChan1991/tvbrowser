package com.tv.tvbrowser

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class KeywordOptionsEditorFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: KeywordAdapter
    private val items = mutableListOf<KeywordItem>()
    private var onSearchClickListener: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_options_editor, container, false)
        
        recyclerView = view.findViewById(R.id.options_recycler_view)
        recyclerView.layoutManager = LinearLayoutManager(context)
        adapter = KeywordAdapter(items)
        recyclerView.adapter = adapter

        view.findViewById<MaterialButton>(R.id.add_button).setOnClickListener {
            items.add(KeywordItem(""))
            adapter.notifyItemInserted(items.size - 1)
            recyclerView.scrollToPosition(items.size - 1)
        }

        val searchButton = view.findViewById<MaterialButton>(R.id.search_channels_button)
        searchButton.visibility = View.VISIBLE
        searchButton.setOnClickListener {
            onSearchClickListener?.invoke()
        }

        return view
    }

    fun setOnSearchClickListener(listener: () -> Unit) {
        onSearchClickListener = listener
    }

    fun setItems(newItems: List<KeywordItem>) {
        items.clear()
        items.addAll(newItems)
        if (::adapter.isInitialized) {
            adapter.notifyDataSetChanged()
        }
    }

    fun getItems(): List<KeywordItem> {
        return items
    }
}
