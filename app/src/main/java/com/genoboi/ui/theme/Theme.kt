package com.genoboi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Esquema de cores G.E.N.I.A.
 *
 *  primary    Verde Caatinga  — barra de topo, botoes principais, texto forte
 *  secondary  Ouro do Sertao  — metricas em destaque, selos, progresso
 *  tertiary   Terracota       — acoes de atencao e alertas nao criticos
 *  background Creme           — fundo de todas as telas
 *  surface    Branco          — cartoes, para separarem-se do fundo creme
 */
private val LightColorScheme = lightColorScheme(
    primary              = VerdeCaatinga,
    onPrimary            = GenoWhite,
    primaryContainer     = GenoGreen100,
    onPrimaryContainer   = GenoGreen900,

    secondary            = OuroSertao,
    onSecondary          = GenoGray900,
    secondaryContainer   = GenoAmber50,
    onSecondaryContainer = GenoGray900,

    tertiary             = Terracota,
    onTertiary           = GenoWhite,
    tertiaryContainer    = GenoOrange50,
    onTertiaryContainer  = GenoOrange900,

    background           = Creme,
    onBackground         = GenoGray900,
    surface              = GenoWhite,
    onSurface            = GenoGray900,
    surfaceVariant       = GenoGray100,
    onSurfaceVariant     = GenoGray600,

    error                = GenoRed,
    onError              = GenoWhite,
    errorContainer       = GenoRed50,
    onErrorContainer     = GenoRed,

    outline              = GenoGray200,
    outlineVariant       = GenoGray100,
)

/**
 * Tipografia Montserrat. Os tamanhos sao deliberadamente generosos: o app e
 * usado a céu aberto, com luz forte e muitas vezes de luvas.
 */
val GenoTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Bold,
        fontSize   = 28.sp,
        color      = GenoGray900
    ),
    headlineMedium = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Bold,
        fontSize   = 22.sp,
        color      = GenoGray900
    ),
    titleLarge = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.SemiBold,
        fontSize   = 18.sp,
        color      = GenoGray900
    ),
    titleMedium = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.SemiBold,
        fontSize   = 15.sp,
        color      = GenoGray900
    ),
    bodyLarge = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Normal,
        fontSize   = 16.sp,
        color      = GenoGray900
    ),
    bodyMedium = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Normal,
        fontSize   = 14.sp,
        color      = GenoGray600
    ),
    bodySmall = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Normal,
        fontSize   = 12.sp,
        color      = GenoGray600   // texto real: GenoGray400 so serve a placeholder
    ),
    labelLarge = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.SemiBold,
        fontSize   = 14.sp,
        color      = GenoGray900
    ),
    labelMedium = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Medium,
        fontSize   = 12.sp,
        color      = GenoGray600
    ),
    labelSmall = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Medium,
        fontSize   = 11.sp,
        color      = GenoGray600
    )
)

@Composable
fun GenoBOiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme, // sempre light: legibilidade sob sol forte
        typography  = GenoTypography,
        content     = content
    )
}
