package com.emulajuegos.app.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emulajuegos.app.tv.TvDiscovery
import com.emulajuegos.app.tv.TvSender
import com.emulajuegos.app.tv.TvTarget
import com.emulajuegos.app.ui.theme.Pal
import com.emulajuegos.tvlink.TvAddress

/**
 * «Enviar a la tele»: lista las teles que tienen abierta la app «EmulaNintendo TV» (se buscan solas
 * por la red wifi), deja escribir la dirección a mano si no aparece, y, con el envío en marcha,
 * permite pararlo. Mientras está abierto el juego queda en pausa, como con cualquier menú.
 */
@Composable
fun TvDialog(
    sender: TvSender,
    lastTv: TvTarget?,
    onConnect: (TvTarget) -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val discovery = remember { TvDiscovery(context) }
    DisposableEffect(Unit) {
        discovery.start()
        onDispose { discovery.stop() }
    }

    var typed by remember { mutableStateOf("") }
    val parsed = TvAddress.parse(typed)
    fun connectTyped() {
        parsed?.let { onConnect(TvTarget("Tele ${it.host}", it.host, it.port)) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Pal.SurfaceHigh,
        title = { Text("Enviar a la tele") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (sender.active) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CastConnected, null, tint = Pal.Good, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Enviando a «${sender.target?.name ?: "la tele"}»",
                            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Mira la tele y juega con los mandos del móvil. El sonido sigue saliendo por el móvil.",
                        fontSize = 14.sp, color = Pal.TextDim,
                    )
                } else {
                    Text(
                        "Abre «EmulaNintendo TV» en la tele o la tablet (con el móvil, en la misma wifi) y elígela:",
                        fontSize = 14.sp, color = Pal.TextDim,
                    )
                    Spacer(Modifier.height(8.dp))

                    val found = discovery.targets
                    found.forEach { tv -> TvRow(tv.name, tv.host) { onConnect(tv) } }
                    if (lastTv != null && found.none { it.host == lastTv.host }) {
                        TvRow("Última vez: ${lastTv.name}", lastTv.host) { onConnect(lastTv) }
                    }
                    if (discovery.searching) {
                        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Pal.Accent)
                            Spacer(Modifier.width(10.dp))
                            Text("Buscando en tu wifi…", fontSize = 14.sp, color = Pal.TextDim)
                        }
                    } else {
                        if (found.isEmpty()) {
                            Text(
                                "No encuentro ninguna. Comprueba que «EmulaNintendo TV» está abierta en la tele o la " +
                                    "tablet y que está en la misma wifi que el móvil (no en una red de invitados).",
                                fontSize = 13.sp, color = Pal.TextDim,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }
                        TextButton(onClick = { discovery.refresh() }) { Text("Buscar otra vez") }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Si no aparece, escribe la dirección que sale en la pantalla de la tele:",
                        fontSize = 14.sp, color = Pal.TextDim,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it.take(21) },
                        singleLine = true,
                        label = { Text("Dirección (192.168.1.37)") },
                        isError = typed.isNotBlank() && parsed == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { connectTyped() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    sender.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, fontSize = 13.sp, color = Color(0xFFFF6B6B))
                    }
                }
            }
        },
        confirmButton = {
            if (sender.active) {
                TextButton(onClick = onStop) { Text("Dejar de enviar", color = Color(0xFFFF6B6B)) }
            } else {
                TextButton(enabled = parsed != null, onClick = ::connectTyped) { Text("Conectar") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

@Composable
private fun TvRow(name: String, host: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.Tv, null, tint = Pal.Accent, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Pal.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(host, fontSize = 12.sp, color = Pal.TextDim)
        }
    }
}
