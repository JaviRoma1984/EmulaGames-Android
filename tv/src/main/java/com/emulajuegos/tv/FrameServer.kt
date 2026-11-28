package com.emulajuegos.tv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import com.emulajuegos.tvlink.TvProtocol
import java.io.BufferedInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Servidor de la tele: acepta al móvil, lee sus mensajes y entrega los fotogramas ya descodificados.
 * Solo atiende a un móvil a la vez: si llega otro, se cierra el anterior.
 *
 * Todas las llamadas al [Listener] salen de hilos propios (no del hilo principal).
 */
class FrameServer(
    private val port: Int,
    /** Cómo se llama este aparato: es lo que el móvil enseña en su lista. */
    private val name: String,
    private val listener: Listener,
) {
    interface Listener {
        /** El móvil ha conectado y ha dicho qué juego manda. */
        fun onSender(hello: TvProtocol.Hello)

        /** Fotograma listo. El bitmap se reutiliza: hay que pintarlo ahora mismo, no guardarlo. */
        fun onFrame(frame: Bitmap)

        /** El móvil se ha ido (adiós o corte de la conexión). */
        fun onSenderGone()

        /** No se pudo abrir el puerto. */
        fun onError(message: String)
    }

    @Volatile private var running = false
    private var server: ServerSocket? = null
    private var current: Socket? = null
    private val lock = Any()

    fun start() {
        if (running) return
        running = true
        Thread({ acceptLoop() }, "emulanintendo-escucha").apply { isDaemon = true }.start()
    }

    fun stop() {
        running = false
        synchronized(lock) {
            current?.closeQuietly()
            current = null
        }
        server?.closeQuietly()
        server = null
    }

    private fun acceptLoop() {
        val socket = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(port))
            }
        } catch (e: IOException) {
            running = false
            listener.onError("No se pudo abrir el puerto $port (${e.message}). ¿Hay otra copia abierta?")
            return
        }
        server = socket
        while (running) {
            val client = try {
                socket.accept()
            } catch (e: IOException) {
                break // stop() cierra el servidor y acaba aquí
            }
            Thread({ serve(client) }, "emulanintendo-conexion").apply { isDaemon = true }.start()
        }
        socket.closeQuietly()
    }

    private fun serve(client: Socket) {
        try {
            client.tcpNoDelay = true
            client.receiveBufferSize = 256 * 1024
            client.soTimeout = INTRO_TIMEOUT_MS // quien conecta tiene que presentarse enseguida
            val input = BufferedInputStream(client.getInputStream(), 64 * 1024)
            val reader = TvProtocol.Reader(input)
            when (reader.intro()) {
                TvProtocol.Intro.PROBE -> {
                    // Solo pregunta «¿quién eres?» (la búsqueda por la red): se contesta y se cierra, sin
                    // molestar a quien esté mandando el juego.
                    TvProtocol.writeProbeReply(client.getOutputStream(), name)
                    return
                }
                TvProtocol.Intro.STREAM -> Unit
            }
            client.soTimeout = 0
            synchronized(lock) {
                current?.closeQuietly() // un móvil nuevo sustituye al anterior
                current = client
            }

            val options = BitmapFactory.Options().apply { inMutable = true }
            var reusable: Bitmap? = null
            var lastDraw = 0L
            while (true) {
                val message = reader.next()
                when (message.type) {
                    TvProtocol.TYPE_HELLO -> listener.onSender(TvProtocol.Hello.parse(message.payload))
                    TvProtocol.TYPE_FRAME -> {
                        // Si ya hay más datos esperando, este fotograma ya está viejo: se salta para no
                        // acumular retraso (pero se pinta alguno de vez en cuando aunque lleguen muy deprisa).
                        val now = SystemClock.elapsedRealtime()
                        if (input.available() > 0 && now - lastDraw < MAX_SKIP_MS) continue
                        val frame = decode(message.payload, options, reusable) ?: continue
                        reusable = frame
                        listener.onFrame(frame)
                        lastDraw = SystemClock.elapsedRealtime()
                    }
                    TvProtocol.TYPE_BYE -> break
                    else -> Unit // un tipo que esta versión no conoce: se ignora
                }
            }
        } catch (e: IOException) {
            // Corte normal: móvil apagado, juego cerrado, wifi caído...
        } finally {
            client.closeQuietly()
            val wasCurrent = synchronized(lock) {
                (current === client).also { if (it) current = null }
            }
            if (wasCurrent && running) listener.onSenderGone()
        }
    }

    private fun decode(jpeg: ByteArray, options: BitmapFactory.Options, reusable: Bitmap?): Bitmap? {
        options.inBitmap = reusable
        return try {
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)
        } catch (e: IllegalArgumentException) {
            // El tamaño no cabe en el bitmap que se reutilizaba: se vuelve a intentar con uno nuevo.
            options.inBitmap = null
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)
        }
    }

    private companion object {
        /** Como mucho este rato sin pintar aunque lleguen fotogramas más deprisa de lo que se descodifican. */
        const val MAX_SKIP_MS = 80L

        /** Tiempo para que quien conecta diga qué es (emisor o pregunta); si no, se cierra. */
        const val INTRO_TIMEOUT_MS = 3000
    }
}

private fun Socket.closeQuietly() {
    try {
        close()
    } catch (e: IOException) {
        // da igual
    }
}

private fun ServerSocket.closeQuietly() {
    try {
        close()
    } catch (e: IOException) {
        // da igual
    }
}
