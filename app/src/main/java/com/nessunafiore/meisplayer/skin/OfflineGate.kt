package com.nessunafiore.meisplayer.skin

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** Con un tema personalizado no se sale a internet: solo se dejan pasar las letras. */
class OfflineGate(private val closed: () -> Boolean) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (closed() && !allows(chain.request().url.host)) throw IOException("sin internet en este tema")
        return chain.proceed(chain.request())
    }

    companion object {
        private const val LYRICS = "lrclib.net"

        fun allows(host: String) = host == LYRICS || host.endsWith(".$LYRICS")
    }
}
