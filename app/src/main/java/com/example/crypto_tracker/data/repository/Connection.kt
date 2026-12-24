package com.example.crypto_tracker.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Whether the device has a working internet connection: the current state first, then every change. */
fun connectionState(context: Context): Flow<Boolean> = callbackFlow {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.isWorking())
        }

        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    trySend(manager.getNetworkCapabilities(manager.activeNetwork)?.isWorking() ?: false)
    manager.registerDefaultNetworkCallback(callback)
    awaitClose { manager.unregisterNetworkCallback(callback) }
}.distinctUntilChanged()

private fun NetworkCapabilities.isWorking() = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
