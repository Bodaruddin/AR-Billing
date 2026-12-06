package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.stateIn

class NetworkMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _systemOnline = MutableStateFlow(checkCurrentlyOnline())
    val systemOnline: StateFlow<Boolean> = _systemOnline.asStateFlow()

    private val _manualOfflineOverride = MutableStateFlow(false)
    val manualOfflineOverride: StateFlow<Boolean> = _manualOfflineOverride.asStateFlow()

    val isOnline: StateFlow<Boolean> = combine(_systemOnline, _manualOfflineOverride) { sys, forcedOffline ->
        sys && !forcedOffline
    }.stateIn(scope, SharingStarted.Eagerly, checkCurrentlyOnline())

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _systemOnline.value = checkCurrentlyOnline()
        }

        override fun onLost(network: Network) {
            _systemOnline.value = checkCurrentlyOnline()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _systemOnline.value = checkCurrentlyOnline()
        }
    }

    init {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            _systemOnline.value = checkCurrentlyOnline()
        }
    }

    fun setManualOfflineOverride(offline: Boolean) {
        _manualOfflineOverride.value = offline
    }

    private fun checkCurrentlyOnline(): Boolean {
        return try {
            val active = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }
}
