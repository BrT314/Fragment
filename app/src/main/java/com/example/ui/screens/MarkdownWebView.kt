package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream

private const val NOTE_PAGE_URL = "https://appassets.androidplatform.net/assets/math/index.html"

/**
 * Reading mode for a note: one WebView, loaded from bundled assets, rendering
 * Markdown with markdown-it and math with KaTeX. Everything (CSS, JS, fonts)
 * ships inside the APK and every non-asset request is refused, so the view
 * never touches the network.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MarkdownWebView(
    title: String,
    tagNames: List<String>,
    body: String,
    searchQuery: String,
    activeMatchIndex: Int,
    modifier: Modifier = Modifier,
    onMatchCount: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    var pageReady by remember { mutableStateOf(false) }

    val webView = remember {
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()

        WebView(context).apply {
            setBackgroundColor(0xFFF7F6F2.toInt())
            settings.javaScriptEnabled = true
            settings.blockNetworkLoads = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.textZoom = 100
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            overScrollMode = ViewGroup.OVER_SCROLL_NEVER
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    assetLoader.shouldInterceptRequest(request.url)?.let { return it }
                    // Not a bundled asset: answer with an empty body instead of
                    // letting the request leave the device.
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        ByteArrayInputStream(ByteArray(0))
                    )
                }

                override fun onPageFinished(view: WebView, url: String) {
                    super.onPageFinished(view, url)
                    pageReady = true
                }
            }
            loadUrl(NOTE_PAGE_URL)
        }
    }

    LaunchedEffect(pageReady, title, tagNames, body) {
        if (!pageReady) return@LaunchedEffect
        val payload = JSONObject().apply {
            put("title", title)
            put("body", body)
            put("tags", JSONArray(tagNames))
        }
        webView.evaluateJavascript("window.renderNote($payload)", null)
    }

    LaunchedEffect(pageReady, searchQuery, activeMatchIndex) {
        if (!pageReady) return@LaunchedEffect
        if (searchQuery.isBlank()) {
            webView.evaluateJavascript("window.clearSearch()") { onMatchCount(0) }
        } else {
            val query = JSONObject.quote(searchQuery)
            webView.evaluateJavascript("window.findInNote($query, $activeMatchIndex)") { value ->
                onMatchCount(value?.toIntOrNull() ?: 0)
            }
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )

    DisposableEffect(webView) {
        onDispose {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }
}
