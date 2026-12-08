package com.better.nothing.music.vizualizer.updater

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppUpdateAndStatsManager(private val context: Context) {
    private val _isShowingStats = MutableStateFlow(false)
    val isShowingStats: StateFlow<Boolean> = _isShowingStats.asStateFlow()

    private val _isShowingAppBlacklist = MutableStateFlow(false)
    val isShowingAppBlacklist: StateFlow<Boolean> = _isShowingAppBlacklist.asStateFlow()

    fun showStats() {
        _isShowingStats.value = true
    }

    fun hideStats() {
        _isShowingStats.value = false
    }

    fun showAppBlacklist() {
        _isShowingAppBlacklist.value = true
    }

    fun hideAppBlacklist() {
        _isShowingAppBlacklist.value = false
    }
}
