package com.umbral.app.ui.login

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Primario
import kotlin.math.PI
import kotlin.math.sin

private const val ARCOS = 5

/**
 * Fondo del acceso: el "umbral". Una luz de amanecer que respira desde abajo y arcos
 * concéntricos que laten hacia afuera. Si el teléfono tiene las animaciones desactivadas,
 * se dibuja una imagen fija.
 */
@Composable
fun FondoUmbral(modifier: Modifier = Modifier, intensidad: Float = 1f) {
    val contexto = LocalContext.current
    val conMovimiento = remember {
        Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val transicion = rememberInfiniteTransition(label = "umbral")
    val cicloAnimado by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 7000, easing = LinearEasing)),
        label = "ciclo",
    )
    val respiroAnimado by transicion.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 4000), repeatMode = RepeatMode.Reverse),
        label = "respiro",
    )
    val ciclo = if (conMovimiento) cicloAnimado else 0.3f
    val respiro = if (conMovimiento) respiroAnimado else 0.85f

    Canvas(modifier) {
        val ancho = size.width
        val alto = size.height

        // Amanecer: la luz sale desde el borde inferior.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Luz.copy(alpha = 0.45f * respiro * intensidad),
                    Primario.copy(alpha = 0.2f * respiro * intensidad),
                    Color.Transparent,
                ),
                center = Offset(ancho / 2f, alto),
                radius = alto * 0.75f,
            ),
        )

        // Arcos concéntricos; cada uno late un poco después que el anterior.
        val trazo = Stroke(width = (if (intensidad < 1f) 1.dp else 1.5.dp).toPx())
        repeat(ARCOS) { i ->
            val anchoArco = ancho * (0.5f + i * 0.2f)
            val radio = anchoArco / 2f
            val altoArco = anchoArco * 1.1f
            val fase = ((ciclo - i * 0.09f) % 1f + 1f) % 1f
            val pulso = (sin(2f * PI.toFloat() * fase) + 1f) / 2f
            val izquierda = ancho / 2f - radio
            val derecha = ancho / 2f + radio
            val cima = alto - altoArco
            val arco = Path().apply {
                moveTo(izquierda, alto)
                lineTo(izquierda, cima + radio)
                arcTo(Rect(izquierda, cima, derecha, cima + 2f * radio), 180f, 180f, false)
                lineTo(derecha, alto)
            }
            drawPath(arco, color = Luz.copy(alpha = (0.12f + 0.5f * pulso) * intensidad), style = trazo)
        }
    }
}
