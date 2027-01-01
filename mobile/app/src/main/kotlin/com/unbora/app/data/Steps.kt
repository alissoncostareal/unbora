package com.unbora.app.data

import com.unbora.core.InsightApi
import com.unbora.core.Refused
import com.unbora.core.ScreenTime
import com.unbora.core.Step
import com.unbora.core.Trace
import com.unbora.core.Place
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Junta os passos e os tempos de tela e os envia em lotes. Sem rede, espera a próxima vez. */
class Steps(private val scope: CoroutineScope, private val api: InsightApi, private val sessions: SessionStore) {
    private val traces = ArrayDeque<Trace>()
    private val times = ArrayDeque<ScreenTime>()
    private val sending = Mutex()

    fun add(step: Step, place: Place) = add(Trace(step, place))

    fun add(trace: Trace) {
        if (push(traces, trace) >= BATCH) flush()
    }

    fun time(page: String, metric: String, ms: Long) {
        push(times, ScreenTime(page, metric, ms.toDouble()))
    }

    fun flush() {
        scope.launch {
            sending.withLock {
                send(traces) { api.usage(sessions.device(), it, sessions.session()?.token) }
                send(times) { api.timings(it) }
            }
        }
    }

    /** Ao apagar o histórico ou sair, o que ainda não foi enviado não pode ir depois. */
    fun drop() = synchronized(traces) { traces.clear() }

    private fun <T> push(queue: ArrayDeque<T>, item: T): Int = synchronized(queue) {
        queue.addLast(item)
        while (queue.size > MAX) queue.removeFirst()
        queue.size
    }

    private suspend fun <T> send(queue: ArrayDeque<T>, call: suspend (List<T>) -> Unit) {
        while (true) {
            val batch = synchronized(queue) { List(minOf(queue.size, InsightApi.MAX_ITEMS)) { queue.removeFirst() } }
            if (batch.isEmpty()) return
            try {
                call(batch)
            } catch (e: IOException) {
                // recusado não adianta repetir, a não ser que tenha sido por excesso ou erro do servidor
                if (e is Refused && e.code < 500 && e.code != 429) continue
                synchronized(queue) { queue.addAll(0, batch) }
                return
            }
        }
    }

    private companion object {
        const val BATCH = 15
        const val MAX = 200
    }
}
