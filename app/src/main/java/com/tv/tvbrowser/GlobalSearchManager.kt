package com.tv.tvbrowser

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object GlobalSearchManager {
    private val _progress = MutableStateFlow(-1) // -1 表示隐藏
    val progress = _progress.asStateFlow()

    private val _isCancelled = MutableStateFlow(false)
    val isCancelled = _isCancelled.asStateFlow()

    private var _isBusy = false

    fun startSearch() {
        _isBusy = true
        _isCancelled.value = false
        _progress.value = 0
    }

    fun updateProgress(value: Int) {
        if (_isBusy) {
            _progress.value = value
        }
    }

    fun finishSearch() {
        _progress.value = -1
        _isCancelled.value = false
        _isBusy = false
    }

    fun cancelSearch() {
        _isCancelled.value = true
        _progress.value = -1 // 立即隐藏进度条
    }

    fun isSearching(): Boolean = _isBusy
}
