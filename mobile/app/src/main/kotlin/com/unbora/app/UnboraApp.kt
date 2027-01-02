package com.unbora.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.unbora.app.data.CatalogCache
import com.unbora.app.data.SessionStore
import com.unbora.app.data.Steps
import com.unbora.app.data.Store
import com.unbora.core.AccountApi
import com.unbora.core.InsightApi
import com.unbora.core.MapTiles
import com.unbora.core.UnboraApi
import io.sentry.android.core.SentryAndroid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.Cache
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class UnboraApp : Application(), SingletonImageLoader.Factory {
    private val http by lazy {
        OkHttpClient.Builder()
            .dns(PatientDns())
            .connectTimeout(6, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            // a Wikipedia recusa pedidos sem um User-Agent que diga qual é o app
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
            }
            .build()
    }

    val api by lazy { UnboraApi(http, BuildConfig.API_URL) }
    val account by lazy { AccountApi(http, BuildConfig.API_URL) }
    val insight by lazy { InsightApi(http, BuildConfig.API_URL) }
    val sessions by lazy { SessionStore(this) }
    val steps by lazy { Steps(CoroutineScope(SupervisorJob() + Dispatchers.IO), insight, sessions) }
    val tiles by lazy { MapTiles(http.newBuilder().dispatcher(Dispatcher()).cache(Cache(cacheDir.resolve("mapa"), 60L * 1024 * 1024)).build()) }
    val store by lazy { Store(this) }
    val catalogs by lazy { CatalogCache(filesDir.resolve("catalog")) }

    override fun onCreate() {
        super.onCreate()
        // só travamento, sem dados da pessoa; o build de teste não envia
        if (!BuildConfig.DEBUG) SentryAndroid.init(this) { options ->
            options.dsn = SENTRY_DSN
            options.isSendDefaultPii = false
            options.release = "unbora-app@${BuildConfig.VERSION_NAME}"
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // fila própria: uma foto que demora não segura as buscas da API, que vão ao mesmo servidor
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { http.newBuilder().dispatcher(Dispatcher()).build() })) }
            .crossfade(true)
            .build()

    private companion object {
        /** Endereço público: só aceita envio de erro. */
        const val SENTRY_DSN = "https://e3e7868956445b199d1ebf59fdccf15b@o4512530061000704.ingest.us.sentry.io/4512704241795072"
        const val USER_AGENT = "Unbora/${BuildConfig.VERSION_NAME} (Android; https://unbora.com.br)"
    }
}

/** Rede ruim perde consultas de DNS: tenta de novo e, se não vier nada, usa o último endereço que funcionou. */
private class PatientDns : Dns {
    private val last = ConcurrentHashMap<String, List<InetAddress>>()

    override fun lookup(hostname: String): List<InetAddress> {
        repeat(TRIES - 1) {
            try {
                return remember(hostname)
            } catch (_: UnknownHostException) {
            }
        }
        return try {
            remember(hostname)
        } catch (e: UnknownHostException) {
            last[hostname] ?: throw e
        }
    }

    private fun remember(hostname: String) = Dns.SYSTEM.lookup(hostname).also { last[hostname] = it }

    private companion object {
        const val TRIES = 3
    }
}
