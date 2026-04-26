package com.tv.tvbrowser

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class EditActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout
    private var jsonFileName = "channel.json"
    
    private val codeFragment = CodeEditorFragment()
    private val optionsFragment = OptionsEditorFragment()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)

        jsonFileName = intent.getStringExtra("json_file") ?: "channel.json"

        viewPager = findViewById(R.id.view_pager)
        tabLayout = findViewById(R.id.tab_layout)
        val saveButton = findViewById<Button>(R.id.save_button)

        val adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 2
            override fun createFragment(position: Int): Fragment {
                return if (position == 1) codeFragment else optionsFragment
            }
        }
        viewPager.adapter = adapter

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = if (position == 1) "代码编辑" else "选项编辑"
        }.attach()

        loadInitialData()

        // Sync data when switching tabs
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            private var lastPosition = 0
            override fun onPageSelected(position: Int) {
                if (lastPosition == 1 && position == 0) {
                    // Code (1) -> Options (0)
                    syncCodeToOptions()
                } else if (lastPosition == 0 && position == 1) {
                    // Options (0) -> Code (1)
                    syncOptionsToCode()
                }
                lastPosition = position
            }
        })

        saveButton.setOnClickListener {
            saveData()
        }
    }

    private fun loadInitialData() {
        val jsonFile = File(filesDir, jsonFileName)
        val content = if (jsonFile.exists()) {
            jsonFile.readText()
        } else {
            try {
                assets.open(jsonFileName).bufferedReader().use { it.readText() }
            } catch (e: Exception) {
                "[]"
            }
        }
        codeFragment.setContent(content)
        syncCodeToOptions(content)
    }

    private fun syncCodeToOptions(content: String = codeFragment.getContent()) {
        try {
            val jsonArray = JSONArray(content)
            val items = mutableListOf<EditItem>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                items.add(EditItem(obj.optString("name"), obj.optString("url")))
            }
            optionsFragment.setItems(items)
        } catch (e: Exception) {
            // If invalid JSON, we can't sync to options easily
        }
    }

    private fun syncOptionsToCode() {
        val items = optionsFragment.getItems()
        val jsonArray = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("name", item.name)
            obj.put("url", item.url)
            jsonArray.put(obj)
        }
        codeFragment.setContent(jsonArray.toString(4))
    }

    private fun saveData() {
        val finalContent = if (viewPager.currentItem == 1) {
            codeFragment.getContent()
        } else {
            val items = optionsFragment.getItems()
            
            // 校验输入框不能为空
            for (item in items) {
                if (item.name.isBlank() || item.url.isBlank()) {
                    Toast.makeText(this, "名称或地址不能为空", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            val jsonArray = JSONArray()
            for (item in items) {
                val obj = JSONObject()
                obj.put("name", item.name)
                obj.put("url", item.url)
                jsonArray.put(obj)
            }
            jsonArray.toString(4)
        }

        try {
            JSONArray(finalContent) // Validate
            val jsonFile = File(filesDir, jsonFileName)
            jsonFile.writeText(finalContent)
            Toast.makeText(this, "保存成功", Toast.LENGTH_SHORT).show()
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "格式错误: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
