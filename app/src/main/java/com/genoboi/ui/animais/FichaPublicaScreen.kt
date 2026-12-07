package com.genoboi.ui.animais

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.genoboi.data.remote.SupabaseRepository
import com.genoboi.data.remote.dto.FichaPublicaDto
import com.genoboi.ui.components.GenoTopBar
import com.genoboi.ui.theme.*

/**
 * Ficha pública de um animal lido por NFC que NÃO pertence ao produtor logado.
 *
 * Mostra só o que a função rpc_genia_ficha_publica devolve — identificação e
 * pedigree. Nada de peso, produção, histórico reprodutivo ou dados do dono:
 * a tag é física e qualquer pessoa que encoste o aparelho chega aqui.
 *
 * Para os animais do próprio produtor o app nem passa por esta tela: resolve o
 * slug no banco local e abre a ficha completa, o que também funciona sem rede.
 */
@Composable
fun FichaPublicaScreen(
    slug: String,
    onVoltar: () -> Unit
) {
    var ficha by remember { mutableStateOf<FichaPublicaDto?>(null) }
    var carregando by remember { mutableStateOf(true) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val remoteRepo = remember { SupabaseRepository(context) }

    LaunchedEffect(slug) {
        carregando = true
        ficha = remoteRepo.buscarFichaPublica(slug)
        carregando = false
    }

    Scaffold(
        topBar = {
            GenoTopBar(
                titulo   = "Ficha do animal",
                showBack = true,
                onBack   = onVoltar
            )
        },
        containerColor = Creme
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            when {
                carregando -> CircularProgressIndicator(color = VerdeCaatinga)

                ficha == null -> EstadoVazio()

                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    FichaConteudo(ficha!!)
                }
            }
        }
    }
}

@Composable
private fun EstadoVazio() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(32.dp)
    ) {
        Icon(
            Icons.Default.CloudOff, null,
            tint = GenoAmberText,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Ficha não encontrada",
            fontWeight = FontWeight.Bold,
            fontSize   = 18.sp,
            color      = GenoGray900
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Esta tag aponta para um animal de outro produtor. " +
                "Conecte-se à internet para ver a ficha pública dele.",
            fontSize = 14.sp,
            color    = GenoGray600
        )
    }
}

@Composable
private fun FichaConteudo(f: FichaPublicaDto) {
    Card(
        shape  = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = GenoWhite),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            if (!f.fotoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = f.fotoUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                )
                Spacer(Modifier.height(16.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Nfc, null,
                    tint = GenoAmberText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Identificado por NFC",
                    fontSize = 12.sp,
                    color    = GenoGray600
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                f.nome,
                fontWeight = FontWeight.Bold,
                fontSize   = 26.sp,
                color      = VerdeCaatinga
            )
            Spacer(Modifier.height(20.dp))

            Linha("Espécie", f.especie.replaceFirstChar { it.uppercase() })
            Linha("Raça", f.raca)
            f.linhagem?.takeIf { it.isNotBlank() }?.let { Linha("Linhagem", it) }
            Linha("Sexo", f.sexo.replaceFirstChar { it.uppercase() })
            f.dataNascimento?.let { Linha("Nascimento", it) }

            if (f.nomePai.isNotBlank() || f.nomeMae.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                Text(
                    "PEDIGREE",
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 12.sp,
                    color      = GenoGray600
                )
                Spacer(Modifier.height(10.dp))
                if (f.nomePai.isNotBlank())
                    Linha("Pai", listOf(f.nomePai, f.racaPai).filter { it.isNotBlank() }.joinToString(" · "))
                if (f.nomeMae.isNotBlank())
                    Linha("Mãe", listOf(f.nomeMae, f.racaMae).filter { it.isNotBlank() }.joinToString(" · "))
            }
        }
    }
}

@Composable
private fun Linha(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(rotulo, fontSize = 14.sp, color = GenoGray600, modifier = Modifier.width(110.dp))
        Text(valor, fontSize = 14.sp, color = GenoGray900, fontWeight = FontWeight.Medium)
    }
}
