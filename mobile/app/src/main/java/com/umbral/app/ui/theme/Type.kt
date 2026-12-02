package com.umbral.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.umbral.app.R

// Las mismas letras que la landing y el campus web.
val Titulos = FontFamily(Font(R.font.bricolage_bold, FontWeight.Bold), Font(R.font.bricolage_bold, FontWeight.Normal))
val Cuerpo = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
    Font(R.font.figtree_semibold, FontWeight.Bold),
    Font(R.font.figtree_semibold, FontWeight.Medium),
)

private fun TextStyle.con(f: FontFamily) = copy(fontFamily = f)

private val Base = Typography()

val Typography = Typography(
    displayLarge = Base.displayLarge.con(Titulos),
    displayMedium = Base.displayMedium.con(Titulos),
    displaySmall = Base.displaySmall.con(Titulos),
    headlineLarge = Base.headlineLarge.con(Titulos),
    headlineMedium = Base.headlineMedium.con(Titulos),
    headlineSmall = Base.headlineSmall.con(Titulos),
    titleLarge = Base.titleLarge.con(Titulos),
    titleMedium = Base.titleMedium.con(Cuerpo),
    titleSmall = Base.titleSmall.con(Cuerpo),
    bodyLarge = Base.bodyLarge.con(Cuerpo),
    bodyMedium = Base.bodyMedium.con(Cuerpo),
    bodySmall = Base.bodySmall.con(Cuerpo),
    labelLarge = Base.labelLarge.con(Cuerpo),
    labelMedium = Base.labelMedium.con(Cuerpo),
    labelSmall = Base.labelSmall.con(Cuerpo),
)
