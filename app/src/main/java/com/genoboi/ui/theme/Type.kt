package com.genoboi.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.genoboi.R

/**
 * Montserrat — tipografia da marca, usada em titulos e textos.
 *
 * O arquivo embarcado e a fonte variavel oficial do Google Fonts (eixo wght de
 * 100 a 900). Em vez de quatro TTFs estaticos, instanciamos o mesmo arquivo em
 * cada peso que a interface usa, o que mantem o APK ~2 MB menor.
 *
 * O eixo variavel exige Android 8 (API 26), que e justamente o minSdk do app.
 */
@OptIn(ExperimentalTextApi::class)
private fun montserrat(peso: Int) = Font(
    resId             = R.font.montserrat_variable,
    weight            = FontWeight(peso),
    variationSettings = FontVariation.Settings(FontVariation.weight(peso))
)

val Montserrat = FontFamily(
    montserrat(400),  // Normal   — corpo de texto
    montserrat(500),  // Medium   — rotulos
    montserrat(600),  // SemiBold — titulos de secao
    montserrat(700)   // Bold     — titulos e numeros de destaque
)
