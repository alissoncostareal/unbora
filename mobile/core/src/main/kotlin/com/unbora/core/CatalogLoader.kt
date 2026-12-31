package com.unbora.core

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.SerializationException
import java.io.IOException

/** Junta várias buscas, porque a API devolve no máximo 50 lugares em cada uma. */
class CatalogLoader(private val search: suspend (City, String) -> List<Place>) {

    data class Result(
        val places: List<Place>,
        /** false quando alguma busca falhou: a lista serve, mas não deve substituir uma completa. */
        val complete: Boolean,
    )

    /**
     * Cidade nova responde vazio enquanto a API importa os lugares. Nesse caso avisa por [onPreparing]
     * e tenta de novo até [attempts] vezes. Lança [IOException] se nenhuma busca responder.
     */
    suspend fun load(city: City, attempts: Int = 20, waitMs: Long = 15_000, onPreparing: suspend () -> Unit = {}): Result {
        repeat(attempts - 1) {
            // uma busca basta para saber se a importação terminou
            if (search(city, "").isNotEmpty()) return all(city)
            onPreparing()
            delay(waitMs)
        }
        return all(city)
    }

    private suspend fun all(city: City): Result = coroutineScope {
        val gate = Semaphore(4)
        val answers = QUERIES.map { query ->
            async {
                gate.withPermit {
                    try {
                        search(city, query)
                    } catch (_: IOException) {
                        null
                    } catch (_: SerializationException) {
                        null
                    }
                }
            }
        }.map { it.await() }
        val found = answers.filterNotNull()
        if (found.isEmpty()) throw IOException("nenhuma busca respondeu")
        Result(found.flatten().distinctBy { it.id }, complete = found.size == answers.size)
    }

    companion object {
        val QUERIES = listOf(
            "", "bar", "cafe", "restaurante", "museu", "cultura", "cinema", "parque", "praia", "sorvete", "balada",
        )
    }
}
