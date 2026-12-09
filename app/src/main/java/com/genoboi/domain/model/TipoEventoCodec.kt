package com.genoboi.domain.model

/**
 * Tradutor unico do tipo de evento reprodutivo.
 *
 * O problema que isto resolve: o aplicativo sempre gravou no Supabase
 * `cio`, `inseminacao`, `diagnostico`; o sistema web gravava, na mesma coluna,
 * `deteccao_cio`, `inseminacao_artificial`, `diagnostico_gestacao`. A coluna
 * `tipo` e texto livre, sem CHECK, entao o banco aceitava os dois e ninguem
 * reclamava — mas cada lado so entendia o proprio vocabulario, e um evento
 * registrado no celular nao aparecia no calendario do site, e vice-versa.
 *
 * Daqui para frente ha um vocabulario oficial, o curto, que e o documentado
 * em supabase_setup.sql. A LEITURA continua aceitando o vocabulario longo,
 * porque o que ja foi gravado pelo site continua no banco e nao pode sumir.
 *
 * O banco local tambem guardou historicamente o nome da constante Kotlin
 * ("CIO", "INSEMINACAO"), entao a leitura aceita essa forma tambem.
 */
object TipoEventoCodec {

    /** Como o tipo e gravado, no Supabase e no banco local. Forma oficial. */
    fun paraTexto(tipo: TipoEvento): String = when (tipo) {
        TipoEvento.CIO         -> "cio"
        TipoEvento.INSEMINACAO -> "inseminacao"
        TipoEvento.DIAGNOSTICO -> "diagnostico"
        TipoEvento.PARTO       -> "parto"
        TipoEvento.DESMAME     -> "desmame"
    }

    /**
     * Le qualquer uma das formas ja existentes. Devolve null no que nao
     * reconhecer, para quem chama decidir — nunca lanca excecao, porque isso
     * derrubaria a tela por causa de uma linha estranha no banco.
     */
    fun deTexto(valor: String?): TipoEvento? = when (valor?.trim()?.lowercase()) {
        "cio", "deteccao_cio", "detecao_cio"            -> TipoEvento.CIO
        "inseminacao", "inseminacao_artificial",
        "inseminação", "inseminacao_ia", "ia"           -> TipoEvento.INSEMINACAO
        "diagnostico", "diagnostico_gestacao",
        "diagnóstico", "diagnostico_prenhez"            -> TipoEvento.DIAGNOSTICO
        "parto"                                         -> TipoEvento.PARTO
        "desmame"                                       -> TipoEvento.DESMAME
        else                                            -> null
    }

    /** Versao com padrao, para onde um evento sem tipo ainda precisa aparecer. */
    fun deTextoOu(valor: String?, padrao: TipoEvento = TipoEvento.CIO): TipoEvento =
        deTexto(valor) ?: padrao
}
