package dev.axonpack.inlayer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.launch
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

@OptIn(ExperimentalForeignApi::class)
@Composable
public actual fun InlayerView(
    state: InlayerState,
    bridge: Bridge,
    modifier: Modifier,
    rules: List<RouteRule>,
    onNativeRoute: (path: String) -> Unit,
    media: MediaPolicy,
) {
    val scope = rememberCoroutineScope()
    // WebKit only takes a scheme handler before the web view exists, and keeps its delegates weakly.
    val delegate = remember { NavigationDelegate(rules, onNativeRoute) }
    delegate.rules = rules
    delegate.onNativeRoute = onNativeRoute
    val mediaDelegate = remember { MediaDelegate(media) }
    mediaDelegate.policy = media
    val webView =
        remember {
            lateinit var webView: WKWebView
            lateinit var transport: WebTransport
            transport =
                WebTransport { text, origin, mainFrame ->
                    scope.launch { bridge.receive(text, origin, mainFrame)?.let { transport.send(webView, it) } }
                }
            val configuration =
                WKWebViewConfiguration().apply {
                    setURLSchemeHandler(SchemeHandler(), IOS_SCHEME)
                    transport.install(userContentController)
                }
            webView = WKWebView(CGRectZero.readValue(), configuration)
            webView.navigationDelegate = delegate
            webView.UIDelegate = mediaDelegate
            webView.allowsBackForwardNavigationGestures = true
            bridge.origin = IOS_ORIGIN
            bridge.transport = { transport.send(webView, it) }
            state.bridge = bridge
            state.goBackHandler = { webView.canGoBack.also { if (it) webView.goBack() } }
            NSURL.URLWithString(IOS_ORIGIN + state.initialPath)?.let { webView.loadRequest(NSURLRequest(it)) }
            webView
        }
    DisposableEffect(webView) {
        onDispose {
            bridge.transport = null
            webView.configuration.userContentController.removeScriptMessageHandlerForName(NAME)
        }
    }
    UIKitView(
        factory = { webView },
        modifier = modifier,
        // Without it the page is hidden from VoiceOver (and from UI tests).
        properties = UIKitInteropProperties(isNativeAccessibilityEnabled = true),
    )
}
