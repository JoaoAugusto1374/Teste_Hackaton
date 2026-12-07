package com.genoboi.data.repository

import android.util.Log
import com.genoboi.data.local.dao.AnimalDao
import com.genoboi.data.local.dao.CicloCioDao
import com.genoboi.data.local.dao.EventoReprodutivoDao
import com.genoboi.data.local.entity.*
import com.genoboi.data.ml.PrenhezModelHelper
import com.genoboi.data.remote.SupabaseRepository
import com.genoboi.data.remote.dto.toDomain
import com.genoboi.domain.model.Animal
import com.genoboi.domain.model.EventoReprodutivo
import com.genoboi.domain.model.ResultadoPrenhez
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class AnimalRepository(
    private val animalDao: AnimalDao,
    private val eventoDao: EventoReprodutivoDao,
    private val cicloDao: CicloCioDao,
    private val modelHelper: PrenhezModelHelper? = null,
    private val remoteRepo: SupabaseRepository? = null
) {
    private val ioScope = CoroutineScope(Dispatchers.IO)

    // ── ML ────────────────────────────────────────────────────────────────────

    fun simularPrenhez(matriz: Animal, macho: Animal): ResultadoPrenhez? =
        modelHelper?.predict(matriz, macho)

    // ── Leitura ───────────────────────────────────────────────────────────────

    fun observarAnimais(): Flow<List<Animal>> {
        val produtorId = remoteRepo?.getProdutorId()
        return if (produtorId != null) {
            animalDao.observarPorProdutor(produtorId).map { list -> list.map { it.toDomain() } }
        } else {
            animalDao.observarTodos().map { list -> list.map { it.toDomain() } }
        }
    }

    suspend fun buscarAnimalPorId(id: Long): Animal? =
        animalDao.buscarPorId(id)?.toDomain()

    suspend fun buscarSupabaseId(id: Long): String? =
        animalDao.buscarPorId(id)?.supabaseId

    suspend fun contarAnimais(): Int {
        val produtorId = remoteRepo?.getProdutorId()
        return if (produtorId != null) {
            animalDao.contarPorProdutor(produtorId)
        } else {
            animalDao.contarTotal()
        }
    }

    fun observarEventos(animalId: Long): Flow<List<EventoReprodutivo>> =
        eventoDao.observarPorAnimal(animalId).map { list -> list.map { it.toDomain() } }

    // ── Escrita (local + sync remoto assíncrono) ───────────────────────────────

    /**
     * Grava o animal localmente e so depois tenta o servidor.
     *
     * A identidade (supabaseId e slugPublico) e gerada AQUI, no aparelho, em vez
     * de esperar o insert devolver o uuid do Postgres. E o que torna o NFC
     * utilizavel offline: assim que o animal e salvo, ja existe uma URL estavel
     * para gravar na tag, mesmo sem nenhuma rede. Quando a sincronizacao
     * acontecer, o servidor recebe esse mesmo id e nada diverge.
     */
    suspend fun salvarAnimal(animal: Animal): Long {
        val produtorId = remoteRepo?.getProdutorId()
        val comIdentidade = animal.copy(
            supabaseId  = animal.supabaseId  ?: UUID.randomUUID().toString(),
            slugPublico = animal.slugPublico ?: UUID.randomUUID().toString()
        )
        val localId = animalDao.inserir(comIdentidade.toEntity(produtorId))

        remoteRepo?.let { remote ->
            ioScope.launch {
                val supabaseId = remote.inserirAnimal(comIdentidade.copy(id = localId))
                if (supabaseId != null && supabaseId != comIdentidade.supabaseId) {
                    // O servidor ignorou o id enviado (base antiga). Acompanha.
                    animalDao.buscarPorId(localId)?.let { existing ->
                        animalDao.atualizar(existing.copy(supabaseId = supabaseId))
                    }
                }
            }
        }
        return localId
    }

    // ── NFC ───────────────────────────────────────────────────────────────────

    /** Resolve o animal apontado por uma tag. Funciona sem rede. */
    suspend fun buscarPorSlug(slug: String): Animal? =
        animalDao.buscarPorSlug(slug)?.toDomain()

    /**
     * Garante que o animal tenha identidade publica antes de gravar a tag.
     * Cobre os animais criados antes desta versao, que nasceram sem slug.
     */
    suspend fun garantirIdentidade(localId: Long): Animal? {
        val entity = animalDao.buscarPorId(localId) ?: return null
        if (entity.supabaseId != null && entity.slugPublico != null) return entity.toDomain()

        val supabaseId = entity.supabaseId  ?: UUID.randomUUID().toString()
        val slug       = entity.slugPublico ?: UUID.randomUUID().toString()
        animalDao.definirIdentidade(localId, supabaseId, slug)

        val atualizado = entity.copy(supabaseId = supabaseId, slugPublico = slug)
        remoteRepo?.let { remote ->
            ioScope.launch { remote.salvarIdentidade(atualizado.toDomain(), supabaseId) }
        }
        return atualizado.toDomain()
    }

    /** Marca que a tag foi gravada. Local primeiro; servidor quando der. */
    suspend fun registrarNfcGravada(localId: Long) {
        val quando = java.time.Instant.now().toString()
        animalDao.marcarNfcGravada(localId, quando)
        val entity = animalDao.buscarPorId(localId) ?: return
        val supabaseId = entity.supabaseId ?: return
        remoteRepo?.let { remote ->
            ioScope.launch { remote.marcarNfc(supabaseId, quando) }
        }
    }

    suspend fun atualizarAnimal(animal: Animal) {
        val produtorId = remoteRepo?.getProdutorId()
        animalDao.atualizar(animal.toEntity(produtorId).copy(
            supabaseId = animalDao.buscarPorId(animal.id)?.supabaseId
        ))

        remoteRepo?.let { remote ->
            val supabaseId = animalDao.buscarPorId(animal.id)?.supabaseId
            ioScope.launch {
                if (supabaseId != null) {
                    remote.atualizarAnimal(animal, supabaseId)
                } else {
                    val newId = remote.inserirAnimal(animal)
                    if (newId != null) {
                        animalDao.buscarPorId(animal.id)?.let {
                            animalDao.atualizar(it.copy(supabaseId = newId))
                        }
                    }
                }
            }
        }
    }

    suspend fun deletarAnimal(id: Long) {
        val supabaseId = animalDao.buscarPorId(id)?.supabaseId
        animalDao.deletarPorId(id)
        if (supabaseId != null) {
            remoteRepo?.let { remote ->
                ioScope.launch { remote.deletarAnimal(supabaseId) }
            }
        }
    }

    suspend fun salvarEvento(evento: EventoReprodutivo): Long {
        val localId = eventoDao.inserir(evento.toEntity())
        remoteRepo?.let { remote ->
            ioScope.launch {
                val supabaseAnimalId = animalDao.buscarPorId(evento.animalId)?.supabaseId
                if (supabaseAnimalId != null) {
                    remote.inserirEvento(evento, supabaseAnimalId)
                }
            }
        }
        return localId
    }

    // ── Sync inicial ──────────────────────────────────────────────────────────

    suspend fun sincronizarDeRemoto() {
        val remote = remoteRepo ?: return
        val produtorId = remote.getProdutorId() ?: return
        
        // Antes de sincronizar animais, garante que o perfil local está batendo com o do servidor
        try {
            val user = remote.getUsuarioLogado()
            if (user != null) {
                val produtorDto = remote.buscarProdutorPorUserId(user.id)
                if (produtorDto != null) {
                    val entity = ProdutorEntity(
                        supabaseId = produtorDto.id ?: "",
                        userId = user.id,
                        email = user.email ?: "",
                        senhaHash = "", 
                        nome = produtorDto.nome,
                        nomeFazenda = produtorDto.nomeFazenda ?: "",
                        municipio = produtorDto.municipio,
                        estado = produtorDto.estado
                    )
                    animalDao.salvarProdutor(entity)
                    Log.d("Supabase", "Perfil Sincronizado do Servidor: ${produtorDto.nome} (ID=${produtorDto.id})")
                }
            }
        } catch (e: Exception) {
            Log.w("Supabase", "Não foi possível atualizar perfil: ${e.message}")
        }

        try {
            val remotos = remote.listarAnimais()
            for (dto in remotos) {
                val supabaseId = dto.id ?: continue
                val animal = dto.toDomain()
                val existente = animalDao.buscarPorSupabaseId(supabaseId)
                if (existente == null) {
                    val localId = animalDao.inserir(
                        animal.toEntity(produtorId).copy(supabaseId = supabaseId)
                    )
                    Log.d("Supabase", "Importado do remoto: ${animal.nome} (localId=$localId)")
                } else {
                    animalDao.atualizar(
                        animal.toEntity(produtorId).copy(id = existente.id, supabaseId = supabaseId)
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("Supabase", "Erro na sincronização: ${e.message}")
        }
    }
}
