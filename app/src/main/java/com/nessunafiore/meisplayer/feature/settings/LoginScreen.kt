package com.nessunafiore.meisplayer.feature.settings

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.feature.account.accountViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState

private const val LOGIN_URL = "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
// Sin la marca "wv": Google bloquea el inicio de sesión en WebViews que se anuncian como tales.
private const val CHROME_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/**
 * Inicio de sesión con Google dentro de la app (como en cualquier app normal). Al llegar a YouTube Music se leen
 * las cookies de la sesión, se guardan cifradas en el Keystore y se borran del WebView. Nunca se muestran ni se registran.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(nav: NavState) {
    val accounts = accountViewModel()
    val toast = LocalToast.current
    val done = stringResource(R.string.toast_cookiesSaved)
    var finished = remember { booleanArrayOf(false) }
    var web: WebView? = null
    DisposableEffect(Unit) { onDispose { web?.destroy() } }

    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.login_hint), color = Meis.palette.textMuted, modifier = Modifier.padding(horizontal = Space.s4, vertical = Space.s2))
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).also { w ->
                    web = w
                    w.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    w.settings.javaScriptEnabled = true
                    w.settings.domStorageEnabled = true
                    w.settings.userAgentString = CHROME_UA
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true); cm.setAcceptThirdPartyCookies(w, true)
                    w.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            if (finished[0] || url == null || !url.startsWith("https://music.youtube.com")) return
                            val raw = cm.getCookie("https://music.youtube.com") ?: return
                            val netscape = toNetscape(raw) ?: return
                            finished[0] = true
                            accounts.signIn(netscape)
                            cm.removeAllCookies(null); cm.flush()
                            toast(done)
                            nav.pop()
                        }
                    }
                    w.loadUrl(LOGIN_URL)
                }
            },
        )
    }
}

/** Convierte "a=b; c=d" al formato Netscape que ya entiende el resto de la app; null si aún no hay sesión. */
private fun toNetscape(header: String): String? {
    val pairs = header.split(';').mapNotNull { p -> p.trim().takeIf { '=' in it }?.let { it.substringBefore('=') to it.substringAfter('=') } }
    if (pairs.none { it.first == "SAPISID" || it.first == "__Secure-3PAPISID" }) return null
    return pairs.joinToString("\n") { (k, v) -> ".youtube.com\tTRUE\t/\tTRUE\t2147483647\t$k\t$v" }
}
