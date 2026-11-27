package com.emulajuegos.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.emulajuegos.app.data.GameLibrary
import com.emulajuegos.app.player.GameActivity
import com.emulajuegos.app.ui.HomeHost
import com.emulajuegos.app.ui.theme.EmulaTheme

class MainActivity : ComponentActivity() {

    private val library by lazy { GameLibrary(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        library.ensureDemo()
        setContent {
            EmulaTheme {
                HomeHost(library) { game ->
                    startActivity(GameActivity.intent(this, game.id))
                }
            }
        }
    }
}
