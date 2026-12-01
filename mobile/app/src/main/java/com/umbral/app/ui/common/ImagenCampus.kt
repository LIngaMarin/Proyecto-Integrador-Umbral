package com.umbral.app.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.annotation.DrawableRes
import com.umbral.app.R

@Composable
fun ImagenCampus(modifier: Modifier = Modifier, @DrawableRes foto: Int = R.drawable.inicio_estudio,
                tono: Color = Color(0xFF101B3B), intensidad: Float = 1f) {
    val movimiento = rememberInfiniteTransition(label = "Fotografía del Campus")
    val escala by movimiento.animateFloat(
        initialValue = 1f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "Acercamiento",
    )
    Box(modifier) {
        Image(
            painterResource(foto), contentDescription = null,
            modifier = Modifier.matchParentSize().graphicsLayer { scaleX = escala; scaleY = escala },
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            listOf(tono.copy(alpha = .91f * intensidad), tono.copy(alpha = .37f * intensidad)),
        )))
    }
}
