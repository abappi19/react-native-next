package dev.axonpack.inlayer

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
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
import dev.axonpack.inlaid.InlaidBridge
import dev.axonpack.inlaid.InlaidFiles
import dev.axonpack.inlaid.InlaidRequestInterceptor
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
    val origin = InlaidRequestInterceptor.ORIGIN

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                val interceptor = InlaidRequestInterceptor(InlaidFiles.assets(context.assets, "inlayer-www"))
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

                        override fun onPageStarted(
                            view: WebView,
                            url: String?,
                            favicon: Bitmap?,
                        ) = bridge.pageStarted()

                        override fun doUpdateVisitedHistory(
                            view: WebView,
                            url: String?,
                            isReload: Boolean,
                        ) {
                            canGoBack = view.canGoBack()
                        }
                    }
                // The core transport only passes on messages from the main frame on the app origin.
                lateinit var transport: InlaidBridge
                transport =
                    InlaidBridge(this, origin) { text ->
                        scope.launch { bridge.receive(text, origin, mainFrame = true)?.let(transport::send) }
                    }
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
