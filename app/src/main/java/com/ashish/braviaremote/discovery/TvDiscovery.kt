package com.ashish.braviaremote.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

data class DiscoveredTv(val name: String, val host: String, val port: Int)

/**
 * Auto-discovers Android TV / Google TV devices on the local Wi-Fi via mDNS (_androidtvremote2._tcp.).
 */
class TvDiscovery(context: Context) {
    companion object {
        private const val SERVICE_TYPE = "_androidtvremote2._tcp."
    }

    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val resolveExecutor = Executors.newSingleThreadExecutor()

    private val _devices = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val devices: StateFlow<List<DiscoveredTv>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var lock: WifiManager.MulticastLock? = null
    private var listener: NsdManager.DiscoveryListener? = null

    fun start() {
        if (_scanning.value) return
        _devices.value = emptyList()
        lock = wifi.createMulticastLock("bravia_mdns").apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }

        val dl = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _scanning.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    runCatching {
                        nsd.registerServiceInfoCallback(service, resolveExecutor, object : NsdManager.ServiceInfoCallback {
                            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                            override fun onServiceUpdated(info: NsdServiceInfo) {
                                addResolved(info)
                                runCatching { nsd.unregisterServiceInfoCallback(this) }
                            }
                            override fun onServiceLost() = Unit
                            override fun onServiceInfoCallbackUnregistered() = Unit
                        })
                    }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching {
                        nsd.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) = addResolved(info)
                        })
                    }
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) = Unit

            override fun onDiscoveryStopped(serviceType: String) {
                _scanning.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _scanning.value = false
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _scanning.value = false
            }
        }
        listener = dl
        runCatching { nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, dl) }
    }

    private fun addResolved(info: NsdServiceInfo) {
        val host = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            info.hostAddresses.firstOrNull { it.address.size == 4 }?.hostAddress
        } else {
            @Suppress("DEPRECATION")
            info.host?.hostAddress
        } ?: return

        val tv = DiscoveredTv(
            name = info.serviceName ?: "Android TV",
            host = host,
            port = info.port
        )
        _devices.update { list ->
            if (list.any { it.host == tv.host }) list else list + tv
        }
    }

    fun stop() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
        runCatching { lock?.release() }
        lock = null
        _scanning.value = false
    }
}
