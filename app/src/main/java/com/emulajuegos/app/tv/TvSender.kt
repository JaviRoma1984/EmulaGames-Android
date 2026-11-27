package com.emulajuegos.app.tv

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emulajuegos.tvlink.TvProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

/** Una tele a la que se puede mandar el juego. */
data class TvTarget(val name: String, val host: String, val port: Int) {
    /** Para recordarla entre partidas. */
    fun toPref(): String = "$name\t$host\t$port"

    companion object {
        fun fromPref(text: String?): TvTarget? {
            val parts = text?.split('\t') ?: return null
            if (parts.size != 3) return null
            val port = parts[2].toIntOrNull() ?: return null
            return TvTarget(parts[0], parts[1], port)
        }
    }
}

/** ByteArrayOutputStream que deja leer su búfer sin copiarlo (hay un fotograma cada ~33 ms). */
private class FrameBuffer(size: Int) : ByteArrayOutputStream(size) {
    fun buffer(): ByteArray = buf
}

/**
 * Manda la pantalla del juego a la app de la tele por la red wifi: ~30 fotogramas por segundo, cada
 * uno copiado de la pantalla del juego ([grab]), comprimido en JPEG y enviado por TCP (ver
 * [TvProtocol]). Solo viaja la imagen; el sonido sigue saliendo por el móvil.
 *
 * Si la tele no puede con el ritmo, el propio TCP frena el bucle: siempre se manda la imagen más
 * reciente, nunca se acumulan fotogramas viejos.
 */
class TvSender(
    private val scope: CoroutineScope,
    private val title: String,
    private val consoleId: String,
    /** Ancho y alto actuales de la pantalla del juego en el móvil (null si aún no existe). */
    private val viewSize: () -> Pair<Int, Int>?,
    /** Copia la pantalla del juego en el bitmap; false si ahora no se puede (app en segundo plano...). */
    private val grab: suspend (Bitmap) -> Boolean,
) {
    enum class Phase { OFF, CONNECTING, SENDING }

    var phase by mutableStateOf(Phase.OFF)
        private set

    /** La tele a la que se envía (o a la que se envió por última vez). */
    var target by mutableStateOf<TvTarget?>(null)
        private set

    /** Por qué falló el último intento (null si no hay fallo). */
    var error by mutableStateOf<String?>(null)
        private set

    val active: Boolean get() = phase != Phase.OFF

    private var job: Job? = null
    @Volatile private var socket: Socket? = null
    @Volatile private var generation = 0

    fun start(tv: TvTarget) {
        stop()
        error = null
        target = tv
        phase = Phase.CONNECTING
        val gen = ++generation
        job = scope.launch(Dispatchers.IO) { run(tv, gen) }
    }

    fun stop() {
        generation++ // lo que haga el envío anterior al terminar ya no cuenta
        val running = job
        job = null
        try {
            socket?.close() // desbloquea cualquier escritura que esté esperando a la tele
        } catch (e: IOException) {
            // da igual
        }
        running?.cancel()
        phase = Phase.OFF
    }

    private fun setPhase(gen: Int, value: Phase) {
        if (gen == generation) phase = value
    }

    private fun fail(gen: Int, message: String) {
        if (gen == generation) {
            error = message
            phase = Phase.OFF
        }
    }

    private suspend fun run(tv: TvTarget, gen: Int) {
        val sock = Socket()
        socket = sock
        var connected = false
        try {
            sock.tcpNoDelay = true
            sock.sendBufferSize = 64 * 1024 // poco búfer: así el retraso nunca pasa de un par de fotogramas
            sock.connect(InetSocketAddress(tv.host, tv.port), CONNECT_TIMEOUT_MS)
            connected = true

            // Tamaño de la imagen: ancho fijo y alto con la proporción de la pantalla del juego.
            var size = viewSize()
            var tries = 0
            while (size == null && tries++ < 40) {
                delay(50)
                size = viewSize()
            }
            if (size == null) throw IOException("La pantalla del juego no está lista")
            val width = IMAGE_WIDTH
            val height = (width.toFloat() * size.second / size.first).roundToInt().coerceAtLeast(2)

            val out = TvProtocol.Writer(BufferedOutputStream(sock.getOutputStream(), 64 * 1024))
            out.header()
            out.hello(TvProtocol.Hello(title, consoleId, width, height))
            out.flush()
            setPhase(gen, Phase.SENDING)

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val jpeg = FrameBuffer(64 * 1024)
            try {
                while (currentCoroutineContext().isActive) {
                    val started = SystemClock.elapsedRealtime()
                    val ok = grab(bitmap)
                    if (ok) {
                        jpeg.reset()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, jpeg)
                        out.frame(jpeg.buffer(), jpeg.size())
                        out.flush()
                    }
                    val spent = SystemClock.elapsedRealtime() - started
                    delay(if (ok) (FRAME_MS - spent).coerceAtLeast(1) else IDLE_MS)
                }
            } finally {
                bitmap.recycle()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            fail(
                gen,
                if (connected) "Se perdió la conexión con la tele"
                else "No se pudo conectar con la tele (${tv.host}). ¿Está abierta «EmulaNintendo TV» y en la misma wifi?",
            )
        } finally {
            try {
                sock.close()
            } catch (e: IOException) {
                // da igual
            }
            if (socket === sock) socket = null
            setPhase(gen, Phase.OFF)
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 4000
        const val IMAGE_WIDTH = 480
        const val JPEG_QUALITY = 85
        const val FRAME_MS = 33L // ~30 fotogramas por segundo
        const val IDLE_MS = 100L // si ahora no se puede copiar la pantalla (app en segundo plano), se reintenta
    }
}
