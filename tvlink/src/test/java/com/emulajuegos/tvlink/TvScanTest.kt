package com.emulajuegos.tvlink

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket

class TvScanTest {

    private lateinit var server: ServerSocket
    private val port get() = server.localPort

    /** Una «tele» de pega: contesta a las preguntas con su nombre, y a quien manda el juego no le dice nada. */
    @Before
    fun startFakeTv() {
        server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        Thread {
            while (!server.isClosed) {
                val client = try {
                    server.accept()
                } catch (e: Exception) {
                    break
                }
                Thread {
                    try {
                        val reader = TvProtocol.Reader(client.getInputStream())
                        if (reader.intro() == TvProtocol.Intro.PROBE) {
                            TvProtocol.writeProbeReply(client.getOutputStream(), "Xiaomi Pad de prueba")
                        }
                    } catch (e: Exception) {
                        // una conexión que no es de EmulaNintendo: se cierra y ya
                    } finally {
                        client.close()
                    }
                }.start()
            }
        }.apply { isDaemon = true }.start()
    }

    @After
    fun stopFakeTv() {
        server.close()
    }

    @Test
    fun `la pregunta y la respuesta se entienden`() {
        val question = ByteArrayOutputStream().also { TvProtocol.writeProbe(it) }.toByteArray()
        assertEquals(TvProtocol.Intro.PROBE, TvProtocol.Reader(ByteArrayInputStream(question)).intro())

        val reply = ByteArrayOutputStream().also { TvProtocol.writeProbeReply(it, "Mi Box ñ") }.toByteArray()
        assertEquals("Mi Box ñ", TvProtocol.readProbeReply(ByteArrayInputStream(reply)))
    }

    @Test
    fun `un emisor del juego se sigue reconociendo como emisor`() {
        val bytes = ByteArrayOutputStream().also { TvProtocol.Writer(it).apply { header(); flush() } }.toByteArray()
        assertEquals(TvProtocol.Intro.STREAM, TvProtocol.Reader(ByteArrayInputStream(bytes)).intro())
    }

    @Test
    fun `quien contesta con otra cosa no vale`() {
        try {
            TvProtocol.readProbeReply(ByteArrayInputStream("HTTP/1.1 200 OK".toByteArray()))
            org.junit.Assert.fail("debía rechazarlo")
        } catch (e: java.io.IOException) {
            // bien
        }
    }

    @Test
    fun `probe encuentra la tele y trae su nombre`() {
        val found = TvScan.probe("127.0.0.1", port)
        assertNotNull(found)
        assertEquals("Xiaomi Pad de prueba", found!!.name)
        assertEquals("127.0.0.1", found.host)
        assertEquals(port, found.port)
    }

    @Test
    fun `probe devuelve null si ahi no hay nada`() {
        val free = ServerSocket(0).use { it.localPort } // un puerto libre
        assertNull(TvScan.probe("127.0.0.1", free, connectMs = 300))
    }

    @Test
    fun `scan encuentra solo las direcciones que contestan`() {
        val found = TvScan.scan(listOf("127.0.0.1", "127.0.0.2", "127.0.0.3"), port)
        assertEquals(1, found.size)
        assertEquals("127.0.0.1", found[0].host)
    }

    @Test
    fun `un dispositivo viejo que no contesta a la pregunta sale con nombre generico`() {
        // Servidor que acepta y cierra sin contestar (como la app de la tele antes de este cambio).
        val old = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        Thread {
            try {
                old.accept().close()
            } catch (e: Exception) {
            }
        }.apply { isDaemon = true }.start()
        val found = TvScan.probe("127.0.0.1", old.localPort)
        old.close()
        assertNotNull(found)
        assertTrue(found!!.name.startsWith("Tele "))
    }

    @Test
    fun `neighbours da las 254 direcciones de la red`() {
        val n = TvScan.neighbours("192.168.1.45")
        assertEquals(254, n.size)
        assertEquals("192.168.1.1", n.first())
        assertEquals("192.168.1.254", n.last())
        assertTrue(TvScan.neighbours("hola").isEmpty())
        assertTrue(TvScan.neighbours("1.2.3").isEmpty())
    }
}
