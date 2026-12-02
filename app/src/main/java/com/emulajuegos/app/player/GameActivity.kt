package com.emulajuegos.app.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.hardware.input.InputManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.data.GameLibrary
import com.emulajuegos.app.data.PspAssets
import com.emulajuegos.app.ui.theme.EmulaTheme
import com.emulajuegos.app.ui.theme.Pal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Pantalla de juego (vertical). Al cerrarla se destruye todo el emulador. */
class GameActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_GAME = "juego"

        fun intent(context: Context, gameId: String): Intent =
            Intent(context, GameActivity::class.java).putExtra(EXTRA_GAME, gameId)
    }

    // Hasta que el juego esta preparado (copiado a la cache si viene de la carpeta elegida) es null.
    private var session by mutableStateOf<EmulatorSession?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )

        val gameId = intent.getStringExtra(EXTRA_GAME)
        if (gameId == null) {
            finish()
            return
        }

        // La Game Boy Advance se juega con el movil de lado, como la consola: cruceta, pantalla y
        // botones en fila. Se gira la pantalla y se esconden las barras del sistema (se sacan
        // deslizando desde el borde). Game Boy y Game Boy Color siguen en vertical.
        if (Consoles.byId(gameId.substringBefore('/'))?.landscape == true) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowInsetsControllerCompat(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }

        setContent {
            EmulaTheme {
                val s = session
                if (s == null) {
                    BackHandler { finish() }
                    Box(Modifier.fillMaxSize().background(Pal.Bg), contentAlignment = Alignment.Center) {
                        Text(
                            when {
                                gameId.startsWith("mame/") ->
                                    "Preparando juego…\nCopiando el .zip de MAME y los que necesita (la primera vez tarda)"
                                gameId.startsWith("psp/") || gameId.startsWith("ps1/") ->
                                    "Preparando juego…\nCopiando el juego (pesa cientos de MB: la primera vez tarda)"
                                else -> "Preparando juego…"
                            },
                            color = Pal.TextDim, fontSize = 16.sp, textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    PlayerScreen(s, onExit = { finish() })
                }
            }
        }

        lifecycleScope.launch {
            val library = GameLibrary(applicationContext)
            val prepared = try {
                withContext(Dispatchers.IO) { library.prepare(gameId) }
            } catch (e: GameLibrary.CannotPlayException) {
                Toast.makeText(this@GameActivity, e.userMessage, Toast.LENGTH_LONG).show()
                finish()
                return@launch
            } catch (e: Exception) {
                null
            }
            if (prepared == null) {
                Toast.makeText(this@GameActivity, "No se pudo abrir el juego", Toast.LENGTH_LONG).show()
                finish()
                return@launch
            }
            val (game, romFile) = prepared
            // El nucleo va dentro de la app; si faltara (p. ej. una compilacion sin el), se avisa en vez de fallar.
            if (!File(applicationInfo.nativeLibraryDir, game.console.coreLib).isFile) {
                Toast.makeText(this@GameActivity, "Falta el núcleo de ${game.console.name} en la app", Toast.LENGTH_LONG).show()
                finish()
                return@launch
            }
            // La PSP necesita sus archivos de sistema (carpeta PPSSPP): se descomprimen la primera vez.
            if (game.console.id == Consoles.PSP.id) {
                val ready = withContext(Dispatchers.IO) { PspAssets.ensure(applicationContext, File(filesDir, "sistema")) }
                if (!ready) {
                    Toast.makeText(this@GameActivity, "No se pudieron preparar los archivos de sistema de la PSP", Toast.LENGTH_LONG).show()
                    finish()
                    return@launch
                }
            }
            library.markPlayed(game)
            library.markPlaying(game.id) // si el núcleo se cae al arrancar, la próxima vez se avisa de este juego
            val s = EmulatorSession(this@GameActivity, game, romFile)
            session = s
            // Si la pantalla ya estaba en primer plano mientras se preparaba el juego, se arranca ya.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) s.onActivityResume()
        }
    }

    // Un mando físico (Bluetooth o USB): sus botones y palancas van al juego, sumados a los del mando de la pantalla.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        session?.onGamepadKey(event) == true || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        session?.onGamepadMotion(event) == true || super.dispatchGenericMotionEvent(event)

    // Si un mando se apaga o se desconecta a mitad de partida, hay que soltar lo que tuviera pulsado.
    private val padWatcher = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            session?.onGamepadAdded()
        }
        override fun onInputDeviceChanged(deviceId: Int) = Unit
        override fun onInputDeviceRemoved(deviceId: Int) {
            session?.onGamepadRemoved(deviceId)
        }
    }

    override fun onResume() {
        super.onResume()
        session?.onActivityResume()
        getSystemService(InputManager::class.java).registerInputDeviceListener(padWatcher, null)
    }

    override fun onPause() {
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(padWatcher)
        session?.onActivityPause()
        super.onPause()
    }

    override fun onDestroy() {
        session?.release()
        GameLibrary.clearPlaying(applicationContext) // cierre normal: no hubo caída
        super.onDestroy()
    }
}
