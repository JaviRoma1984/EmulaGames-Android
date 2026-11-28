package com.emulajuegos.tv

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.emulajuegos.tvlink.TvProtocol
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlin.math.min

/**
 * Única pantalla de la app de la tele. Mientras no haya móvil conectado enseña cómo conectarse (y la
 * dirección IP por si hay que escribirla); cuando llega el juego lo pinta a pantalla completa,
 * con barras negras si la proporción no coincide con la de la tele.
 *
 * Solo escucha mientras la pantalla está abierta: al salir (atrás / inicio) deja de anunciarse.
 */
class ReceiverActivity : Activity(), FrameServer.Listener {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var surface: SurfaceView
    private lateinit var waiting: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var addressText: TextView
    private lateinit var titleChip: TextView

    private var server: FrameServer? = null
    private var announcer: TvAnnouncer? = null

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val drawLock = Any()
    @Volatile private var surfaceReady = false
    @Volatile private var receiving = false
    private val hideChip = Runnable { titleChip.visibility = View.GONE }

    /** Cómo se llama este aparato para el usuario («Xiaomi Pad 6», «Mi Box»...): lo que sale en la lista del móvil. */
    private val deviceName: String by lazy {
        (try {
            Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME)
        } catch (e: Exception) {
            null
        })?.takeIf { it.isNotBlank() } ?: Build.MODEL
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        surface = SurfaceView(this).also { view ->
            view.holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) {
                    surfaceReady = true
                }

                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

                override fun surfaceDestroyed(holder: SurfaceHolder) {
                    surfaceReady = false
                }
            })
        }
        root.addView(surface, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // Pantalla de espera: título, estado, cómo conectar y la dirección IP.
        waiting = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(64), dp(40), dp(64), dp(40))
        }
        waiting.addView(label("EmulaNintendo TV", 46f, Color.WHITE, bold = true))
        statusText = label("Esperando al móvil…", 28f, 0xFFB7BCD6.toInt()).also {
            (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(18)
        }
        waiting.addView(statusText)
        waiting.addView(
            label(
                "En el móvil: abre un juego, pulsa el menú de tres puntos y elige «Enviar a la tele».\n" +
                    "El móvil y la tele tienen que estar en la misma red wifi.",
                21f, 0xFF8B91AC.toInt(),
            ).also { (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(26) },
        )
        addressText = label("", 19f, 0xFF8B91AC.toInt()).also {
            (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(22)
        }
        waiting.addView(addressText)
        root.addView(waiting, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        // Rótulo con el juego, un momento al empezar a recibir.
        titleChip = label("", 22f, Color.WHITE).apply {
            visibility = View.GONE
            setBackgroundColor(0xAA000000.toInt())
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        root.addView(
            titleChip,
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                setMargins(dp(48), dp(36), 0, 0)
            },
        )

        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        receiving = false
        showWaiting("Esperando al móvil…")
        addressText.text = describeAddresses()
        server = FrameServer(TvProtocol.DEFAULT_PORT, deviceName, this).also { it.start() }
        announcer = TvAnnouncer(this, TvProtocol.DEFAULT_PORT, deviceName).also { it.start() }
    }

    override fun onStop() {
        server?.stop()
        server = null
        announcer?.stop()
        announcer = null
        ui.removeCallbacks(hideChip)
        super.onStop()
    }

    // ------------------------------------------------------------------ FrameServer.Listener

    override fun onSender(hello: TvProtocol.Hello) {
        ui.post {
            titleChip.text = "${hello.title} · ${consoleName(hello.console)}"
            titleChip.visibility = View.VISIBLE
            ui.removeCallbacks(hideChip)
            ui.postDelayed(hideChip, 5000)
            statusText.text = "Recibiendo el juego…"
        }
    }

    override fun onFrame(frame: Bitmap) {
        if (!surfaceReady) return
        draw(frame)
        if (!receiving) {
            receiving = true
            ui.post { waiting.visibility = View.GONE }
        }
    }

    override fun onSenderGone() {
        receiving = false
        ui.post {
            clear()
            ui.removeCallbacks(hideChip)
            titleChip.visibility = View.GONE
            showWaiting("El móvil se desconectó. Esperando…")
        }
    }

    override fun onError(message: String) {
        ui.post { showWaiting(message) }
    }

    // ------------------------------------------------------------------ pintar

    private fun draw(frame: Bitmap) {
        synchronized(drawLock) {
            val holder = surface.holder
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (e: Exception) {
                null
            } ?: return
            try {
                canvas.drawColor(Color.BLACK)
                val cw = canvas.width.toFloat()
                val ch = canvas.height.toFloat()
                val scale = min(cw / frame.width, ch / frame.height)
                val w = frame.width * scale
                val h = frame.height * scale
                dst.set((cw - w) / 2f, (ch - h) / 2f, (cw + w) / 2f, (ch + h) / 2f)
                canvas.drawBitmap(frame, null, dst, paint)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    /** Deja la pantalla en negro. */
    private fun clear() {
        if (!surfaceReady) return
        synchronized(drawLock) {
            val holder = surface.holder
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (e: Exception) {
                null
            } ?: return
            try {
                canvas.drawColor(Color.BLACK)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    // ------------------------------------------------------------------ interfaz

    private fun showWaiting(status: String) {
        statusText.text = status
        waiting.visibility = View.VISIBLE
    }

    private fun label(text: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun consoleName(id: String): String = when (id) {
        "gb" -> "Game Boy"
        "gbc" -> "Game Boy Color"
        "gba" -> "Game Boy Advance"
        else -> id
    }

    /** IP(s) de esta tele en la red, por si el móvil no la encuentra solo y hay que escribirla. */
    private fun describeAddresses(): String {
        val ips = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress && it.isSiteLocalAddress }
                .mapNotNull { it.hostAddress }
        } catch (e: Exception) {
            emptyList()
        }
        return if (ips.isEmpty()) {
            "No veo la dirección de esta tele: ¿está conectada a la red?"
        } else {
            "Si el móvil no la encuentra, escribe en él esta dirección: ${ips.joinToString("  o  ")}"
        }
    }
}
