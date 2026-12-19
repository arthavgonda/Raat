package com.example.raat.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.example.raat.BuildConfig
import com.example.raat.Lang
import com.example.raat.LocalStrings
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Pine
import com.example.raat.ui.theme.Wool

/**
 * An NGO's sign-up, then its dashboard, inside the app: the web app's own pages, so there is one dashboard
 * to keep, drawn in the app's look and language with the app's bar on top. Nobody is sent to a browser.
 * [registered]: the page says the NGO's name once there is one, so the profile can offer the dashboard.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NgoPage(lang: Lang, dark: Boolean, ngo: String, locationOn: Boolean, coord: String = "", registered: (String) -> Unit, close: () -> Unit) {
    val s = LocalStrings.current
    val onName by rememberUpdatedState(registered)
    val onClose by rememberUpdatedState(close)
    val holder = remember { arrayOfNulls<WebView>(1) }
    BackHandler { holder[0]?.takeIf { it.canGoBack() }?.goBack() ?: onClose() }
    val base = BuildConfig.API_URL.trimEnd('/')
    Column(Modifier.fillMaxSize().background(Pine).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().zIndex(1f).shadow(6.dp).background(Fir).knitted().padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Round(Glyph.Back, s.back, Wool, Pine, true, 44.dp) { onClose() }
            Text(if (ngo.isEmpty()) s.ngoTitle else ngo, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
        }
        AndroidView(
            factory = { ctx ->
                WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
                WebView(ctx).apply {
                    holder[0] = this
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(Pine.toArgb())
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.setGeolocationEnabled(true)
                    settings.setSupportZoom(false)
                    // Only Raat's own page is ever loaded here, and it can say only these three things.
                    addJavascriptInterface(object {
                        @JavascriptInterface fun registered(name: String) = post { onName(name.take(60)) }
                        @JavascriptInterface fun close() = post { onClose() }
                        // The join link, through Android's share sheet: WhatsApp, SMS, anything on the phone.
                        @JavascriptInterface fun share(title: String, text: String) = post {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, title.take(200)).putExtra(Intent.EXTRA_TEXT, text.take(2000))
                            runCatching { context.startActivity(Intent.createChooser(send, title.take(200))) }
                        }
                    }, "RaatApp")
                    webChromeClient = object : WebChromeClient() {
                        // Adding a shelter asks where it is: allowed when the app itself may know.
                        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) =
                            callback.invoke(origin, locationOn && origin.trimEnd('/') == base, false)
                    }
                    webViewClient = object : WebViewClient() {
                        // Raat's pages stay here; calls, maps and anything else open in their own apps.
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (request.url.toString().startsWith("$base/")) return false
                            runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                            return true
                        }
                    }
                    val link = if (coord.isEmpty()) "" else "&coord=" + android.net.Uri.encode(coord)
                    loadUrl("$base/?app=1&look=${if (dark) "dark" else "light"}&lang=${if (lang == Lang.HI) "hi" else "en"}$link")
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            onRelease = { holder[0] = null; it.destroy() },
        )
    }
}

