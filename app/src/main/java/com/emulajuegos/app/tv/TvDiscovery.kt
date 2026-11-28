package com.emulajuegos.app.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emulajuegos.tvlink.TvProtocol
import com.emulajuegos.tvlink.TvScan
import java.net.Inet4Address

/**
 * Busca en la red wifi los aparatos (tele, tablet) que tienen abierta la app «EmulaNintendo TV» y
 * deja la lista en [targets]. Lo hace de dos maneras a la vez, porque cada una falla en algunas redes:
 *  - los anuncios automáticos (NSD / mDNS), que salen en cuanto la app se abre;
 *  - recorrer la red: se pregunta a cada dirección de la wifi si ahí hay una app de la tele, sin
 *    depender de que el router deje pasar los anuncios.
 * Si aun así no sale, se puede escribir la dirección a mano.
 */
class TvDiscovery(context: Context) {

    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val lock = Any()
    private val pending = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private var listener: NsdManager.DiscoveryListener? = null
    private var scanThread: Thread? = null
    @Volatile private var generation = 0

    var targets by mutableStateOf<List<TvTarget>>(emptyList())
        private set

    /** Mientras la búsqueda por la red está en marcha (los anuncios siguen escuchándose después). */
    var searching by mutableStateOf(false)
        private set

    fun start() {
        if (listener != null || scanThread != null) return
        val gen = ++generation
        targets = emptyList()
        searching = true
        startAnnouncements()
        startScan(gen)
    }

    /** «Buscar otra vez». */
    fun refresh() {
        stop()
        start()
    }

    fun stop() {
        generation++
        searching = false
        stopAnnouncements()
        scanThread?.interrupt()
        scanThread = null
        synchronized(lock) {
            pending.clear()
            resolving = false
        }
    }

    // ------------------------------------------------------------------ recorrer la red

    private fun startScan(gen: Int) {
        val started = SystemClock.elapsedRealtime()
        scanThread = Thread({
            val found = try {
                TvScan.scanLocalNetworks()
            } catch (e: Exception) {
                emptyList()
            }
            if (gen != generation) return@Thread
            found.forEach { add(TvTarget(it.name, it.host, it.port)) }
            // Se da por terminada tras un mínimo de unos segundos: los anuncios automáticos pueden tardar.
            val rest = MIN_SEARCH_MS - (SystemClock.elapsedRealtime() - started)
            if (rest > 0) {
                try {
                    Thread.sleep(rest)
                } catch (e: InterruptedException) {
                    return@Thread
                }
            }
            if (gen == generation) searching = false
        }, "emulanintendo-busqueda-red").apply {
            isDaemon = true
            start()
        }
    }

    // ------------------------------------------------------------------ anuncios (NSD / mDNS)

    private fun startAnnouncements() {
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}

            override fun onServiceFound(info: NsdServiceInfo) {
                if (info.serviceType.contains("_emulanintendo")) enqueue(info)
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                synchronized(lock) { targets = targets.filterNot { it.name == info.serviceName } }
            }

            override fun onDiscoveryStopped(serviceType: String) {}

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                listener = null
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        listener = l
        try {
            nsd.discoverServices(TvProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l)
        } catch (e: Exception) {
            listener = null
        }
    }

    private fun stopAnnouncements() {
        val l = listener ?: return
        listener = null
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
                    // Un aparato puede dar varias direcciones (IPv4 e IPv6, en cualquier orden): se
                    // elige la IPv4, que es la que sirve en una wifi de casa.
                    val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        info.hostAddresses
                    } else {
                        listOfNotNull(info.host)
                    }
                    val ipv4 = addresses.filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
                    resolved(ipv4?.let { TvTarget(info.serviceName, it, info.port) })
                }
            })
        } catch (e: Exception) {
            resolved(null)
        }
    }

    private fun resolved(target: TvTarget?) {
        synchronized(lock) { resolving = false }
        if (target != null) add(target)
        resolveNext()
    }

    /** Añade una tele a la lista; si esa dirección ya estaba, se queda con el nombre más claro. */
    private fun add(target: TvTarget) {
        synchronized(lock) {
            val same = targets.firstOrNull { it.host == target.host && it.port == target.port }
            val keep = if (same != null && !same.name.startsWith("Tele ")) same else target
            targets = targets.filterNot { it.host == target.host && it.port == target.port } + keep
        }
    }

    private companion object {
        const val MIN_SEARCH_MS = 3000L
    }
}
