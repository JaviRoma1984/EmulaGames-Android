package com.emulajuegos.app.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emulajuegos.tvlink.TvProtocol
import java.net.Inet4Address

/**
 * Busca en la red wifi las teles que tienen abierta la app «EmulaNintendo TV» (NSD / mDNS) y deja
 * la lista en [targets]. Si la red no deja pasar estos anuncios la lista sale vacía y se puede
 * escribir la dirección a mano.
 */
class TvDiscovery(context: Context) {

    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val lock = Any()
    private val pending = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private var listener: NsdManager.DiscoveryListener? = null

    var targets by mutableStateOf<List<TvTarget>>(emptyList())
        private set

    /** Mientras la búsqueda está en marcha. */
    var searching by mutableStateOf(false)
        private set

    fun start() {
        if (listener != null) return
        targets = emptyList()
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                searching = true
            }

            override fun onServiceFound(info: NsdServiceInfo) {
                if (info.serviceType.contains("_emulanintendo")) enqueue(info)
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                synchronized(lock) { targets = targets.filterNot { it.name == info.serviceName } }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                searching = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                searching = false
                listener = null
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        listener = l
        try {
            nsd.discoverServices(TvProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l)
            searching = true
        } catch (e: Exception) {
            searching = false
            listener = null
        }
    }

    fun stop() {
        val l = listener ?: return
        listener = null
        searching = false
        synchronized(lock) { pending.clear() }
        try {
            nsd.stopServiceDiscovery(l)
        } catch (e: Exception) {
            // ya estaba parada
        }
    }

    // Android resuelve los servicios de uno en uno: se encolan.
    private fun enqueue(info: NsdServiceInfo) {
        synchronized(lock) { pending.addLast(info) }
        resolveNext()
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        val next = synchronized(lock) {
            if (resolving || pending.isEmpty()) return
            resolving = true
            pending.removeFirst()
        }
        try {
            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = resolved(null)

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val address = info.host as? Inet4Address // solo IPv4: las direcciones locales IPv6 dan problemas
                    resolved(address?.hostAddress?.let { TvTarget(info.serviceName, it, info.port) })
                }
            })
        } catch (e: Exception) {
            resolved(null)
        }
    }

    private fun resolved(target: TvTarget?) {
        synchronized(lock) {
            resolving = false
            if (target != null && listener != null) {
                targets = targets.filterNot { it.name == target.name } + target
            }
        }
        resolveNext()
    }
}
