package com.kalx.sentinel.data.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.kalx.sentinel.domain.model.NetworkState
import com.kalx.sentinel.domain.model.Transport
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Observes the *default* network (the one apps actually use) via
 * ConnectivityManager.registerDefaultNetworkCallback. Event-driven, no polling.
 * Requires only ACCESS_NETWORK_STATE (install-time permission).
 *
 * "validated" means Android itself confirmed internet reachability, which is the
 * honest definition of ONLINE (a Wi-Fi with a captive portal is connected but
 * not validated).
 */
class ConnectivityMonitor(context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    fun observe(): Flow<NetworkState> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.toState())
            }

            override fun onLost(network: Network) {
                trySend(NetworkState.Disconnected)
            }
        }
        trySend(current())
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    fun current(): NetworkState {
        val network = cm.activeNetwork ?: return NetworkState.Disconnected
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkState.Disconnected
        return caps.toState()
    }

    private fun NetworkCapabilities.toState(): NetworkState {
        val transport = when {
            hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Transport.WIFI
            hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Transport.CELLULAR
            hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Transport.ETHERNET
            hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> Transport.BLUETOOTH
            else -> Transport.OTHER
        }
        return NetworkState(
            transport = transport,
            validated = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            metered = !hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            vpn = hasTransport(NetworkCapabilities.TRANSPORT_VPN),
        )
    }
}
