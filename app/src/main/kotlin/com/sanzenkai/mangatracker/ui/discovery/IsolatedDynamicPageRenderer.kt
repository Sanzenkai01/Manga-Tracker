package com.sanzenkai.mangatracker.ui.discovery

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sanzenkai.mangatracker.core.data.network.DnsPublicHostResolver
import com.sanzenkai.mangatracker.core.data.network.SameOriginWebResourceFetcher
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val MAX_RENDERED_HTML_CHARS = 2 * 1024 * 1024
private const val MAX_TOTAL_RESOURCE_BYTES = 16L * 1024 * 1024
private const val RENDER_TIMEOUT_MILLIS = 15_000L
private const val PICKER_TIMEOUT_MILLIS = 60_000L

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun IsolatedDynamicPageRenderer(
    url: String,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    onRendered: (pageUrl: String, html: String) -> Unit,
    onChapterLinkSelected: (chapterUrl: String, pageUrl: String, html: String) -> Unit = { _, _, _ -> },
    onFailure: () -> Unit,
) {
    val policy = remember(url) {
        IsolatedWebViewNetworkPolicy(url, DnsPublicHostResolver())
    }
    val resourceFetcher = remember(url) { SameOriginWebResourceFetcher(url) }
    val latestOnRendered by rememberUpdatedState(onRendered)
    val latestOnChapterLinkSelected by rememberUpdatedState(onChapterLinkSelected)
    val latestOnFailure by rememberUpdatedState(onFailure)
    val completed = remember(url) { AtomicBoolean(false) }
    val totalResourceBytes = remember(url) { AtomicLong(0L) }
    var webView by remember(url) { mutableStateOf<WebView?>(null) }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(320.dp),
        factory = { viewContext ->
            var mainFrameUrl: String? = null
            WebView(viewContext).apply {
                WebView.setWebContentsDebuggingEnabled(false)
                CookieManager.getInstance().setAcceptCookie(false)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                clearCache(true)
                clearHistory()
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    allowFileAccessFromFileURLs = false
                    allowUniversalAccessFromFileURLs = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    domStorageEnabled = false
                    databaseEnabled = false
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(false)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        safeBrowsingEnabled = true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        if (selectionMode) {
                            val allowed = policy.allows(
                                request.url.toString(),
                                countRequest = false,
                                checkPublicHost = false,
                            )
                            if (allowed && request.isForMainFrame && request.hasGesture() &&
                                completed.compareAndSet(false, true)
                            ) {
                                view.evaluateJavascript(renderedHtmlScript()) { encodedHtml ->
                                    val html = decodeRenderedHtml(encodedHtml)
                                    if (html.isNullOrBlank() ||
                                        html.length > MAX_RENDERED_HTML_CHARS
                                    ) {
                                        latestOnFailure()
                                    } else {
                                        latestOnChapterLinkSelected(
                                            request.url.toString(),
                                            mainFrameUrl ?: url,
                                            html,
                                        )
                                    }
                                }
                            }
                            return true
                        }
                        return !policy.allows(
                            request.url.toString(),
                            countRequest = false,
                            checkPublicHost = false,
                        )
                    }

                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        if (request.method != "GET" ||
                            !policy.allows(request.url.toString())
                        ) {
                            if (request.isForMainFrame &&
                                completed.compareAndSet(false, true)
                            ) {
                                latestOnFailure()
                            }
                            return blockedResponse()
                        }
                        val resource = resourceFetcher.fetch(request.url.toString())
                        if (resource == null ||
                            totalResourceBytes.addAndGet(resource.body.size.toLong()) >
                            MAX_TOTAL_RESOURCE_BYTES
                        ) {
                            if (request.isForMainFrame &&
                                completed.compareAndSet(false, true)
                            ) {
                                latestOnFailure()
                            }
                            return blockedResponse()
                        }
                        return WebResourceResponse(
                            resource.mimeType,
                            resource.encoding,
                            resource.statusCode,
                            resource.reasonPhrase,
                            resource.headers,
                            ByteArrayInputStream(resource.body),
                        )
                    }

                    override fun onPageStarted(
                        view: WebView,
                        url: String,
                        favicon: Bitmap?,
                    ) {
                        mainFrameUrl = url
                        if (!policy.allows(
                                url,
                                countRequest = false,
                                checkPublicHost = false,
                            )
                        ) {
                            view.stopLoading()
                            if (completed.compareAndSet(false, true)) latestOnFailure()
                        }
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        if (selectionMode || completed.get() || url != mainFrameUrl) return
                        Handler(Looper.getMainLooper()).postDelayed({
                            if (completed.get()) return@postDelayed
                            view.evaluateJavascript(renderedHtmlScript()) { encodedHtml ->
                                val html = decodeRenderedHtml(encodedHtml)
                                if (!completed.compareAndSet(false, true)) {
                                    return@evaluateJavascript
                                }
                                if (html.isNullOrBlank() ||
                                    html.length > MAX_RENDERED_HTML_CHARS ||
                                    !policy.allows(
                                        url,
                                        countRequest = false,
                                        checkPublicHost = false,
                                    )
                                ) {
                                    latestOnFailure()
                                } else {
                                    latestOnRendered(url, html)
                                }
                            }
                        }, 750L)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame &&
                            completed.compareAndSet(false, true)
                        ) {
                            latestOnFailure()
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView,
                        handler: SslErrorHandler,
                        error: android.net.http.SslError,
                    ) {
                        handler.cancel()
                        if (completed.compareAndSet(false, true)) latestOnFailure()
                    }

                    override fun onRenderProcessGone(
                        view: WebView,
                        detail: android.webkit.RenderProcessGoneDetail,
                    ): Boolean {
                        if (completed.compareAndSet(false, true)) latestOnFailure()
                        return true
                    }
                }
                webView = this
                loadUrl(url)
            }
        },
        update = {},
    )

    DisposableEffect(url, webView) {
        val handler = Handler(Looper.getMainLooper())
        val timeout = Runnable {
            if (completed.compareAndSet(false, true)) {
                webView?.stopLoading()
                latestOnFailure()
            }
        }
        handler.postDelayed(
            timeout,
            if (selectionMode) PICKER_TIMEOUT_MILLIS else RENDER_TIMEOUT_MILLIS,
        )
        onDispose {
            handler.removeCallbacks(timeout)
            completed.set(true)
            webView?.apply {
                stopLoading()
                webChromeClient = null
                webViewClient = WebViewClient()
                destroy()
            }
            webView = null
        }
    }
}

private fun renderedHtmlScript() =
    "(function(){var d=document.documentElement;" +
        "return d?d.outerHTML.substring(0,${MAX_RENDERED_HTML_CHARS + 1}):'';})()"

private fun decodeRenderedHtml(encodedHtml: String): String? = runCatching {
    JSONTokener(encodedHtml).nextValue() as? String
}.getOrNull()

private fun blockedResponse() = WebResourceResponse(
    "text/plain",
    "utf-8",
    403,
    "Blocked by Manga Tracker",
    mapOf("Cache-Control" to "no-store"),
    ByteArrayInputStream(ByteArray(0)),
)
