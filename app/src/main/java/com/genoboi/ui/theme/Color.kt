package com.genoboi.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
//  Paleta da marca G.E.N.I.A. — "do verde da Caatinga ao dourado do sertão"
//  Estas cinco cores sao a fonte da verdade. Tudo abaixo deriva delas.
// =============================================================================
val VerdeCaatinga = Color(0xFF18352B)  // base da marca, topo de tela e textos fortes
val Terracota     = Color(0xFFB65A32)  // alertas e acoes de atencao
val OuroSertao    = Color(0xFFD5A448)  // destaques, metricas e selos
val Salvia        = Color(0xFF8A9B82)  // apoio, estados neutros e icones secundarios
val Creme         = Color(0xFFF4F0E5)  // fundo de todas as telas

// =============================================================================
//  Escala do verde — derivada do Verde Caatinga
// =============================================================================
val GenoGreen900 = Color(0xFF0E2219)
val GenoGreen800 = VerdeCaatinga
val GenoGreen700 = Color(0xFF22493B)
val GenoGreen600 = Color(0xFF2E5F4C)
val GenoGreen500 = Color(0xFF3D7560)
val GenoGreen400 = Salvia
val GenoGreen100 = Color(0xFFDCE3D7)
val GenoGreen50  = Color(0xFFEDF1E8)

// =============================================================================
//  Neutros — quentes, assentados sobre o Creme (nao usar cinza azulado)
// =============================================================================
val GenoWhite    = Color(0xFFFFFFFF)  // cartoes, para destacar do fundo creme
val GenoGray50   = Creme               // fundo das telas
val GenoGray100  = Color(0xFFEAE4D4)  // superficie alternativa, trilhos, chips
val GenoGray200  = Color(0xFFDDD6C3)  // bordas e divisores
val GenoGray400  = Color(0xFF918979)  // apenas desabilitado e placeholder (3.0:1 no creme)
val GenoGray600  = Color(0xFF5F5B50)  // texto secundario
val GenoGray700  = Color(0xFF4A473E)
val GenoGray800  = Color(0xFF332F28)
val GenoGray900  = Color(0xFF1F1D18)  // texto principal

// =============================================================================
//  Estados — dentro da paleta, sem cores de sistema
// =============================================================================
val GenoOrange   = Terracota
val GenoOrange50 = Color(0xFFF7E8DF)
val GenoOrange900 = Color(0xFF6E3115)  // terracota escuro, para texto sobre GenoOrange50
val GenoRed      = Color(0xFF9E2B1A)  // terracota escurecido: le como perigo sem destoar
val GenoRed50    = Color(0xFFF8E2DD)
val GenoAmber    = OuroSertao            // preenchimentos: selos, barras, fundos
val GenoAmber50  = Color(0xFFFBF0DA)
// Ouro do Sertao aprofundado (mesmo matiz e saturacao, luminosidade menor).
// O ouro puro rende 2.3:1 sobre branco — ilegivel ao sol. Este rende 5.1:1.
// Use SEMPRE que o ouro virar texto ou icone; nunca o GenoAmber.
val GenoAmberText = Color(0xFF8D6720)

// =============================================================================
//  Acento funcional — unica cor fora das cinco da marca, e por um motivo.
//
//  O calendario precisa de cinco tons distinguiveis entre si (cio, inseminacao,
//  diagnostico, parto, alerta genetico). A paleta da marca e quente e fechada:
//  forcando os cinco nela, dois pares ficavam a menos de 35 de distancia RGB,
//  indistinguiveis na legenda. Este azul-ardosia e dessaturado para conviver
//  com o creme e o verde, e vale SO para Diagnostico. Cor nunca e o unico sinal:
//  cada tipo de evento tem tambem icone e rotulo proprios.
// =============================================================================
val GenoBlue     = Color(0xFF3A6B8A)
