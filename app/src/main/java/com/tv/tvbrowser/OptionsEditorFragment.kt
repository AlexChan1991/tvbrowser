package com.tv.tvbrowser

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class OptionsEditorFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: EditAdapter
    private val items = mutableListOf<EditItem>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_options_editor, container, false)
        
        recyclerView = view.findViewById(R.id.options_recycler_view)
        recyclerView.layoutManager = LinearLayoutManager(context)
        adapter = EditAdapter(items)
        recyclerView.adapter = adapter

        view.findViewById<MaterialButton>(R.id.add_button).setOnClickListener {
            items.add(EditItem("", ""))
            adapter.notifyItemInserted(items.size - 1)
            recyclerView.scrollToPosition(items.size - 1)
        }

        return view
    }

    fun setItems(newItems: List<EditItem>) {
        items.clear()
        items.addAll(newItems)
        if (::adapter.isInitialized) {
            adapter.notifyDataSetChanged()
        }
    }

    fun getItems(): List<EditItem> {
        return items
    }
}
