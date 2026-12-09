package com.genoboi.ui.dashboard

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoboi.R
import com.genoboi.data.local.AppDatabase
import com.genoboi.data.remote.SupabaseConfig
import com.genoboi.data.repository.AnimalRepository
import com.genoboi.domain.model.Animal
import com.genoboi.domain.model.Especie
import com.genoboi.domain.model.Sexo
import com.genoboi.domain.model.TipoAlerta
import com.genoboi.ui.components.*
import com.genoboi.ui.theme.*

/**
 * Tela inicial.
 *
 * Organizada na ordem em que o produtor decide o dia: quem ele e (marca e
 * saudacao), como esta o rebanho (tres numeros), o que precisa de acao hoje
 * (alertas) e so entao as ferramentas (GeneMatch, especies, Copilot).
 *
 * Toda a navegacao da versao anterior continua aqui: Relatorios, Animais,
 * Copilot e — agora de fato ligado, antes o parametro existia sem uso —
 * Alertas, que abre o calendario.
 */
@Composable
fun DashboardScreen(
    repository: AnimalRepository,
    onNavigateToAnimais: () -> Unit = {},
    onNavigateToAlertas: () -> Unit = {},
    onNavigateToRelatorios: () -> Unit = {},
    onNavigateToCopilot: () -> Unit = {},
    onNavigateToMatch: () -> Unit = {}
) {
    val context = LocalContext.current
    val animais by repository.observarAnimais().collectAsState(initial = emptyList())

    // ── Metricas, todas derivadas dos animais reais ──────────────────────────
    val totalAnimais    = animais.size
    val femeas          = animais.count { it.sexo == Sexo.FEMEA }
    val prenhas         = animais.count { it.prenhou }
    val taxaPrenhez     = if (femeas > 0) prenhas * 100 / femeas else 0
    val disponivelMatch = animais.count { it.disponivelMatch }

    val especiesReais = remember(animais) {
        Especie.entries
            .map { esp -> Triple(esp, animais.count { it.especie == esp }, animais.size) }
            .filter { it.second > 0 }
            .map { (esp, qtd, total) -> Triple(esp, qtd, qtd.toFloat() / total) }
    }

    val alertas = remember(animais) { montarAlertas(animais) }

    // Identidade do produtor (observada para atualizar depois do sync)
    val db = remember { AppDatabase.getInstance(context) }
    val produtorLocal by db.produtorDao().observarAtual().collectAsState(initial = null)

    val nomeProdutor = produtorLocal?.nome?.substringBefore(" ")
        ?: SupabaseConfig.getEmail(context)?.substringBefore("@")
        ?: "produtor"
    val nomeFazenda = produtorLocal?.nomeFazenda?.ifBlank { null }
        ?: produtorLocal?.municipio?.ifBlank { null }

    val online = observarRede(context)

    LazyColumn(
        modifier       = Modifier.fillMaxSize().background(Creme),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item { CabecalhoMarca(onRelatorios = onNavigateToRelatorios) }

        item {
            CartaoSaudacao(
                nome    = nomeProdutor,
                fazenda = nomeFazenda,
                online  = online,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        // ── Resumo do rebanho ────────────────────────────────────────────────
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    titulo    = "Resumo do rebanho",
                    acaoLabel = "Ver detalhes",
                    onAcao    = onNavigateToRelatorios
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        icon     = Icons.Default.Pets,
                        valor    = if (totalAnimais == 0) "—" else "$totalAnimais",
                        label    = "Animais",
                        iconTint = GenoGreen700,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        icon     = Icons.Default.Favorite,
                        valor    = if (femeas == 0) "—" else "$taxaPrenhez%",
                        label    = "Chance de prenhez",
                        iconTint = GenoAmberText,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        icon     = Icons.Default.Hub,
                        valor    = if (totalAnimais == 0) "—" else "$disponivelMatch",
                        label    = "No GeneMatch",
                        iconTint = Terracota,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ── Alertas e lembretes ──────────────────────────────────────────────
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                SectionHeader(
                    titulo    = "Alertas e lembretes",
                    acaoLabel = if (alertas.isNotEmpty()) "Calendário" else "",
                    onAcao    = onNavigateToAlertas
                )
                Spacer(Modifier.height(8.dp))
                if (alertas.isEmpty()) {
                    CartaoVazio(
                        texto  = if (totalAnimais == 0)
                            "Cadastre o primeiro animal para o G.E.N.I.A. começar a avisar você."
                        else
                            "Nenhum lembrete para os próximos dias.",
                        acao   = if (totalAnimais == 0) "Cadastrar animal" else "",
                        onAcao = onNavigateToAnimais
                    )
                } else {
                    alertas.forEach { alerta ->
                        LinhaAlerta(
                            titulo    = alerta.titulo,
                            subtitulo = alerta.subtitulo,
                            tipo      = alerta.tipo,
                            onClick   = onNavigateToAlertas
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // ── Genetica inteligente (GeneMatch) ─────────────────────────────────
        item {
            CartaoGeneMatch(
                disponiveis = disponivelMatch,
                onClick     = onNavigateToMatch,
                modifier    = Modifier.padding(horizontal = 16.dp)
            )
        }

        // ── Composicao do rebanho ────────────────────────────────────────────
        if (especiesReais.isNotEmpty()) {
            item {
                Card(
                    modifier  = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    shape     = RoundedCornerShape(16.dp),
                    colors    = CardDefaults.cardColors(containerColor = GenoWhite),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        SectionHeader(
                            titulo    = "Animais por espécie",
                            acaoLabel = "Ver todos",
                            onAcao    = onNavigateToAnimais
                        )
                        Spacer(Modifier.height(12.dp))
                        especiesReais.forEach { (esp, qtd, fracao) ->
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(esp.emoji, fontSize = 16.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(esp.label, Modifier.weight(1f), fontSize = 13.sp, color = GenoGray700)
                                Text(
                                    "$qtd · ${(fracao * 100).toInt()}%",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize   = 13.sp,
                                    color      = GenoGray900
                                )
                            }
                            LinearProgressIndicator(
                                progress   = { fracao },
                                modifier   = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color      = GenoGreen600,
                                trackColor = GenoGreen100,
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }

        // ── Copilot ──────────────────────────────────────────────────────────
        item {
            CartaoCopilot(
                mensagem = when {
                    totalAnimais == 0 -> "Cadastre seus animais e deixe a IA analisar o rebanho com recomendações genéticas."
                    femeas == 0       -> "Cadastre fêmeas para obter análise de prenhez e sugestões de cruzamento."
                    taxaPrenhez < 50  -> "Taxa de prenhez em $taxaPrenhez%. Pergunte ao Copilot o que pode estar segurando o índice."
                    else              -> "Seu rebanho tem $totalAnimais animais. Pergunte ao Copilot sobre o potencial genético do plantel."
                },
                onClick  = onNavigateToCopilot,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Cabecalho de marca
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Logo, assinatura e a silhueta da serra de Taua.
 *
 * Substitui a GenoTopBar nesta tela (ver MainActivity): a barra generica
 * repetia "G.E.N.I.A." em texto e trazia um sino com contador fixo em 5, que
 * nunca correspondeu a nada.
 */
@Composable
private fun CabecalhoMarca(onRelatorios: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(GenoWhite)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter            = painterResource(R.drawable.logo_genia),
                contentDescription = "G.E.N.I.A.",
                modifier           = Modifier.height(42.dp),
                contentScale       = ContentScale.Fit
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "G.E.N.I.A.",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize   = 20.sp,
                    letterSpacing = 0.5.sp,
                    color      = VerdeCaatinga
                )
                Text(
                    "Tecnologia reprodutiva no campo",
                    fontSize = 11.sp,
                    color    = GenoGray600
                )
            }
            IconButton(onClick = onRelatorios, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.BarChart,
                    contentDescription = "Relatórios",
                    tint     = GenoGreen700,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        FaixaSerra(Modifier.fillMaxWidth().height(34.dp))
    }
}

/**
 * Serra desenhada, nao imagem: acompanha qualquer largura de tela sem recorte
 * e custa zero no APK. Duas camadas, como na marca — o verde da caatinga por
 * tras, a faixa de ouro do sertao a frente.
 */
@Composable
private fun FaixaSerra(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height

        val serra = Path().apply {
            moveTo(0f, h * 0.55f)
            cubicTo(w * 0.18f, h * 0.10f, w * 0.34f, h * 0.70f, w * 0.52f, h * 0.42f)
            cubicTo(w * 0.70f, h * 0.14f, w * 0.86f, h * 0.62f, w, h * 0.30f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(serra, GenoGreen100)

        val verde = Path().apply {
            moveTo(0f, h * 0.80f)
            cubicTo(w * 0.25f, h * 0.52f, w * 0.55f, h * 0.98f, w, h * 0.66f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(verde, GenoGreen600)

        val ouro = Path().apply {
            moveTo(0f, h * 0.94f)
            cubicTo(w * 0.30f, h * 0.70f, w * 0.60f, h * 1.06f, w, h * 0.82f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(ouro, OuroSertao)
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Saudacao
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun CartaoSaudacao(
    nome: String,
    fazenda: String?,
    online: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier  = modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(20.dp),
        colors    = CardDefaults.cardColors(containerColor = VerdeCaatinga),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Box {
            // Mesma serra do cabecalho, agora como marca d'agua do cartao.
            Canvas(Modifier.align(Alignment.BottomEnd).fillMaxWidth().height(62.dp)) {
                val w = size.width; val h = size.height
                drawPath(
                    Path().apply {
                        moveTo(w * 0.30f, h)
                        cubicTo(w * 0.52f, h * 0.18f, w * 0.74f, h * 0.90f, w, h * 0.34f)
                        lineTo(w, h); close()
                    },
                    GenoGreen600
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.42f, h)
                        cubicTo(w * 0.64f, h * 0.52f, w * 0.82f, h * 1.02f, w, h * 0.66f)
                        lineTo(w, h); close()
                    },
                    OuroSertao.copy(alpha = 0.85f)
                )
            }

            // A ovelha fica atras do texto, encostada na borda direita, e e
            // decorativa: contentDescription nulo para o leitor de tela nao
            // anunciar um desenho antes da saudacao.
            Image(
                painter            = painterResource(R.drawable.ovelha_genia),
                contentDescription = null,
                modifier           = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp)
                    .size(116.dp),
                contentScale = ContentScale.Fit
            )

            Column(Modifier.padding(18.dp).fillMaxWidth(0.68f)) {
                ChipRede(online)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Olá, $nome!",
                    fontWeight = FontWeight.Bold,
                    fontSize   = 24.sp,
                    color      = GenoWhite
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Vamos cuidar do seu rebanho hoje?",
                    fontSize = 14.sp,
                    color    = GenoWhite.copy(alpha = 0.88f)
                )
                if (fazenda != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Place, null,
                            tint     = OuroSertao,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(fazenda, fontSize = 12.sp, color = OuroSertao)
                    }
                }
            }
        }
    }
}

/** Diz, sem rodeios, se o app esta falando com o servidor ou trabalhando so local. */
@Composable
private fun ChipRede(online: Boolean) {
    Surface(
        shape = CircleShape,
        color = GenoWhite.copy(alpha = 0.14f)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (online) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = null,
                tint     = if (online) GenoGreen100 else OuroSertao,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (online) "Conectado" else "Modo offline",
                fontSize   = 12.sp,
                fontWeight = FontWeight.Medium,
                color      = if (online) GenoGreen100 else OuroSertao
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
//  Alertas
// ═════════════════════════════════════════════════════════════════════════════

private data class AlertaDashboard(
    val titulo: String,
    val subtitulo: String,
    val tipo: TipoAlerta
)

/**
 * Lembretes derivados do que o banco local realmente sabe. Nenhum item e
 * inventado: cada linha existe porque um animal tem aquele estado gravado.
 */
private fun montarAlertas(animais: List<Animal>): List<AlertaDashboard> {
    if (animais.isEmpty()) return emptyList()
    val lista = mutableListOf<AlertaDashboard>()

    val prenhas = animais.filter { it.prenhou }
    if (prenhas.isNotEmpty()) {
        lista += AlertaDashboard(
            titulo    = if (prenhas.size == 1) "Gestação em curso" else "${prenhas.size} gestações em curso",
            subtitulo = prenhas.take(3).joinToString(", ") { it.nome },
            tipo      = TipoAlerta.PARTO
        )
    }

    val aptasCio = animais.filter {
        it.sexo == Sexo.FEMEA && !it.prenhou && it.numeroPartos > 0
    }
    if (aptasCio.isNotEmpty()) {
        lista += AlertaDashboard(
            titulo    = "${aptasCio.size} matriz${if (aptasCio.size > 1) "es" else ""} apta${if (aptasCio.size > 1) "s" else ""} a novo cio",
            subtitulo = "Já pariram e não estão prenhas",
            tipo      = TipoAlerta.CIO
        )
    }

    val semNfc = animais.count { !it.nfcAtivo }
    if (semNfc > 0) {
        lista += AlertaDashboard(
            titulo    = "$semNfc anima${if (semNfc > 1) "is" else "l"} sem brinco NFC",
            subtitulo = "Grave a tag para a ficha abrir no celular de quem compra",
            tipo      = TipoAlerta.DIAGNOSTICO
        )
    }

    val endogamia = animais.filter { it.parentescoEndogamia > 0.125f }
    if (endogamia.isNotEmpty()) {
        lista += AlertaDashboard(
            titulo    = "${endogamia.size} com parentesco alto",
            subtitulo = "Evite cruzar dentro da mesma linhagem",
            tipo      = TipoAlerta.GENETICO
        )
    }

    return lista.take(4)
}

@Composable
private fun LinhaAlerta(
    titulo: String,
    subtitulo: String,
    tipo: TipoAlerta,
    onClick: () -> Unit
) {
    val (cor, icone) = coresAlerta(tipo)
    Card(
        modifier  = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape     = RoundedCornerShape(14.dp),
        colors    = CardDefaults.cardColors(containerColor = GenoWhite),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(cor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icone, null, tint = cor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = GenoGray900)
                Text(subtitulo, fontSize = 12.sp, color = GenoGray600)
            }
            Icon(
                Icons.Default.ChevronRight, null,
                tint     = GenoGray400,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Cor e icone por tipo. A cor nunca e o unico sinal — cada tipo tem tambem
 * icone proprio, para quem nao distingue os matizes.
 */
private fun coresAlerta(tipo: TipoAlerta): Pair<Color, ImageVector> = when (tipo) {
    TipoAlerta.CIO         -> GenoGreen600  to Icons.Default.Autorenew
    TipoAlerta.INSEMINACAO -> GenoAmberText to Icons.Default.Vaccines
    TipoAlerta.DIAGNOSTICO -> GenoBlue      to Icons.Default.Nfc
    TipoAlerta.PARTO       -> GenoOrange900 to Icons.Default.ChildCare
    TipoAlerta.GENETICO    -> GenoRed       to Icons.Default.Warning
}

// ═════════════════════════════════════════════════════════════════════════════
//  Cartoes de ferramenta
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun CartaoGeneMatch(
    disponiveis: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier  = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape     = RoundedCornerShape(16.dp),
        colors    = CardDefaults.cardColors(containerColor = GenoWhite),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(GenoAmber50),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Hub, null, tint = Terracota, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Genética inteligente", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = GenoGray900)
                Text(
                    if (disponiveis > 0)
                        "$disponiveis animais disponíveis para cruzamento"
                    else
                        "Descubra os melhores pares e evite consanguinidade",
                    fontSize = 12.sp,
                    color    = GenoGray600
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = GenoGray400, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CartaoCopilot(
    mensagem: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier  = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape     = RoundedCornerShape(16.dp),
        colors    = CardDefaults.cardColors(containerColor = GenoGreen800),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.AutoAwesome, null, tint = OuroSertao, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("G.E.N.I.A. Copilot", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = GenoWhite)
                Spacer(Modifier.height(4.dp))
                Text(mensagem, fontSize = 13.sp, color = GenoWhite.copy(alpha = 0.88f))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Abrir Copilot", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OuroSertao)
                    Icon(Icons.Default.ChevronRight, null, tint = OuroSertao, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun CartaoVazio(texto: String, acao: String, onAcao: () -> Unit) {
    Card(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(14.dp),
        colors    = CardDefaults.cardColors(containerColor = GenoWhite),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(texto, fontSize = 13.sp, color = GenoGray600, textAlign = TextAlign.Center)
            if (acao.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onAcao,
                    colors  = ButtonDefaults.buttonColors(containerColor = GenoGreen800, contentColor = GenoWhite),
                    shape   = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(acao, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════

/**
 * Ha rede agora? Serve so para rotular o chip de status — o app funciona igual
 * nos dois casos, porque o banco e local.
 *
 * Acompanha a rede em tempo real em vez de ler uma vez na composicao: no campo
 * o sinal cai no meio do uso, e um chip dizendo "Conectado" sem conexao seria
 * pior do que nao ter chip nenhum. O callback e desfeito ao sair da tela.
 */
@Composable
private fun observarRede(context: Context): Boolean {
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var online by remember { mutableStateOf(temRede(cm)) }

    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose { }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) { online = temRede(cm) }
            override fun onLost(network: android.net.Network) { online = temRede(cm) }
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                caps: NetworkCapabilities
            ) { online = temRede(cm) }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
    return online
}

private fun temRede(cm: ConnectivityManager?): Boolean = runCatching {
    val caps = cm?.getNetworkCapabilities(cm.activeNetwork) ?: return false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}.getOrDefault(false)
