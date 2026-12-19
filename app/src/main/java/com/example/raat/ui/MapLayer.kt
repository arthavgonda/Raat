package com.example.raat.ui

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.example.raat.BuildConfig
import com.example.raat.ui.theme.Pine

/**
 * The map behind the report, duty, request and job screens: Raat's own map page (web/map.html, served
 * with the web app) in a WebView, so the Android and web maps are one. Mapbox draws it at night (by day in the light look), tilted,
 * with buildings in 3D; a volunteer's streets come from Amazon Location through Raat's API.
 *
 * It stays loaded between screens and is hidden, not removed, so going back to a map is instant.
 * [failed] is called if it cannot be drawn (no network, no WebGL, no token): the blanket comes back.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapLayer(state: String, shown: Boolean, modifier: Modifier, failed: () -> Unit) {
    val latest by rememberUpdatedState(state)
    val onFail by rememberUpdatedState(failed)
    var ready by remember { mutableStateOf(false) }
    // What the page was last given: the same state is not sent again on every redraw of the screen.
    val sent = remember { arrayOfNulls<String>(1) }
    AndroidView(
        factory = { ctx ->
            // In debug builds the page can be inspected from a computer, at chrome://inspect.
            WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
            WebView(ctx).apply {
                // Fill the space Compose gives it. Left at wrap-content, a WebView makes its page 0 tall, so a
                // page sized to 100% of the screen, like the map, draws nothing.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(Pine.toArgb())
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.setSupportZoom(false)
                // Only Raat's own page is ever loaded here, and it can say only this.
                addJavascriptInterface(object {
                    @JavascriptInterface fun failed() = post { onFail() }
                }, "RaatApp")
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        ready = true
                        sent[0] = latest
                        view.evaluateJavascript("window.raat&&raat.show($latest)", null)
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) onFail()
                    }

                    // Mapbox's links (credits, terms) open in the browser, never in place of the map.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        runCatching { view.context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, request.url)) }
                        return true
                    }
                }
                // "v": a phone that kept an old copy of the page for a day asks for this one.
                loadUrl(BuildConfig.API_URL.trimEnd('/') + "/web/map.html?v=3")
            }
        },
        modifier = modifier,
        update = { view ->
            view.visibility = if (shown) View.VISIBLE else View.INVISIBLE
            if (ready && shown && sent[0] != latest) {
                sent[0] = latest
                view.evaluateJavascript("window.raat&&raat.show($latest)", null)
            }
        },
    )
}
