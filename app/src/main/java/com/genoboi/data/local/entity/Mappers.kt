package com.genoboi.data.local.entity

import com.genoboi.domain.model.*
import java.time.LocalDate

fun AnimalEntity.toDomain(): Animal = Animal(
    id                   = id,
    nome                 = nome,
    especie              = Especie.valueOf(especie),
    raca                 = raca,
    sexo                 = Sexo.valueOf(sexo),
    dataNascimento       = LocalDate.parse(dataNascimento),
    pesoKg               = pesoKg,
    escoreCorporal       = escoreCorporal,
    fazenda              = fazenda,
    fotoUrl              = fotoUrl,
    nomePai              = nomePai,
    racaPai              = racaPai,
    rfidPai              = rfidPai,
    nomeMae              = nomeMae,
    racaMae              = racaMae,
    rfidMae              = rfidMae,
    numeroPartos         = numeroPartos,
    abortos              = abortos,
    diasDesdeUltimoParto = diasDesdeUltimoParto,
    filhosNascidosMatriz = filhosNascidosMatriz,
    producaoLeiteDiaria  = producaoLeiteDiaria,
    qualidadeSemenMacho  = qualidadeSemenMacho,
    filhosNascidosMacho  = filhosNascidosMacho,
    parentescoEndogamia  = parentescoEndogamia,
    chancePrenhezGerada  = chancePrenhezGerada,
    prenhou              = prenhou,
    supabaseId           = supabaseId,
    slugPublico          = slugPublico,
    nfcAtivo             = nfcAtivo,
    nfcGravadaEm         = nfcGravadaEm,
    disponivelMatch      = disponivelMatch
)

fun Animal.toEntity(produtorId: String? = null): AnimalEntity = AnimalEntity(
    id                   = id,
    nome                 = nome,
    especie              = especie.name,
    raca                 = raca,
    sexo                 = sexo.name,
    dataNascimento       = dataNascimento.toString(),
    pesoKg               = pesoKg,
    escoreCorporal       = escoreCorporal,
    fazenda              = fazenda,
    fotoUrl              = fotoUrl,
    nomePai              = nomePai,
    racaPai              = racaPai,
    rfidPai              = rfidPai,
    nomeMae              = nomeMae,
    racaMae              = racaMae,
    rfidMae              = rfidMae,
    numeroPartos         = numeroPartos,
    abortos              = abortos,
    diasDesdeUltimoParto = diasDesdeUltimoParto,
    filhosNascidosMatriz = filhosNascidosMatriz,
    producaoLeiteDiaria  = producaoLeiteDiaria,
    qualidadeSemenMacho  = qualidadeSemenMacho,
    filhosNascidosMacho  = filhosNascidosMacho,
    parentescoEndogamia  = parentescoEndogamia,
    chancePrenhezGerada  = chancePrenhezGerada,
    prenhou              = prenhou,
    produtorSupabaseId   = produtorId,
    supabaseId           = supabaseId,
    slugPublico          = slugPublico,
    nfcAtivo             = nfcAtivo,
    nfcGravadaEm         = nfcGravadaEm,
    disponivelMatch      = disponivelMatch
)

fun EventoReprodutivoEntity.toDomain(): EventoReprodutivo = EventoReprodutivo(
    id                 = id,
    animalId           = animalId,
    // Tolerante de proposito: uma linha com tipo desconhecido (gravada pelo
    // site com o vocabulario antigo, por exemplo) nao pode derrubar a tela.
    tipo               = TipoEventoCodec.deTextoOu(tipo),
    data               = LocalDate.parse(data),
    observacao         = observacao,
    semenReprodutor    = semenReprodutor,
    tecnicoResponsavel = tecnicoResponsavel,
    scoreIaPrenhez     = scoreIaPrenhez,
    gestacaoConfirmada = gestacaoConfirmada
)

fun EventoReprodutivo.toEntity(): EventoReprodutivoEntity = EventoReprodutivoEntity(
    id                 = id,
    animalId           = animalId,
    tipo               = TipoEventoCodec.paraTexto(tipo),
    data               = data.toString(),
    observacao         = observacao,
    semenReprodutor    = semenReprodutor,
    tecnicoResponsavel = tecnicoResponsavel,
    scoreIaPrenhez     = scoreIaPrenhez,
    gestacaoConfirmada = gestacaoConfirmada
)
