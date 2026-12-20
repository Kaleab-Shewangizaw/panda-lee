package com.kalx.sentinel.domain.model

import androidx.compose.runtime.Immutable

enum class ChargeStatus { CHARGING, DISCHARGING, FULL, NOT_CHARGING, UNKNOWN }
enum class PowerSource { AC, USB, WIRELESS, DOCK, NONE }
enum class BatteryHealth { GOOD, OVERHEAT, DEAD, OVER_VOLTAGE, COLD, FAILURE, UNKNOWN }

@Immutable
data class BatteryState(
    val levelPercent: Int,
    val status: ChargeStatus,
    val source: PowerSource,
    val temperatureC: Float?,
    val voltageMv: Int?,
    val health: BatteryHealth,
    val technology: String?,
) {
    val isCharging: Boolean get() = status == ChargeStatus.CHARGING || status == ChargeStatus.FULL
}

enum class Transport { WIFI, CELLULAR, ETHERNET, BLUETOOTH, OTHER, NONE }

@Immutable
data class NetworkState(
    val transport: Transport,
    /** Android verified this network actually reaches the internet. */
    val validated: Boolean,
    val metered: Boolean,
    val vpn: Boolean,
) {
    val connected: Boolean get() = transport != Transport.NONE

    companion object {
        val Disconnected = NetworkState(Transport.NONE, validated = false, metered = false, vpn = false)
    }
}

enum class RadioStatus { ON, OFF, TURNING_ON, TURNING_OFF, UNAVAILABLE }
