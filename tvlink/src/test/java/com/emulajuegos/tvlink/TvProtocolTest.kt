package com.emulajuegos.tvlink

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException

class TvProtocolTest {

    private fun roundTrip(write: (TvProtocol.Writer) -> Unit): TvProtocol.Reader {
        val bytes = ByteArrayOutputStream()
        val writer = TvProtocol.Writer(bytes)
        write(writer)
        writer.flush()
        return TvProtocol.Reader(ByteArrayInputStream(bytes.toByteArray()))
    }

    @Test
    fun `hello, fotogramas y adios llegan tal como salieron`() {
        val jpeg = ByteArray(1000) { (it % 251).toByte() }
        val reader = roundTrip {
            it.header()
            it.hello(TvProtocol.Hello("Super Mario Land 2", "gb", 480, 432))
            it.frame(jpeg, jpeg.size)
            it.frame(jpeg, 10) // solo los 10 primeros bytes del búfer
            it.bye()
        }
        reader.header()

        val hello = reader.next()
        assertEquals(TvProtocol.TYPE_HELLO, hello.type)
        val parsed = TvProtocol.Hello.parse(hello.payload)
        assertEquals("Super Mario Land 2", parsed.title)
        assertEquals("gb", parsed.console)
        assertEquals(480, parsed.width)
        assertEquals(432, parsed.height)

        val f1 = reader.next()
        assertEquals(TvProtocol.TYPE_FRAME, f1.type)
        assertArrayEquals(jpeg, f1.payload)

        val f2 = reader.next()
        assertEquals(10, f2.payload.size)
        assertArrayEquals(jpeg.copyOf(10), f2.payload)

        assertEquals(TvProtocol.TYPE_BYE, reader.next().type)
    }

    @Test
    fun `el titulo con tildes y simbolos se conserva`() {
        val hello = TvProtocol.Hello("Pokémon – Edición Amarilla ¡ñ!", "gbc", 480, 432)
        val parsed = TvProtocol.Hello.parse(hello.toBytes())
        assertEquals("Pokémon – Edición Amarilla ¡ñ!", parsed.title)
    }

    @Test
    fun `un titulo larguisimo se recorta y no rompe nada`() {
        val parsed = TvProtocol.Hello.parse(TvProtocol.Hello("x".repeat(100_000), "gb", 1, 1).toBytes())
        assertEquals(120, parsed.title.length)
    }

    @Test
    fun `una cabecera que no es de EmulaNintendo se rechaza`() {
        val reader = TvProtocol.Reader(ByteArrayInputStream("GET / HTTP/1.1\r\n".toByteArray()))
        try {
            reader.header()
            fail("debía rechazarla")
        } catch (e: IOException) {
            // bien
        }
    }

    @Test
    fun `una version distinta se rechaza`() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).apply {
            write("EMNT".toByteArray())
            writeByte(TvProtocol.VERSION + 1)
        }
        try {
            TvProtocol.Reader(ByteArrayInputStream(bytes.toByteArray())).header()
            fail("debía rechazarla")
        } catch (e: IOException) {
            // bien
        }
    }

    @Test
    fun `un mensaje enorme se rechaza antes de reservar memoria`() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).apply {
            writeByte(TvProtocol.TYPE_FRAME)
            writeInt(TvProtocol.MAX_PAYLOAD + 1)
        }
        try {
            TvProtocol.Reader(ByteArrayInputStream(bytes.toByteArray())).next()
            fail("debía rechazarlo")
        } catch (e: IOException) {
            // bien
        }
    }

    @Test
    fun `una longitud negativa se rechaza`() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).apply {
            writeByte(TvProtocol.TYPE_FRAME)
            writeInt(-5)
        }
        try {
            TvProtocol.Reader(ByteArrayInputStream(bytes.toByteArray())).next()
            fail("debía rechazarlo")
        } catch (e: IOException) {
            // bien
        }
    }

    @Test
    fun `si la conexion se corta a mitad de un mensaje sale EOFException`() {
        val bytes = ByteArrayOutputStream()
        val writer = TvProtocol.Writer(bytes)
        writer.frame(ByteArray(100), 100)
        writer.flush()
        val cut = bytes.toByteArray().copyOf(50) // llega solo la mitad
        try {
            TvProtocol.Reader(ByteArrayInputStream(cut)).next()
            fail("debía fallar")
        } catch (e: EOFException) {
            // bien: la app lo trata como «se cortó la conexión»
        }
    }

    // ------------------------------------------------------------------ dirección escrita a mano

    @Test
    fun `direccion sin puerto usa el puerto de siempre`() {
        val t = TvAddress.parse("192.168.1.37")
        assertNotNull(t)
        assertEquals("192.168.1.37", t!!.host)
        assertEquals(TvProtocol.DEFAULT_PORT, t.port)
    }

    @Test
    fun `direccion con puerto`() {
        val t = TvAddress.parse("10.0.0.5:4000")!!
        assertEquals("10.0.0.5", t.host)
        assertEquals(4000, t.port)
    }

    @Test
    fun `la coma del teclado numerico vale como punto y se ignoran espacios`() {
        val t = TvAddress.parse("  192,168,1,37 ")!!
        assertEquals("192.168.1.37", t.host)
    }

    @Test
    fun `ceros de sobra se normalizan`() {
        assertEquals("192.168.1.7", TvAddress.parse("192.168.001.007")!!.host)
    }

    @Test
    fun `direcciones invalidas se rechazan`() {
        assertNull(TvAddress.parse(""))
        assertNull(TvAddress.parse("hola"))
        assertNull(TvAddress.parse("192.168.1"))
        assertNull(TvAddress.parse("192.168.1.256"))
        assertNull(TvAddress.parse("192.168.1.1.1"))
        assertNull(TvAddress.parse("192.168.1.1:0"))
        assertNull(TvAddress.parse("192.168.1.1:70000"))
        assertNull(TvAddress.parse("192.168.1.1:"))
        assertNull(TvAddress.parse("tele.local"))
    }
}
