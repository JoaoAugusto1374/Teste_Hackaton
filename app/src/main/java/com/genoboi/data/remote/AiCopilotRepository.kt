package com.genoboi.data.remote

import android.util.Log
import com.genoboi.BuildConfig
import com.genoboi.domain.model.Animal
import com.genoboi.domain.model.Especie
import com.genoboi.domain.model.Sexo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cerebro do G.E.N.I.A. Copilot.
 *
 * Fala com a API Gemini do Google (generativelanguage.googleapis.com). Antes
 * este arquivo chamava a API da Anthropic; a chave que o projeto tem e do
 * Google, entao o endpoint, o formato do corpo e o nome dos papeis mudaram
 * junto. Para voltar para a Anthropic um dia, o que muda e: a URL, o header
 * (`x-api-key` + `anthropic-version` no lugar de `x-goog-api-key`), o corpo
 * (`system`/`messages` no lugar de `systemInstruction`/`contents`) e o papel
 * do assistente (`assistant` no lugar de `model`).
 *
 * A chave vem de GEMINI_API_KEY no local.properties, que nao vai para o git.
 * Ainda assim ela viaja dentro do APK e pode ser extraida por quem instalar o
 * app — restrinja a chave no Google AI Studio ao pacote com.genoboi e a
 * impressao SHA-1 do keystore (ver README).
 */
class AiCopilotRepository {

    private companion object {
        /**
         * Modelo. Medido com a chave do projeto: respostas limpas e no assunto,
         * ~16s para 500 tokens. O `gemini-2.5-flash` foi aposentado para contas
         * novas (404) e o `3.8-flash` devolveu 503 por sobrecarga.
         */
        const val MODELO = "gemini-3.5-flash"
        const val BASE   = "https://generativelanguage.googleapis.com/v1beta/models"

        /** Ate onde o historico e reenviado. Segura o custo e o tempo de resposta. */
        const val MAX_TURNOS_HISTORICO = 12
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)   // o modelo leva ~16s numa resposta longa
        .build()

    suspend fun enviarMensagem(
        mensagem: String,
        historico: List<Pair<String, String>>,
        animais: List<Animal>
    ): Result<String> = withContext(Dispatchers.IO) {

        val chave = BuildConfig.GEMINI_API_KEY.trim()
        if (chave.isEmpty()) {
            return@withContext Result.failure(
                Exception("chave da IA ausente. Preencha GEMINI_API_KEY no local.properties e recompile")
            )
        }

        try {
            // ── Conversa ────────────────────────────────────────────────────
            // O Gemini chama o assistente de "model" e exige que o primeiro
            // item seja do usuario; por isso o dropWhile.
            val contents = JSONArray()
            historico
                .dropWhile { it.first != "user" }
                .takeLast(MAX_TURNOS_HISTORICO)
                .forEach { (papel, texto) ->
                    contents.put(turno(if (papel == "user") "user" else "model", texto))
                }
            contents.put(turno("user", mensagem))

            val corpo = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", promptDoSistema(animais))))
                })
                put("contents", contents)
                put("generationConfig", JSONObject().apply {
                    put("maxOutputTokens", 1024)
                    put("temperature", 0.7)
                    // Sem isto o modelo gasta o orcamento inteiro "pensando",
                    // estoura o limite e devolve o rascunho do raciocinio no
                    // lugar da resposta — aconteceu no teste.
                    put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                })
            }

            val request = Request.Builder()
                .url("$BASE/$MODELO:generateContent")
                .addHeader("x-goog-api-key", chave)
                .addHeader("Content-Type", "application/json")
                .post(corpo.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val texto = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    Log.e("Copilot", "HTTP ${response.code}: ${texto.take(300)}")
                    return@withContext Result.failure(Exception(mensagemDeErro(response.code)))
                }

                val json = JSONObject(texto)

                // Resposta barrada pelo filtro de conteudo volta 200 sem candidato.
                val candidatos = json.optJSONArray("candidates")
                if (candidatos == null || candidatos.length() == 0) {
                    val motivo = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                    Log.w("Copilot", "sem candidatos; blockReason=$motivo")
                    return@withContext Result.failure(
                        Exception("a IA nao conseguiu responder a essa pergunta. Tente reformular")
                    )
                }

                val candidato = candidatos.getJSONObject(0)
                val partes    = candidato.optJSONObject("content")?.optJSONArray("parts")
                val resposta  = buildString {
                    for (i in 0 until (partes?.length() ?: 0)) {
                        append(partes!!.getJSONObject(i).optString("text"))
                    }
                }.trim()

                if (resposta.isEmpty()) {
                    val fim = candidato.optString("finishReason")
                    Log.w("Copilot", "resposta vazia; finishReason=$fim")
                    return@withContext Result.failure(
                        Exception(
                            if (fim == "MAX_TOKENS") "a resposta ficou longa demais. Pergunte de forma mais especifica"
                            else "a IA devolveu uma resposta vazia. Tente novamente"
                        )
                    )
                }

                Result.success(resposta)
            }
        } catch (e: Exception) {
            Log.e("Copilot", "falha: ${e.message}")
            Result.failure(Exception("nao foi possivel falar com a IA. Verifique a conexao"))
        }
    }

    private fun turno(papel: String, texto: String) = JSONObject().apply {
        put("role", papel)
        put("parts", JSONArray().put(JSONObject().put("text", texto)))
    }

    /** Traduz o codigo HTTP para algo que o produtor entenda. */
    private fun mensagemDeErro(codigo: Int): String = when (codigo) {
        400       -> "a pergunta nao foi aceita pela IA. Tente reformular"
        401, 403  -> "a chave da IA foi recusada. Confira GEMINI_API_KEY e as restricoes da chave"
        404       -> "o modelo de IA configurado nao existe mais. Atualize o app"
        429       -> "limite de uso da IA atingido por agora. Tente de novo em alguns minutos"
        500, 503  -> "a IA esta sobrecarregada no momento. Tente de novo em instantes"
        else      -> "erro $codigo ao falar com a IA"
    }

    private fun promptDoSistema(animais: List<Animal>): String {
        val total           = animais.size
        val bovinos         = animais.count { it.especie == Especie.BOVINO }
        val ovinos          = animais.count { it.especie == Especie.OVINO }
        val caprinos        = animais.count { it.especie == Especie.CAPRINO }
        val femeas          = animais.count { it.sexo == Sexo.FEMEA }
        val machos          = animais.count { it.sexo == Sexo.MACHO }
        val prenhas         = animais.count { it.prenhou }
        val disponivelMatch = animais.count { it.disponivelMatch }

        val primeiros = animais.take(10).joinToString("\n") { a ->
            "- ${a.nome} (${a.especie.label}, ${a.raca}, ${a.sexo.label}, ${a.pesoKg.toInt()}kg" +
                if (a.sexo == Sexo.FEMEA && a.producaoLeiteDiaria > 0) ", ${a.producaoLeiteDiaria}L/dia)" else ")"
        }.ifBlank { "(nenhum animal cadastrado ainda)" }

        return """
Você é o G.E.N.I.A. Copilot, assistente de manejo reprodutivo e genético de rebanhos,
feito para produtores de ovinos, caprinos e bovinos do sertão do Ceará.

=== DADOS REAIS DO REBANHO DESTE PRODUTOR ===
Total de animais: $total
Bovinos: $bovinos | Ovinos: $ovinos | Caprinos: $caprinos
Fêmeas: $femeas | Machos: $machos
Prenhas: $prenhas
Disponíveis para GeneMatch: $disponivelMatch

Primeiros animais cadastrados:
$primeiros

=== COMO RESPONDER ===
- Sempre em português brasileiro.
- Texto puro. Nada de markdown: sem asteriscos, sem hashtags, sem listas com hífen.
- Direto e prático, como um zootecnista experiente conversando no curral.
- Use os dados acima para personalizar. Se o rebanho estiver vazio, diga o que
  cadastrar primeiro em vez de inventar números.
- Nunca invente dado que não está acima. Se não souber, diga que não sabe.
- Cálculo: mostre a conta em palavras, de forma simples.
- Dúvida de saúde animal: oriente procurar o veterinário.
        """.trimIndent()
    }
}
