package com.tv.tvbrowser

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL

class TvActivity : BaseActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private lateinit var sourceSpinner: Spinner
    private lateinit var recyclerView: RecyclerView
    private lateinit var mainContentLayout: View
    private lateinit var playerContainer: FrameLayout
    private lateinit var searchEditText: EditText
    private lateinit var favoriteButton: Button
    
    private val allChannels = mutableListOf<Channel>()
    private val filteredChannels = mutableListOf<Channel>()
    private val sources = mutableListOf<Source>()
    private lateinit var adapter: ChannelAdapter
    private var currentChannelIndex = -1
    private var isFullscreen = false
    private var isFirstLoad = true
    private var isShowingFavorites = true
    
    private val jsonFileName = "channel.json"
    private val collectionFileName = "collection.json"
    private val PREFS_NAME = "tv_settings"
    private val KEY_SOURCE_INDEX = "source_index"
    private val KEY_CHANNEL_INDEX = "channel_index"
    private val KEY_IS_SHOWING_FAVORITES = "is_showing_favorites"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv)

        playerView = findViewById(R.id.player_view)
        sourceSpinner = findViewById(R.id.source_spinner)
        recyclerView = findViewById(R.id.channel_list)
        mainContentLayout = findViewById(R.id.main_content_layout)
        playerContainer = findViewById(R.id.player_container)
        searchEditText = findViewById(R.id.search_edit_text)
        favoriteButton = findViewById(R.id.favorite_button)

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(httpDataSourceFactory))
            .build()
            
        playerView.player = player
        
        playerView.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
            if (visibility == View.VISIBLE && isFullscreen) {
                playerView.postDelayed({
                    if (isFullscreen) {
                        playerView.hideController()
                    }
                }, 1000)
            }
        })
        
        playerView.findViewById<View>(androidx.media3.ui.R.id.exo_settings)?.visibility = View.GONE
        
        playerView.isFocusable = true
        playerView.isFocusableInTouchMode = true
        playerView.setOnClickListener {
            if (!isFullscreen) {
                toggleFullscreen(true)
            }
        }

        playerView.setFullscreenButtonClickListener { isFull ->
            toggleFullscreen(isFull)
        }

        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                handlePlaybackError(error)
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // 监听媒体项切换，同步更新图标
                updateFavoriteButtonIcon()
            }
        })

        adapter = ChannelAdapter(filteredChannels, { position ->
            playChannelAt(position)
        }, { position ->
            handleLongClick(position)
        })
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<Button>(R.id.settings_button).setOnClickListener {
            val intent = Intent(this, EditActivity::class.java)
            intent.putExtra("json_file", jsonFileName)
            startActivity(intent)
        }

        findViewById<Button>(R.id.search_button).setOnClickListener {
            val intent = Intent(this, KeywordEditActivity::class.java)
            startActivity(intent)
        }

        findViewById<Button>(R.id.browser_button).setOnClickListener {
            val intent = Intent(this, BrowserActivity::class.java)
            startActivity(intent)
        }

        favoriteButton.setOnClickListener {
            toggleFavorites()
        }
        
        favoriteButton.setOnLongClickListener {
            if (isShowingFavorites) {
                AlertDialog.Builder(this)
                    .setTitle("清空收藏")
                    .setMessage("是否确认清空所有收藏频道？")
                    .setPositiveButton("确认") { _, _ ->
                        clearFavorites()
                    }
                    .setNegativeButton("取消", null)
                    .show()
                true
            } else {
                false
            }
        }

        sourceSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!isFirstLoad) {
                    if (position == 0) {
                        if (!isShowingFavorites) {
                            currentChannelIndex = -1
                            isShowingFavorites = true
                            displayFavorites()
                        }
                    } else {
                        currentChannelIndex = -1
                        isShowingFavorites = false
                        loadM3u(sources[position - 1].url)
                    }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterChannels(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        attachPlayerToContainer(false)
        
        val favorites = loadFavorites()
        isShowingFavorites = favorites.isNotEmpty()
        if (isShowingFavorites) {
            displayFavorites()
        }
        
        loadSources() // 触发加载源和历史位置
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val failedChannel = if (currentChannelIndex in filteredChannels.indices) 
            filteredChannels[currentChannelIndex] else null
        
        Log.e("TvActivity", "播放出错: ${error.message}, 错误码: ${error.errorCode}")

        if (failedChannel != null) {
            val favorites = loadFavorites()
            if (favorites.any { it.url == failedChannel.url }) {
                Toast.makeText(this, "频道 [${failedChannel.name}] 无法播放，已自动移出收藏", Toast.LENGTH_SHORT).show()
                
                val nextIdx = (currentChannelIndex + 1) % filteredChannels.size
                val nextUrl = if (nextIdx < filteredChannels.size) filteredChannels[nextIdx].url else null
                
                removeFromFavorites(failedChannel, autoRemove = true)
                
                if (isShowingFavorites) {
                    if (filteredChannels.isNotEmpty()) {
                        val newIndex = if (nextUrl != null) filteredChannels.indexOfFirst { it.url == nextUrl } else 0
                        playChannelAt(if (newIndex != -1) newIndex else 0)
                    }
                } else {
                    playNextChannel()
                }
                return
            }
        }
        
        Toast.makeText(this, "当前频道暂时无法播放", Toast.LENGTH_SHORT).show()
        playNextChannel()
    }

    private fun handleLongClick(position: Int) {
        val channel = filteredChannels[position]
        if (isShowingFavorites) {
            AlertDialog.Builder(this)
                .setTitle("取消收藏")
                .setMessage("是否取消收藏频道: ${channel.name}?")
                .setPositiveButton("确认") { _, _ ->
                    removeFromFavorites(channel)
                }
                .setNegativeButton("取消", null)
                .show()
        } else {
            AlertDialog.Builder(this)
                .setTitle("收藏频道")
                .setMessage("是否收藏频道: ${channel.name}?")
                .setPositiveButton("确认") { _, _ ->
                    addToFavorites(channel)
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }

    private fun addToFavorites(channel: Channel) {
        val favorites = loadFavorites()
        if (favorites.any { it.url == channel.url }) {
            Toast.makeText(this, "已在收藏夹中", Toast.LENGTH_SHORT).show()
            return
        }
        favorites.add(channel)
        saveFavorites(favorites)
        Toast.makeText(this, "收藏成功", Toast.LENGTH_SHORT).show()
        
        if (isShowingFavorites) {
            val currentUrl = if (currentChannelIndex in filteredChannels.indices) filteredChannels[currentChannelIndex].url else null
            displayFavorites()
            if (currentUrl != null) {
                currentChannelIndex = filteredChannels.indexOfFirst { it.url == currentUrl }
                adapter.notifyDataSetChanged()
            }
        }
        updateFavoriteButtonIcon()
    }

    private fun removeFromFavorites(channel: Channel, autoRemove: Boolean = false) {
        val favorites = loadFavorites()
        val removed = favorites.removeAll { it.url == channel.url }
        if (removed) {
            saveFavorites(favorites)
            if (!autoRemove) {
                Toast.makeText(this, "已取消收藏", Toast.LENGTH_SHORT).show()
            }
            
            if (isShowingFavorites) {
                displayFavorites()
                adapter.notifyDataSetChanged()
                if (allChannels.isEmpty()) {
                    toggleFavorites()
                }
            }
            updateFavoriteButtonIcon()
        }
    }
    
    private fun clearFavorites() {
        saveFavorites(emptyList())
        Toast.makeText(this, "已清空收藏", Toast.LENGTH_SHORT).show()
        if (isShowingFavorites) {
            displayFavorites()
            toggleFavorites()
        }
        updateFavoriteButtonIcon()
    }

    private fun loadFavorites(): MutableList<Channel> {
        val file = File(filesDir, collectionFileName)
        if (!file.exists()) return mutableListOf()
        return try {
            val content = file.readText()
            val array = JSONArray(content)
            val list = mutableListOf<Channel>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(Channel(obj.getString("name"), obj.optString("logo"), obj.getString("url")))
            }
            list
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun saveFavorites(favorites: List<Channel>) {
        val array = JSONArray()
        for (channel in favorites) {
            val obj = JSONObject()
            obj.put("name", channel.name)
            obj.put("logo", channel.logo)
            obj.put("url", channel.url)
            array.put(obj)
        }
        File(filesDir, collectionFileName).writeText(array.toString(4))
    }

    private fun toggleFavorites() {
        isShowingFavorites = !isShowingFavorites
        if (isShowingFavorites) {
            sourceSpinner.setSelection(0)
            displayFavorites()
        } else {
            val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedSourceIndex = prefs.getInt(KEY_SOURCE_INDEX, 0)
            if (sources.isNotEmpty()) {
                val target = (savedSourceIndex + 1).coerceAtMost(sources.size)
                sourceSpinner.setSelection(target)
            }
        }
        updateFavoriteButtonIcon()
    }

    private fun displayFavorites() {
        allChannels.clear()
        allChannels.addAll(loadFavorites())
        filterChannels(searchEditText.text.toString())
    }

    private fun updateFavoriteButtonIcon() {
        if (favoriteButton is MaterialButton) {
            // 核心修复：直接通过播放器当前的 URI 来判断，彻底解决状态不同步
            val currentMediaUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
            val favorites = loadFavorites()
            
            val isFav = currentMediaUri != null && favorites.any { it.url == currentMediaUri }
            
            (favoriteButton as MaterialButton).setIconResource(
                if (isFav) R.drawable.ic_heart_filled else R.drawable.ic_heart_empty
            )
        }
    }

    private fun filterChannels(query: String) {
        filteredChannels.clear()
        if (query.isEmpty()) {
            filteredChannels.addAll(allChannels)
        } else {
            val lowerCaseQuery = query.lowercase()
            allChannels.forEach {
                if (it.name.lowercase().contains(lowerCaseQuery)) {
                    filteredChannels.add(it)
                }
            }
        }
        adapter.notifyDataSetChanged()
    }

    override fun onResume() {
        super.onResume()
        playerView.player = player
        if (isFirstLoad) {
            loadSources()
        } else {
            player.play()
        }
    }

    override fun onPause() {
        super.onPause()
        player.pause()
        playerView.player = null
        saveSettings()
        // 停止背景搜索
        if (GlobalSearchManager.isSearching()) {
            GlobalSearchManager.cancelSearch()
        }
    }

    private fun saveSettings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            val currentSelection = sourceSpinner.selectedItemPosition
            putInt(KEY_SOURCE_INDEX, if (currentSelection > 0) currentSelection - 1 else 0)
            putInt(KEY_CHANNEL_INDEX, currentChannelIndex)
            putBoolean(KEY_IS_SHOWING_FAVORITES, isShowingFavorites)
            apply()
        }
    }

    private fun loadSources() {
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

        try {
            val array = JSONArray(content)
            sources.clear()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                sources.add(Source(obj.getString("name"), obj.getString("url")))
            }
            
            val displayNames = mutableListOf<String>()
            displayNames.add("") 
            displayNames.addAll(sources.map { it.name })
            
            val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, displayNames)
            spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            sourceSpinner.adapter = spinnerAdapter

            if (isFirstLoad) {
                val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val savedSourceIndex = prefs.getInt(KEY_SOURCE_INDEX, 0)
                
                if (isShowingFavorites) {
                    sourceSpinner.setSelection(0)
                    val savedChannelIndex = prefs.getInt(KEY_CHANNEL_INDEX, -1)
                    if (savedChannelIndex != -1 && savedChannelIndex < filteredChannels.size) {
                        playChannelAt(savedChannelIndex)
                        recyclerView.scrollToPosition(savedChannelIndex)
                    }
                    isFirstLoad = false
                } else {
                    if (sources.isNotEmpty()) {
                        val target = (savedSourceIndex + 1).coerceIn(1, displayNames.size - 1)
                        sourceSpinner.setSelection(target)
                        loadM3u(sources[target - 1].url)
                    } else {
                        isFirstLoad = false
                    }
                }
            }
            
        } catch (e: Exception) {
            Toast.makeText(this, "解析源失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadM3u(urlString: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val content = URL(urlString).readText()
                val parsedChannels = parseM3u(content)
                withContext(Dispatchers.Main) {
                    allChannels.clear()
                    allChannels.addAll(parsedChannels)
                    filterChannels(searchEditText.text.toString())
                    
                    val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val savedChannelIndex = prefs.getInt(KEY_CHANNEL_INDEX, -1)
                    val indexToPlay = if (currentChannelIndex != -1) currentChannelIndex else savedChannelIndex
                    
                    if (indexToPlay != -1 && indexToPlay < filteredChannels.size) {
                        playChannelAt(indexToPlay)
                        recyclerView.scrollToPosition(indexToPlay)
                    }
                    
                    isFirstLoad = false
                    if (filteredChannels.isNotEmpty() && !isFullscreen) {
                        recyclerView.requestFocus()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@TvActivity, "加载M3U失败: ${e.message}", Toast.LENGTH_SHORT).show()
                    isFirstLoad = false
                }
            }
        }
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

    private fun playChannelAt(index: Int) {
        if (index < 0 || index >= filteredChannels.size) {
            currentChannelIndex = -1
            updateFavoriteButtonIcon()
            return
        }
        
        val oldIndex = currentChannelIndex
        currentChannelIndex = index
        
        if (oldIndex != -1 && oldIndex < filteredChannels.size) adapter.notifyItemChanged(oldIndex)
        if (currentChannelIndex < filteredChannels.size) {
            adapter.notifyItemChanged(currentChannelIndex)
            val channel = filteredChannels[currentChannelIndex]
            val mediaItem = MediaItem.fromUri(channel.url)
            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
            
            // 图标更新现在由 onMediaItemTransition 自动触发，这里手动补一次
            updateFavoriteButtonIcon()
        }
    }

    private fun playNextChannel() {
        if (filteredChannels.isEmpty()) return
        val nextIndex = (currentChannelIndex + 1) % filteredChannels.size
        if (nextIndex == 0 && currentChannelIndex != -1) {
            Toast.makeText(this, "所有频道均无法播放", Toast.LENGTH_LONG).show()
            return
        }
        playChannelAt(nextIndex)
    }

    private fun toggleFullscreen(full: Boolean) {
        isFullscreen = full
        attachPlayerToContainer(isFullscreen)

        val windowInsetsController = WindowInsetsControllerCompat(window, window.decorView)
        if (isFullscreen) {
            searchEditText.clearFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(searchEditText.windowToken, 0)

            mainContentLayout.visibility = View.GONE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            mainContentLayout.visibility = View.VISIBLE
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun attachPlayerToContainer(isFull: Boolean) {
        val parent = playerView.parent as? ViewGroup
        parent?.removeView(playerView)
        
        playerView.visibility = View.VISIBLE
        
        if (isFull) {
            val root = findViewById<FrameLayout>(android.R.id.content)
            root.addView(playerView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
            playerView.showController()
        } else {
            playerContainer.addView(playerView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        playerView.requestFocus()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && isFullscreen) {
            toggleFullscreen(false)
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!isFullscreen && (playerView.hasFocus() || playerContainer.hasFocus())) {
                toggleFullscreen(true)
                return true
            }
        }
        if (isFullscreen && (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN)) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                playPreviousChannel()
            } else {
                playNextChannel()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun playPreviousChannel() {
        if (filteredChannels.isEmpty()) return
        var prevIndex = currentChannelIndex - 1
        if (prevIndex < 0) prevIndex = filteredChannels.size - 1
        playChannelAt(prevIndex)
    }

    override fun onDestroy() {
        super.onDestroy()
        player.release()
    }

    inner class ChannelAdapter(
        private val items: List<Channel>,
        private val onItemClick: (Int) -> Unit,
        private val onItemLongClick: (Int) -> Unit
    ) : RecyclerView.Adapter<ChannelAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val logo: ImageView = view.findViewById(R.id.channel_logo)
            val name: TextView = view.findViewById(R.id.channel_name)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = layoutInflater.inflate(R.layout.item_channel, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.name.text = item.name
            if (item.logo.isNotEmpty()) {
                Glide.with(holder.itemView.context).load(item.logo).into(holder.logo)
            } else {
                holder.logo.setImageResource(android.R.drawable.ic_menu_report_image)
            }
            
            holder.itemView.isSelected = (position == currentChannelIndex)
            
            holder.itemView.setOnClickListener {
                onItemClick(position)
            }
            
            holder.itemView.setOnLongClickListener {
                onItemLongClick(position)
                true
            }
        }

        override fun getItemCount() = items.size
    }
}
