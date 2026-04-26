package com.tv.tvbrowser

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.fragment.app.Fragment

class CodeEditorFragment : Fragment() {

    private lateinit var jsonEditor: EditText
    private var initialContent: String = "[]"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_code_editor, container, false)
        jsonEditor = view.findViewById(R.id.json_editor)
        jsonEditor.setText(initialContent)
        return view
    }

    fun setContent(content: String) {
        initialContent = content
        if (::jsonEditor.isInitialized) {
            jsonEditor.setText(content)
        }
    }

    fun getContent(): String {
        return if (::jsonEditor.isInitialized) {
            jsonEditor.text.toString()
        } else {
            initialContent
        }
    }
}
