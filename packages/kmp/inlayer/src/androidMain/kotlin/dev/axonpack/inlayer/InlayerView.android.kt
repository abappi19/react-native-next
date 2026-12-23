package dev.axonpack.inlayer

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
public actual fun InlayerView(
    state: InlayerState,
    bridge: Bridge,
    modifier: Modifier,
    rules: List<RouteRule>,
    onNativeRoute: (path: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentRules by rememberUpdatedState(rules)
    val currentOnNativeRoute by rememberUpdatedState(onNativeRoute)
    var canGoBack by remember { mutableStateOf(false) }
    val origin = InlayerRequestInterceptor.ORIGIN

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                val interceptor = InlayerRequestInterceptor(InlayerFiles.assets(context.assets))
                webViewClient =
                    object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest,
                        ) = interceptor.intercept(request)

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            if (!request.isForMainFrame) return false
                            val (target, path) = routeTarget(request.url.toString(), origin, currentRules)
                            when (target) {
                                RouteTarget.Web -> return false
                                RouteTarget.Native -> currentOnNativeRoute(path)
                                RouteTarget.External -> context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                            }
                            return true
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView,
                            url: String?,
                            isReload: Boolean,
                        ) {
                            canGoBack = view.canGoBack()
                        }
                    }
                lateinit var transport: InlayerBridge
                transport =
                    InlayerBridge(this, origin) { text, sender ->
                        scope.launch { bridge.receive(text, sender.origin, sender.isMainFrame)?.let(transport::send) }
                    }
                // ponytail: belongs in native/android's InlayerBridge so every host shares it; move it there.
                check(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    "This WebView is too old for the inlayer bridge (no DOCUMENT_START_SCRIPT)."
                }
                WebViewCompat.addDocumentStartJavaScript(
                    this,
                    "window.__inlayerTransport.postMessage(\"${Bridge.LOAD_MARKER}\")",
                    setOf(origin),
                )
                bridge.origin = origin
                bridge.transport = transport::send
                state.bridge = bridge
                state.goBackHandler = { canGoBack().also { if (it) goBack() } }
                loadUrl(origin + state.initialPath)
            }
        },
        onRelease = {
            bridge.transport = null
            it.destroy()
        },
    )
    BackHandler(enabled = canGoBack) { state.goBack() }
}
