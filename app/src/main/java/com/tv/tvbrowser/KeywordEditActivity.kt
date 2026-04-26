package com.tv.tvbrowser

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL

class KeywordEditActivity : BaseActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout
    private val jsonFileName = "tv_channel_keyword.json"
    private val sourceFileName = "channel.json"
    private val collectionFileName = "collection.json"
    private val TAG = "KeywordSearch"
    
    private val codeFragment = CodeEditorFragment()
    private val optionsFragment = KeywordOptionsEditorFragment()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_keyword_edit)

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
                    syncCodeToOptions()
                } else if (lastPosition == 0 && position == 1) {
                    syncOptionsToCode()
                }
                lastPosition = position
            }
        })

        saveButton.setOnClickListener {
            saveData()
        }

        optionsFragment.setOnSearchClickListener {
            startChannelSearch()
        }
    }

    private fun logAndToast(message: String, isLong: Boolean = false) {
        Log.i(TAG, message)
        lifecycleScope.launch(Dispatchers.Main) {
            Toast.makeText(this@KeywordEditActivity, message, if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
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
            val items = mutableListOf<KeywordItem>()
            for (i in 0 until jsonArray.length()) {
                val keyword = jsonArray.optString(i)
                if (keyword.isNotEmpty()) {
                    items.add(KeywordItem(keyword))
                }
            }
            optionsFragment.setItems(items)
        } catch (e: Exception) {
        }
    }

    private fun syncOptionsToCode() {
        val items = optionsFragment.getItems()
        val jsonArray = JSONArray()
        for (item in items) {
            if (item.keyword.isNotBlank()) {
                jsonArray.put(item.keyword)
            }
        }
        codeFragment.setContent(jsonArray.toString(4))
    }

    private fun saveData() {
        val finalContent = getFinalKeywordContent()
        try {
            JSONArray(finalContent)
            val jsonFile = File(filesDir, jsonFileName)
            jsonFile.writeText(finalContent)
            Toast.makeText(this, "关键词保存成功", Toast.LENGTH_SHORT).show()
            finish()
        } catch (e: Exception) {
            Toast.makeText(this, "格式错误: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun getFinalKeywordContent(): String {
        return if (viewPager.currentItem == 1) {
            codeFragment.getContent()
        } else {
            val items = optionsFragment.getItems()
            val jsonArray = JSONArray()
            for (item in items) {
                if (item.keyword.isNotBlank()) {
                    jsonArray.put(item.keyword)
                }
            }
            jsonArray.toString(4)
        }
    }

    private fun startChannelSearch() {
        if (GlobalSearchManager.isSearching()) {
            Toast.makeText(this, "搜索正在进行中...", Toast.LENGTH_SHORT).show()
            return
        }

        val keywordsContent = getFinalKeywordContent()
        val keywords = mutableListOf<String>()
        try {
            val arr = JSONArray(keywordsContent)
            for (i in 0 until arr.length()) {
                val k = arr.optString(i)
                if (k.isNotBlank()) keywords.add(k.lowercase())
            }
        } catch (e: Exception) {
            Toast.makeText(this, "关键词格式错误", Toast.LENGTH_SHORT).show()
            return
        }

        if (keywords.isEmpty()) {
            Toast.makeText(this, "请先添加关键词", Toast.LENGTH_SHORT).show()
            return
        }

        logAndToast(">>> 搜索启动: ${keywords.joinToString(", ")}")

        lifecycleScope.launch(Dispatchers.IO) {
            // 清空收藏列表
            saveToFavorites(emptyList<Channel>(), clearExisting = true)

            withContext(Dispatchers.Main) {
                GlobalSearchManager.startSearch()
            }

            val sources = loadSources()
            val candidateChannels = mutableListOf<Channel>()
            var stoppedManually = false

            logAndToast("--- 阶段 1: 从 ${sources.size} 个源中匹配名称 ---")

            // 阶段 1: 发现
            for ((index, source) in sources.withIndex()) {
                if (GlobalSearchManager.isCancelled.value) {
                    stoppedManually = true
                    logAndToast("阶段 1 已取消")
                    break
                }
                try {
                    val content = URL(source.url).readText()
                    val channels = parseM3u(content)
                    var matchInThisSource = 0
                    for (channel in channels) {
                        val nameLower = channel.name.lowercase()
                        if (keywords.any { nameLower.contains(it) }) {
                            candidateChannels.add(channel)
                            matchInThisSource++
                        }
                    }
                    Log.d(TAG, "[${index + 1}/${sources.size}] ${source.name}: 匹配 $matchInThisSource")
                } catch (e: Exception) {
                    Log.e(TAG, "加载源 [${source.name}] 失败: ${e.message}")
                }
                
                val progress = ((index + 1).toFloat() / sources.size * 10).toInt()
                GlobalSearchManager.updateProgress(progress)
            }

            logAndToast("阶段 1 完成: 发现候选 ${candidateChannels.size} 个")

            val foundChannels = mutableListOf<Channel>()
            if (!stoppedManually && candidateChannels.isNotEmpty()) {
                val uniqueCandidates = candidateChannels.distinctBy { it.url }
                val total = uniqueCandidates.size
                val concurrency = 5
                
                logAndToast("--- 阶段 2: 验证 ${total} 个唯一地址 ---")
                
                uniqueCandidates.chunked(concurrency).forEachIndexed { chunkIndex, chunk ->
                    if (GlobalSearchManager.isCancelled.value) {
                        stoppedManually = true
                        logAndToast("阶段 2 已取消")
                        return@forEachIndexed
                    }
                    
                    val deferreds = chunk.map { channel ->
                        async(Dispatchers.IO) {
                            val isPlayable = NetworkUtils.isPlayableRobustly(channel.url)
                            if (isPlayable) {
                              //  logAndToast("[OK] 发现有效频道: ${channel.name}")
                                channel
                            } else {
                                Log.v(TAG, "[FAIL] ${channel.name} 无法播放")
                                null
                            }
                        }
                    }
                    
                    val results = deferreds.awaitAll().filterNotNull()
                    foundChannels.addAll(results)

                    val processedCount = (chunkIndex + 1) * concurrency
                    val progress = 10 + (processedCount.toFloat() / total * 90).toInt()
                    GlobalSearchManager.updateProgress(progress.coerceAtMost(100))
                }
            }

            logAndToast(">>> 搜索结束: 最终收藏 ${foundChannels.size} 个", true)

            // 保存结果
            if (foundChannels.isNotEmpty()) {
                saveToFavorites(foundChannels, clearExisting = false) 
            }

            withContext(Dispatchers.Main) {
                showResultDialog(foundChannels.size, stoppedManually, candidateChannels.size)
            }
        }
    }

    private fun showResultDialog(count: Int, isCancelled: Boolean = false, totalMatchedNames: Int = 0) {
        val title = if (isCancelled) "搜索已停止" else "搜索结果"
        val message = if (count > 0) {
            if (isCancelled) "搜索已停止。已保存 $count 个有效频道。"
            else "搜索完成！共收藏了 $count 个有效频道。"
        } else {
            if (isCancelled) "搜索已停止，未发现有效频道。"
            else if (totalMatchedNames > 0) "搜到 $totalMatchedNames 个同名频道，但经检测均无法播放。"
            else "未发现名称匹配的频道，请尝试更换关键词。"
        }
        
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("确定") { _, _ ->
                GlobalSearchManager.finishSearch()
            }
            .setCancelable(false)
            .show()
    }

    private fun loadSources(): List<Source> {
        val jsonFile = File(filesDir, sourceFileName)
        val content = if (jsonFile.exists()) {
            jsonFile.readText()
        } else {
            try {
                assets.open(sourceFileName).bufferedReader().use { it.readText() }
            } catch (e: Exception) {
                "[]"
            }
        }
        val result = mutableListOf<Source>()
        try {
            val array = JSONArray(content)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result.add(Source(obj.getString("name"), obj.getString("url")))
            }
        } catch (e: Exception) {}
        return result
    }

    private fun parseM3u(content: String): List<Channel> {
        val result = mutableListOf<Channel>()
        val lines = content.lines()
        var currentName = ""
        var currentLogo = ""

        for (line in lines) {
            if (line.startsWith("#EXTINF")) {
                currentName = regexExtract(line, "tvg-name=\"(.*?)\"")
                if (currentName.isEmpty()) {
                    val split = line.split(",")
                    if (split.size > 1) currentName = split.last()
                }
                currentLogo = regexExtract(line, "tvg-logo=\"(.*?)\"")
            } else if (line.startsWith("http")) {
                if (currentName.isNotEmpty()) {
                    result.add(Channel(currentName.trim(), currentLogo, line.trim()))
                    currentName = ""
                    currentLogo = ""
                }
            }
        }
        return result
    }

    private fun regexExtract(text: String, pattern: String): String {
        val regex = Regex(pattern)
        val match = regex.find(text)
        return match?.groupValues?.get(1) ?: ""
    }

    private fun saveToFavorites(newChannels: List<Channel>, clearExisting: Boolean = false) {
        val file = File(filesDir, collectionFileName)
        val listToSave = mutableListOf<Channel>()
        
        if (!clearExisting && file.exists()) {
            try {
                val content = file.readText()
                val array = JSONArray(content)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    listToSave.add(Channel(obj.getString("name"), obj.optString("logo"), obj.getString("url")))
                }
            } catch (e: Exception) {}
        }

        for (channel in newChannels) {
            if (listToSave.none { it.url == channel.url }) {
                listToSave.add(channel)
            }
        }

        val array = JSONArray()
        for (channel in listToSave) {
            val obj = JSONObject()
            obj.put("name", channel.name)
            obj.put("logo", channel.logo)
            obj.put("url", channel.url)
            array.put(obj)
        }
        file.writeText(array.toString(4))
    }

    override fun onPause() {
        super.onPause()
        // 停止背景搜索
        if (GlobalSearchManager.isSearching()) {
            GlobalSearchManager.cancelSearch()
        }
    }
}
