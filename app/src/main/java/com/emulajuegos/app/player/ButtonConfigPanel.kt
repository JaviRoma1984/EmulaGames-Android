package com.emulajuegos.app.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emulajuegos.app.ui.theme.Pal

/**
 * Panel «Botones del mando», encima del juego en pausa: se toca un botón del juego y se pulsa en el mando físico el que se
 * quiera para él. Va dentro de la propia pantalla del juego (no en un cuadro de diálogo, que se quedaría las
 * pulsaciones): así lo que se pulsa en el mando le sigue llegando a la Activity.
 */
@Composable
fun ButtonConfigPanel(session: EmulatorSession) {
    val console = session.console
    val kind = remember(session.padsRevision, session.joyConSideways) { session.padKind() }
    val buttons = ButtonNames.gameButtons(console)
    val waiting = buttons.firstOrNull { it.first == session.capturing }

    BackHandler { if (session.capturing != null) session.capture(null) else session.closeButtonConfig() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE6070810))
            .pointerInput(Unit) { detectTapGestures { } } // los toques no pasan al mando de la pantalla
            .systemBarsPadding()
            .displayCutoutPadding()
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Pal.SurfaceHigh)
                .border(1.dp, Pal.Outline, shape)
                .padding(16.dp),
        ) {
            Text("Botones del mando", color = Pal.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("${console.name} · vale para todos sus juegos", color = Pal.TextDim, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    kind == PadKind.NONE -> "No hay ningún mando conectado: enciende el tuyo (Bluetooth o USB)."
                    waiting != null -> "Pulsa en el mando el botón que quieras para «${waiting.second}»."
                    else -> "Toca un botón del juego y después pulsa en el mando el que quieras para él. " +
                        "Si pulsas un botón del mando, se ilumina lo que hace."
                },
                color = if (waiting != null) Pal.Good else Pal.Text,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(10.dp))
            BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                // Con el móvil o la tablet de lado hay poco alto: en dos columnas.
                val columns = if (maxWidth >= 520.dp) 2 else 1
                Row(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    buttons.chunked((buttons.size + columns - 1) / columns).forEach { column ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            column.forEach { (button, name) ->
                                val source = session.buttonMap.source(button)
                                ButtonRow(
                                    name = name,
                                    onPad = ButtonNames.onPad(source, kind),
                                    waiting = session.capturing == button,
                                    held = source in session.heldWhileConfiguring,
                                    onClick = { session.capture(button) },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { session.resetButtons() }) { Text("Dejarlos como venían") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { session.closeButtonConfig() }) { Text("Listo") }
            }
        }
    }
}

/** Un botón del juego y, a la derecha, el del mando que lo hace. */
@Composable
private fun ButtonRow(name: String, onPad: String, waiting: Boolean, held: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    waiting -> Pal.Accent.copy(alpha = 0.45f)
                    held -> Pal.Good.copy(alpha = 0.35f)
                    else -> Color(0x14FFFFFF)
                },
            )
            .border(1.dp, if (waiting) Pal.Accent else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = Pal.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(if (waiting) "Pulsa…" else onPad, color = if (waiting) Pal.Text else Pal.TextDim, fontSize = 13.sp)
    }
}
