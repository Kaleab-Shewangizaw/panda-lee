package com.kalx.sentinel.data.device

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.kalx.sentinel.domain.model.RadioStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Wi-Fi and Bluetooth *radio* on/off state (independent of whether a network is
 * connected). Both come from state-change broadcasts.
 *
 * Permissions:
 *  - Wi-Fi state: ACCESS_WIFI_STATE (install-time).
 *  - Bluetooth adapter state: no permission on Android 12+; legacy BLUETOOTH
 *    (install-time) on Android 10/11. We deliberately do NOT request the runtime
 *    BLUETOOTH_CONNECT permission: on/off state doesn't need it.
 */
class RadioMonitor(private val context: Context) {

    private val wifi = context.getSystemService(WifiManager::class.java)
    private val bluetooth: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun wifi(): Flow<RadioStatus> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(mapWifi(intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)))
            }
        }
        trySend(currentWifi())
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    fun bluetooth(): Flow<RadioStatus> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(mapBluetooth(intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)))
            }
        }
        trySend(currentBluetooth())
        if (bluetooth != null) {
            ContextCompat.registerReceiver(
                context, receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        awaitClose { if (bluetooth != null) context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    fun currentWifi(): RadioStatus =
        if (wifi == null) RadioStatus.UNAVAILABLE else mapWifi(wifi.wifiState)

    @Suppress("MissingPermission") // getState() needs no permission on API 31+, legacy BLUETOOTH below.
    fun currentBluetooth(): RadioStatus = try {
        bluetooth?.let { mapBluetooth(it.state) } ?: RadioStatus.UNAVAILABLE
    } catch (e: SecurityException) {
        RadioStatus.UNAVAILABLE
    }

    private fun mapWifi(state: Int) = when (state) {
        WifiManager.WIFI_STATE_ENABLED -> RadioStatus.ON
        WifiManager.WIFI_STATE_DISABLED -> RadioStatus.OFF
        WifiManager.WIFI_STATE_ENABLING -> RadioStatus.TURNING_ON
        WifiManager.WIFI_STATE_DISABLING -> RadioStatus.TURNING_OFF
        else -> RadioStatus.UNAVAILABLE
    }

    private fun mapBluetooth(state: Int) = when (state) {
        BluetoothAdapter.STATE_ON -> RadioStatus.ON
        BluetoothAdapter.STATE_OFF -> RadioStatus.OFF
        BluetoothAdapter.STATE_TURNING_ON -> RadioStatus.TURNING_ON
        BluetoothAdapter.STATE_TURNING_OFF -> RadioStatus.TURNING_OFF
        else -> RadioStatus.UNAVAILABLE
    }
}
