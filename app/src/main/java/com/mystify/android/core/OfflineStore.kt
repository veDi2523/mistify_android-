package com.mystify.android.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tracks live network connectivity for automatic offline mode detection. */
class OfflineMonitor(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val _isOffline = MutableStateFlow(!hasInternet())
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOffline.value = false
        }

        override fun onLost(network: Network) {
            _isOffline.value = !hasInternet()
        }
    }

    init {
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    private fun hasInternet(): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun release() {
        runCatching { cm.unregisterNetworkCallback(callback) }
    }
}
