package com.kalx.sentinel.data.device

import android.content.Context
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import java.net.Inet4Address
import java.net.Inet6Address

@Immutable
data class DevStatus(
    val developerOptions: Boolean,
    val usbDebugging: Boolean,
    /** null when Android doesn't let apps read it. */
    val wirelessDebugging: Boolean?,
    val stayAwake: Boolean,
    val ipv4: List<String>,
    val ipv6: List<String>,
    val interfaceName: String?,
)

@Immutable
data class BuildInfo(
    val release: String,
    val sdk: Int,
    val securityPatch: String,
    val buildId: String,
    val fingerprint: String,
    val kernel: String,
    val abis: String,
    val vm: String,
)

/**
 * Developer-facing device state, read from public settings and the active
 * network's link properties. Event driven: a ContentObserver for the settings
 * and a network callback for addresses. No extra permissions (ACCESS_NETWORK_STATE
 * is already declared). Reads only; changing these is left to Android Settings.
 */
class DevStatusProvider(private val context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val resolver = context.contentResolver

    val buildInfo: BuildInfo by lazy {
        BuildInfo(
            release = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            buildId = Build.ID,
            fingerprint = Build.FINGERPRINT,
            kernel = System.getProperty("os.version").orEmpty(),
            abis = Build.SUPPORTED_ABIS.joinToString(),
            vm = "ART " + System.getProperty("java.vm.version").orEmpty(),
        )
    }

    fun current(): DevStatus {
        val link = cm.activeNetwork?.let { cm.getLinkProperties(it) }
        return read(link)
    }

    fun observe(): Flow<DevStatus> = callbackFlow {
        var link: LinkProperties? = cm.activeNetwork?.let { cm.getLinkProperties(it) }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(read(link))
            }
        }
        val netCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
                link = lp
                trySend(read(lp))
            }

            override fun onLost(network: Network) {
                link = null
                trySend(read(null))
            }
        }
        listOf(
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            Settings.Global.ADB_ENABLED,
            Settings.Global.STAY_ON_WHILE_PLUGGED_IN,
            ADB_WIFI,
        ).forEach { resolver.registerContentObserver(Settings.Global.getUriFor(it), false, observer) }
        cm.registerDefaultNetworkCallback(netCallback)
        trySend(read(link))
        awaitClose {
            resolver.unregisterContentObserver(observer)
            cm.unregisterNetworkCallback(netCallback)
        }
    }.conflate().distinctUntilChanged()

    private fun read(link: LinkProperties?): DevStatus {
        val addresses = link?.linkAddresses.orEmpty().map { it.address }
        return DevStatus(
            developerOptions = global(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) == 1,
            usbDebugging = global(Settings.Global.ADB_ENABLED) == 1,
            wirelessDebugging = global(ADB_WIFI)?.let { it == 1 },
            stayAwake = (global(Settings.Global.STAY_ON_WHILE_PLUGGED_IN) ?: 0) != 0,
            ipv4 = addresses.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress },
            ipv6 = addresses.filterIsInstance<Inet6Address>().filter { !it.isLinkLocalAddress }
                .mapNotNull { it.hostAddress?.substringBefore('%') },
            interfaceName = link?.interfaceName,
        )
    }

    /** Some keys are hidden from apps on newer Android: treat unreadable as unknown. */
    private fun global(key: String): Int? = try {
        Settings.Global.getInt(resolver, key)
    } catch (_: Settings.SettingNotFoundException) {
        0
    } catch (_: SecurityException) {
        null
    }

    private companion object {
        /** Hidden Settings.Global key for "Wireless debugging" (Android 11+). */
        const val ADB_WIFI = "adb_wifi_enabled"
    }
}
