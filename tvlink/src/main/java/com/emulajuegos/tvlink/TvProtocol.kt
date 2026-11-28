package com.emulajuegos.tvlink

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Protocolo entre el móvil (emisor) y la app de la tele (receptor). Va por TCP en la red local y
 * solo en un sentido: el móvil manda, la tele escucha. Solo viaja la IMAGEN del juego (el sonido
 * sigue saliendo por el móvil).
 *
 *  - Al conectar, el emisor escribe la cabecera: "EMNT" + 1 byte de versión.
 *  - Después, mensajes: [tipo: 1 byte][longitud: 4 bytes][contenido].
 *      HELLO (1): título y consola del juego y tamaño de la imagen (una vez, al empezar).
 *      FRAME (2): un fotograma, en JPEG.
 *      BYE   (3): el emisor termina (vacío).
 *    Un receptor ignora los tipos que no conoce.
 */
object TvProtocol {
    /** Tipo de servicio que la app de la tele anuncia en la red (NSD / mDNS) para que el móvil la encuentre. */
    const val SERVICE_TYPE = "_emulanintendo._tcp."

    /** Puerto en el que escucha la app de la tele. */
    const val DEFAULT_PORT = 38650

    const val VERSION = 1

    /** Máximo de un mensaje: protege al receptor de datos que no son de este protocolo. */
    const val MAX_PAYLOAD = 4 * 1024 * 1024

    const val TYPE_HELLO = 1
    const val TYPE_FRAME = 2
    const val TYPE_BYE = 3

    private val MAGIC = byteArrayOf('E'.code.toByte(), 'M'.code.toByte(), 'N'.code.toByte(), 'T'.code.toByte())
    private val MAGIC_PROBE = byteArrayOf('E'.code.toByte(), 'M'.code.toByte(), 'N'.code.toByte(), 'Q'.code.toByte())
    private val MAGIC_REPLY = byteArrayOf('E'.code.toByte(), 'M'.code.toByte(), 'N'.code.toByte(), 'R'.code.toByte())

    /** Lo primero que dice quien conecta: va a mandar el juego, o solo pregunta «¿hay una tele ahí?». */
    enum class Intro { STREAM, PROBE }

    /** La pregunta «¿hay una app de la tele ahí?»: así se encuentran los aparatos recorriendo la red. */
    fun writeProbe(out: OutputStream) {
        DataOutputStream(out).apply {
            write(MAGIC_PROBE)
            writeByte(VERSION)
            flush()
        }
    }

    /** La respuesta de la app de la tele a esa pregunta: cómo se llama el aparato. */
    fun writeProbeReply(out: OutputStream, name: String) {
        DataOutputStream(out).apply {
            write(MAGIC_REPLY)
            writeByte(VERSION)
            writeUTF(name.take(60))
            flush()
        }
    }

    /** Lee la respuesta; lanza [IOException] si lo que contesta no es la app de la tele de EmulaNintendo. */
    fun readProbeReply(input: InputStream): String {
        val data = DataInputStream(input)
        val magic = ByteArray(MAGIC_REPLY.size)
        data.readFully(magic)
        if (!magic.contentEquals(MAGIC_REPLY)) throw IOException("No es la app de la tele de EmulaNintendo")
        val version = data.readUnsignedByte()
        if (version != VERSION) throw IOException("Versión del protocolo no compatible: $version (esta app usa la $VERSION)")
        return data.readUTF()
    }

    /** Datos del juego que se envía: la tele los enseña un momento al empezar. */
    class Hello(val title: String, val console: String, val width: Int, val height: Int) {
        fun toBytes(): ByteArray {
            val bytes = ByteArrayOutputStream()
            DataOutputStream(bytes).apply {
                writeUTF(title.take(120))
                writeUTF(console.take(40))
                writeInt(width)
                writeInt(height)
            }
            return bytes.toByteArray()
        }

        companion object {
            fun parse(payload: ByteArray): Hello {
                val input = DataInputStream(ByteArrayInputStream(payload))
                return Hello(input.readUTF(), input.readUTF(), input.readInt(), input.readInt())
            }
        }
    }

    class Message(val type: Int, val payload: ByteArray)

    /** Escribe mensajes. Conviene darle un flujo con búfer y llamar a [flush] tras cada mensaje. */
    class Writer(out: OutputStream) {
        private val data = DataOutputStream(out)

        fun header() {
            data.write(MAGIC)
            data.writeByte(VERSION)
        }

        fun hello(hello: Hello) {
            val bytes = hello.toBytes()
            message(TYPE_HELLO, bytes, bytes.size)
        }

        /** Un fotograma JPEG: los primeros [length] bytes de [jpeg]. */
        fun frame(jpeg: ByteArray, length: Int) = message(TYPE_FRAME, jpeg, length)

        fun bye() = message(TYPE_BYE, ByteArray(0), 0)

        fun flush() = data.flush()

        private fun message(type: Int, payload: ByteArray, length: Int) {
            data.writeByte(type)
            data.writeInt(length)
            data.write(payload, 0, length)
        }
    }

    /** Lee mensajes. Un corte de la conexión sale como [java.io.EOFException] (es una [IOException]). */
    class Reader(input: InputStream) {
        private val data = DataInputStream(input)

        /**
         * Lee cómo se presenta quien conecta: un emisor que va a mandar el juego ([Intro.STREAM]) o alguien
         * que solo pregunta ([Intro.PROBE]). Lanza [IOException] si no es de EmulaNintendo.
         */
        fun intro(): Intro {
            val magic = ByteArray(MAGIC.size)
            data.readFully(magic)
            val kind = when {
                magic.contentEquals(MAGIC) -> Intro.STREAM
                magic.contentEquals(MAGIC_PROBE) -> Intro.PROBE
                else -> throw IOException("No es un emisor de EmulaNintendo")
            }
            val version = data.readUnsignedByte()
            if (version != VERSION) throw IOException("Versión del protocolo no compatible: $version (esta app usa la $VERSION)")
            return kind
        }

        /** Comprueba la cabecera de un emisor; lanza [IOException] si quien conecta no lo es. */
        fun header() {
            if (intro() != Intro.STREAM) throw IOException("Se esperaba un emisor, no una pregunta")
        }

        fun next(): Message {
            val type = data.readUnsignedByte()
            val length = data.readInt()
            if (length < 0 || length > MAX_PAYLOAD) throw IOException("Mensaje demasiado grande: $length bytes")
            val payload = ByteArray(length)
            data.readFully(payload)
            return Message(type, payload)
        }
    }
}

/** Dirección de la tele escrita a mano: «192.168.1.37» o «192.168.1.37:38650». */
object TvAddress {
    class Target(val host: String, val port: Int)

    private val pattern = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})(?::(\\d{1,5}))?$")

    /**
     * Devuelve la dirección o null si no vale. Acepta la coma en lugar del punto (el teclado numérico
     * en español pone coma) y espacios sobrantes.
     */
    fun parse(text: String): Target? {
        val clean = text.trim().replace(',', '.').replace(" ", "")
        val m = pattern.matchEntire(clean) ?: return null
        val octets = (1..4).map { m.groupValues[it].toInt() }
        if (octets.any { it > 255 }) return null
        val port = m.groupValues[5].takeIf { it.isNotEmpty() }?.toInt() ?: TvProtocol.DEFAULT_PORT
        if (port !in 1..65535) return null
        return Target(octets.joinToString("."), port)
    }
}
