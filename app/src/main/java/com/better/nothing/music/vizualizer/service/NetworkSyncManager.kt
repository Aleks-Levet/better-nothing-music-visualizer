package com.better.nothing.music.vizualizer.service

import android.content.Context
import com.better.nothing.music.vizualizer.logic.UdpNetworkSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkSyncManager(private val context: Context) {
    private val _isShowingHostPicker = MutableStateFlow(false)
    val isShowingHostPicker: StateFlow<Boolean> = _isShowingHostPicker.asStateFlow()

    fun showHostPicker() {
        _isShowingHostPicker.value = true
    }

    fun hideHostPicker() {
        _isShowingHostPicker.value = false
    }

    fun startDiscovery() {
        // Network sync discovery logic delegation
    }

    fun connectToHost(host: UdpNetworkSync.HostInfo) {
        // Connect to host logic delegation
    }
}
