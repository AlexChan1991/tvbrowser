package com.tv.tvbrowser

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import com.tencent.smtt.export.external.interfaces.IX5WebChromeClient
import com.tencent.smtt.export.external.interfaces.SslError
import com.tencent.smtt.export.external.interfaces.SslErrorHandler
import com.tencent.smtt.sdk.CookieManager
import com.tencent.smtt.sdk.WebChromeClient
import com.tencent.smtt.sdk.WebSettings
import com.tencent.smtt.sdk.WebStorage
import com.tencent.smtt.sdk.WebView
import com.tencent.smtt.sdk.WebViewClient
import org.json.JSONArray
import java.io.File

class BrowserActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var buttonsContainer: LinearLayout
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var mainLayout: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var dynamicButtonsScroll: View
    private lateinit var menuButton: Button
    private lateinit var otherControls: View
    
    private var customView: View? = null
    private var customViewCallback: IX5WebChromeClient.CustomViewCallback? = null

    private val defaultUrl = "http://www.baidu.com"
    private val jsonFileName = "buttons.json"
    private var isControlsVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_browser)

        webView = findViewById(R.id.webview)
        urlInput = findViewById(R.id.url_input)
        buttonsContainer = findViewById(R.id.dynamic_buttons_container)
        fullscreenContainer = findViewById(R.id.fullscreen_container)
        mainLayout = findViewById(R.id.main_layout)
        topBar = findViewById(R.id.top_bar)
        dynamicButtonsScroll = findViewById(R.id.dynamic_buttons_scroll)
        menuButton = findViewById(R.id.menu_button)
        otherControls = findViewById(R.id.other_controls)

        setupWebView()
        setupStaticButtons()
        loadDynamicButtons()

        if (savedInstanceState == null) {
            webView.loadUrl(defaultUrl)
        }
    }

    private fun setupWebView() {
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        
        settings.useWideViewPort = true 
        settings.loadWithOverviewMode = true 
        
        settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36"

        settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NARROW_COLUMNS
        
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        
        settings.allowFileAccess = true
        settings.databaseEnabled = true
        settings.setGeolocationEnabled(true)
        settings.setAppCacheEnabled(true)
        
        webView.setOnGenericMotionListener { v, event ->
            if (event.action == MotionEvent.ACTION_SCROLL) {
                val scrollY = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                if (scrollY != 0f) {
                    v.scrollBy(0, (-scrollY * 100).toInt())
                    true
                } else {
                    false
                }
            } else {
                false
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return true

                if (url.startsWith("http://") || url.startsWith("https://")) {
                    view?.loadUrl(url)
                    urlInput.setText(url)
                } else {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        startActivity(intent)
                    } catch (e: Exception) {
                        Toast.makeText(this@BrowserActivity, "无法打开此类型的链接: $url", Toast.LENGTH_SHORT).show()
                    }
                }
                return true
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.proceed()
            }
        }
        
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: IX5WebChromeClient.CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                
                customView = view
                customViewCallback = callback
                
                mainLayout.visibility = View.GONE
                fullscreenContainer.visibility = View.VISIBLE
                fullscreenContainer.addView(view)
                
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }

            override fun onHideCustomView() {
                if (customView == null) return
                
                mainLayout.visibility = View.VISIBLE
                fullscreenContainer.visibility = View.GONE
                fullscreenContainer.removeView(customView)
                
                customView = null
                customViewCallback?.onCustomViewHidden()
                
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
        }
        
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
    }

    private fun setupStaticButtons() {
        menuButton.setOnClickListener {
            toggleControls()
        }

        findViewById<Button>(R.id.home_button).setOnClickListener {
            webView.loadUrl(defaultUrl)
            urlInput.setText(defaultUrl)
            hideKeyboard(it)
            webView.requestFocus()
        }

        findViewById<Button>(R.id.back_button).setOnClickListener {
            if (webView.canGoBack()) {
                webView.goBack()
            }
        }

        findViewById<Button>(R.id.enter_button).setOnClickListener {
            val url = urlInput.text.toString()
            if (url.isNotEmpty()) {
                val formattedUrl = if (url.startsWith("http")) url else "https://$url"
                webView.loadUrl(formattedUrl)
                hideKeyboard(urlInput)
                webView.requestFocus()
            }
        }

        findViewById<Button>(R.id.clean_button).setOnClickListener {
            clearCurrentSiteData()
        }

        findViewById<Button>(R.id.settings_button).setOnClickListener {
            val intent = Intent(this@BrowserActivity, EditActivity::class.java)
            intent.putExtra("json_file", jsonFileName)
            startActivity(intent)
        }

        findViewById<Button>(R.id.tv_button).setOnClickListener {
            finish()
        }

        urlInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)) {
                findViewById<Button>(R.id.enter_button).performClick()
                true
            } else {
                false
            }
        }
    }

    private fun clearCurrentSiteData() {
        val currentUrl = webView.url ?: return
        try {
            val uri = Uri.parse(currentUrl)
            val host = uri.host ?: return
            
            // 1. 清除当前域名的 Cookie (包含登录态)
            val cookieManager = CookieManager.getInstance()
            val cookies = cookieManager.getCookie(currentUrl)
            if (cookies != null) {
                val cookieArray = cookies.split(";")
                for (cookie in cookieArray) {
                    val cookieName = cookie.split("=")[0].trim()
                    // 通过设置过期时间来强制删除 Cookie
                    cookieManager.setCookie(currentUrl, "$cookieName=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
                }
                cookieManager.flush()
            }

            // 2. 使用 X5 WebStorage API 清除特定源的数据 (IndexedDB, WebSQL, LocalStorage)
            try {
                val origin = "${uri.scheme}://${uri.host}${if (uri.port != -1) ":${uri.port}" else ""}"
                WebStorage.getInstance().deleteOrigin(origin)
            } catch (e: Exception) {}

            // 3. 通过 JavaScript 进一步增强清理 (LocalStorage, SessionStorage, Cache API)
            val js = """
                (function() {
                    try {
                        window.localStorage.clear();
                        window.sessionStorage.clear();
                        if (window.caches && window.caches.keys) {
                            window.caches.keys().then(keys => {
                                keys.forEach(key => window.caches.delete(key));
                            });
                        }
                    } catch (e) {}
                })();
            """.trimIndent()
            webView.evaluateJavascript(js, null)
            
            // 4. 清除表单数据
            webView.clearFormData()
            
            // 5. 清理缓存
            webView.clearCache(true)
            
            Toast.makeText(this, "已彻底清理站点($host)的数据和登录信息", Toast.LENGTH_SHORT).show()
            
            // 6. 刷新页面以确认清理效果
            webView.reload()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun toggleControls() {
        isControlsVisible = !isControlsVisible
        val visibility = if (isControlsVisible) View.VISIBLE else View.GONE
        
        otherControls.visibility = visibility
        dynamicButtonsScroll.visibility = visibility
        
        if (!isControlsVisible) {
            webView.requestFocus()
        }
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun loadDynamicButtons() {
        buttonsContainer.removeAllViews()
        val jsonFile = File(filesDir, jsonFileName)
        val jsonString = if (jsonFile.exists()) {
            jsonFile.readText()
        } else {
            try {
                val initialJson = assets.open("default_buttons.json").bufferedReader().use { it.readText() }
                jsonFile.writeText(initialJson)
                initialJson
            } catch (e: Exception) {
                "[]"
            }
        }

        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val name = obj.getString("name")
                val url = obj.getString("url")

                val button = Button(this)
                button.text = name
                button.isFocusable = true
                button.setBackgroundResource(R.drawable.button_focus_selector)
                button.setTextColor(Color.WHITE)
                
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.setMargins(8, 8, 8, 8)
                button.layoutParams = params

                button.setOnClickListener {
                    webView.loadUrl(url)
                    urlInput.setText(url)
                    hideKeyboard(button)
                    webView.requestFocus()
                }
                buttonsContainer.addView(button)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onResume() {
        super.onResume()
        loadDynamicButtons()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (customView != null) {
                webView.webChromeClient?.onHideCustomView()
                return true
            }
            if (webView.canGoBack()) {
                webView.goBack()
                return true
            }
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            toggleControls()
            return true
        }
        
        if (webView.hasFocus()) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    webView.evaluateJavascript("window.scrollBy({top: -window.innerHeight, behavior: 'smooth'});", null)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    webView.evaluateJavascript("window.scrollBy({top: window.innerHeight, behavior: 'smooth'});", null)
                    return true
                }
            }
        }

        return super.onKeyDown(keyCode, event)
    }
}
