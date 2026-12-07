package com.genoboi.data.nfc

import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.util.Log
import com.genoboi.BuildConfig

object NfcHelper {

    // ── Endereço do site público das fichas ───────────────────────────────────
    // Vem de SITE_HOST no local.properties (ver app/build.gradle). O mesmo valor
    // alimenta o intent-filter de App Links no AndroidManifest, para que a URL
    // gravada na tag e a URL que o app sabe abrir nunca saiam de sincronia.
    val SITE_HOST: String = BuildConfig.SITE_HOST
    val SITE_BASE_URL: String = "https://$SITE_HOST"

    /** Caminho das fichas. Mudou aqui, muda na gravação e no manifest. */
    const val PATH_FICHA = "/a/"

    /**
     * URL gravada na tag.
     *
     * Usa o slug público (token aleatório por animal), nunca o id do Supabase.
     * Com o id, quem lesse uma tag poderia deduzir e varrer as fichas do rebanho
     * inteiro; o slug não tem relação com nada e não permite enumeração.
     */
    fun buildAnimalUrl(slugPublico: String): String =
        "$SITE_BASE_URL$PATH_FICHA$slugPublico"

    /**
     * Extrai o slug de uma URL de ficha. Devolve null se o link for de outro
     * host ou de outra rota — assim o app não tenta tratar o que não é dele.
     */
    fun extrairSlug(uri: Uri?): String? {
        if (uri == null) return null
        if (!uri.host.equals(SITE_HOST, ignoreCase = true)) return null
        val caminho = uri.path ?: return null
        if (!caminho.startsWith(PATH_FICHA)) return null
        return caminho.removePrefix(PATH_FICHA).trim('/').takeIf { it.isNotBlank() }
    }

    /**
     * Slug a partir do Intent que acordou o app, cobrindo os dois caminhos:
     * ACTION_VIEW (App Link, com o site no ar) e ACTION_NDEF_DISCOVERED (tag
     * encostada com o app em primeiro plano ou escolhido pelo Android).
     */
    fun extrairSlugDeIntent(intent: Intent?): String? {
        if (intent == null) return null

        extrairSlug(intent.data)?.let { return it }

        // Em NDEF_DISCOVERED o payload chega nos extras, não em intent.data.
        val raw = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES) ?: return null
        for (p in raw) {
            val msg = p as? NdefMessage ?: continue
            for (registro in msg.records) {
                val uri = try { registro.toUri() } catch (_: Exception) { null }
                extrairSlug(uri)?.let { return it }
            }
        }
        return null
    }

    // ── Escrita na tag ────────────────────────────────────────────────────────

    /** Grava a URL na tag. Retorna true em sucesso. */
    fun escreverUrl(tag: Tag, url: String): Boolean {
        val mensagem = NdefMessage(arrayOf(NdefRecord.createUri(url)))

        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                if (!ndef.isWritable) {
                    Log.w("NFC", "Tag somente leitura")
                    ndef.close()
                    return false
                }
                if (ndef.maxSize < mensagem.toByteArray().size) {
                    Log.w("NFC", "Tag sem espaço suficiente")
                    ndef.close()
                    return false
                }
                ndef.writeNdefMessage(mensagem)
                ndef.close()
                Log.d("NFC", "URL gravada: $url")
                true
            } else {
                // Tag ainda não formatada — tenta formatar e gravar
                val formatable = NdefFormatable.get(tag)
                if (formatable != null) {
                    formatable.connect()
                    formatable.format(mensagem)
                    formatable.close()
                    Log.d("NFC", "Tag formatada e URL gravada: $url")
                    true
                } else {
                    Log.w("NFC", "Tag não suporta NDEF")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e("NFC", "Erro ao gravar tag: ${e.message}")
            false
        }
    }

    // ── Leitura da tag ────────────────────────────────────────────────────────

    /**
     * Lê o slug de uma tag já gravada, sem passar pelo Android.
     * Usado pelo modo "Ler tag" dentro do app, que funciona offline.
     */
    fun lerSlug(tag: Tag): String? {
        return try {
            val ndef = Ndef.get(tag) ?: return null
            ndef.connect()
            val mensagem = ndef.ndefMessage ?: ndef.cachedNdefMessage
            ndef.close()
            mensagem?.records?.firstNotNullOfOrNull { registro ->
                val uri = try { registro.toUri() } catch (_: Exception) { null }
                extrairSlug(uri)
            }
        } catch (e: Exception) {
            Log.e("NFC", "Erro ao ler tag: ${e.message}")
            null
        }
    }
}
