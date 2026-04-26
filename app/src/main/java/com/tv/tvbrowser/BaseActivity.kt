package com.tv.tvbrowser

import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

abstract class BaseActivity : AppCompatActivity() {

    private var progressContainer: LinearLayout? = null
    private var progressBar: ProgressBar? = null
    private var progressText: TextView? = null

    override fun setContentView(layoutResID: Int) {
        val rootFrameLayout = FrameLayout(this)
        layoutInflater.inflate(layoutResID, rootFrameLayout, true)

        val density = resources.displayMetrics.density
        val containerHeight = (60 * density).toInt() // 稍微增加高度以容纳文字

        progressContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xEE000000.toInt()) // 更深、更不透明的背景
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                containerHeight
            ).apply {
                gravity = Gravity.BOTTOM
            }
            isClickable = true // 消费点击事件，防止穿透
            isFocusable = true
            visibility = View.GONE
        }

        // 左侧进度区域：垂直布局包含进度条和文字
        val leftLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (16 * density).toInt()
                marginEnd = (16 * density).toInt()
            }
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (4 * density).toInt()
            )
            isIndeterminate = false
            max = 100
        }

        progressText = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (4 * density).toInt()
            }
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            text = "0%"
        }

        leftLayout.addView(progressBar)
        leftLayout.addView(progressText)

        // 右侧关闭按钮
        val closeButton = ImageView(this).apply {
            val size = (48 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = (8 * density).toInt()
            }
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setPadding((12 * density).toInt(), (12 * density).toInt(), (12 * density).toInt(), (12 * density).toInt())
            
            val outValue = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
            setBackgroundResource(outValue.resourceId)

            setOnClickListener {
                Toast.makeText(context, "停止搜索中...", Toast.LENGTH_SHORT).show()
                GlobalSearchManager.cancelSearch()
            }
        }

        progressContainer?.addView(leftLayout)
        progressContainer?.addView(closeButton)
        rootFrameLayout.addView(progressContainer)
        
        super.setContentView(rootFrameLayout)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeGlobalSearchProgress()
    }

    private fun observeGlobalSearchProgress() {
        lifecycleScope.launch {
            GlobalSearchManager.progress.collectLatest { progress ->
                progressContainer?.let {
                    if (progress >= 0) {
                        it.visibility = View.VISIBLE
                        it.bringToFront() // 确保在最顶层
                        progressBar?.progress = progress
                        progressText?.text = "$progress%"
                    } else {
                        it.visibility = View.GONE
                    }
                }
            }
        }
    }
}
