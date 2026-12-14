package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.logic.UdpNetworkSync
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun MainViewModel.setBroadcastEnabled(enabled: Boolean, fromService: Boolean = false) {
    if (_broadcastEnabled.value == enabled) return
    _broadcastEnabled.value = enabled
    if (!fromService) {
        MainActivity.serviceStatic?.setBroadcastEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("broadcast_enabled", enabled) }
        }
    }
    checkAnyOutputSelected()
}

fun MainViewModel.startDiscovery() {
    _isDiscovering.value = true
    _discoveredHosts.value = emptyList()
    MainActivity.serviceStatic?.discoverHosts { hostObj ->
        val host = hostObj as? UdpNetworkSync.HostInfo ?: return@discoverHosts
        val current = _discoveredHosts.value.toMutableList()
        if (!current.any { it.ip == host.ip }) {
            current.add(host)
            _discoveredHosts.value = current
        }
        return@discoverHosts
    }
    viewModelScope.launch {
        delay(5000)
        _isDiscovering.value = false
    }
}

fun MainViewModel.connectToHost(host: UdpNetworkSync.HostInfo) {
    _selectedHost.value = host
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit {
                putString("network_host_ip", host.ip)
                putInt("network_host_port", host.port)
                putString("capture_source", AudioCaptureService.CaptureSource.NETWORK.name)
            }
    }
    val s = MainActivity.serviceStatic
    if (s != null) {
        s.connectUdp(host.ip, host.port)
    } else {
        setCaptureSource(AudioCaptureService.CaptureSource.NETWORK)
    }
}

fun MainViewModel.showHostPicker() {
    startDiscovery()
    _isShowingHostPicker.value = true
}

fun MainViewModel.hideHostPicker() {
    _isShowingHostPicker.value = false
}
