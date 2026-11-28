package com.emulajuegos.tvlink

import java.io.BufferedOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Búsqueda de la app de la tele recorriendo la red local: se prueba, aparato a aparato, si algo
 * contesta en el puerto de la app. Es el respaldo de los anuncios automáticos (NSD / mDNS), que
 * algunos routers no dejan pasar: no depende de ellos y además da el nombre del aparato.
 */
object TvScan {

    class Found(val name: String, val host: String, val port: Int)

    /** Direcciones IPv4 privadas de este aparato (wifi, punto de acceso...), de la red doméstica. */
    fun localIpv4(): List<String> = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.interfaceAddresses }
            .mapNotNull { it.address as? Inet4Address }
            .filter { it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
            .distinct()
    } catch (e: Exception) {
        emptyList()
    }

    /** Las 254 direcciones de la misma red (/24) que [ip]: «192.168.1.45» -> 192.168.1.1 ... 192.168.1.254. */
    fun neighbours(ip: String): List<String> {
        val parts = ip.split('.')
        if (parts.size != 4 || parts.any { it.toIntOrNull() == null }) return emptyList()
        val base = parts.take(3).joinToString(".")
        return (1..254).map { "$base.$it" }
    }

    /**
     * Pregunta a un solo aparato. Devuelve null si ahí no contesta nadie en [port]. Si conecta pero
     * no entiende la pregunta (una versión vieja de la app de la tele) se da por válido con un
     * nombre genérico, porque en ese puerto solo escucha esta app.
     */
    fun probe(host: String, port: Int, connectMs: Int = 400, replyMs: Int = 800): Found? {
        val socket = Socket()
        return try {
            socket.connect(InetSocketAddress(host, port), connectMs)
            socket.soTimeout = replyMs
            socket.tcpNoDelay = true
            val out = BufferedOutputStream(socket.getOutputStream())
            TvProtocol.writeProbe(out)
            out.flush()
            val name = try {
                TvProtocol.readProbeReply(socket.getInputStream())
            } catch (e: IOException) {
                null
            }
            Found(name?.takeIf { it.isNotBlank() } ?: "Tele $host", host, port)
        } catch (e: IOException) {
            null
        } finally {
            try {
                socket.close()
            } catch (e: IOException) {
                // da igual
            }
        }
    }

    /** Pregunta a todas las [hosts] a la vez (con [parallelism] hilos) y devuelve las que contestan. */
    fun scan(hosts: List<String>, port: Int, parallelism: Int = 48): List<Found> {
        if (hosts.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(parallelism.coerceIn(1, hosts.size)) { r ->
            Thread(r, "emulanintendo-busqueda").apply { isDaemon = true }
        }
        return try {
            val jobs = hosts.map { host -> pool.submit<Found?> { probe(host, port) } }
            jobs.mapNotNull { job ->
                try {
                    job.get(10, TimeUnit.SECONDS)
                } catch (e: Exception) {
                    null
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    /** Busca en todas las redes locales de este aparato. */
    fun scanLocalNetworks(port: Int = TvProtocol.DEFAULT_PORT): List<Found> =
        scan(localIpv4().flatMap { neighbours(it) }.distinct(), port)
}
