package dev.axonpack.inlayer

import kotlinx.serialization.json.JsonPrimitive
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.darwin.NSObject

internal const val NAME = "__inlayer"
private const val PAGE_SCRIPT =
    "Object.defineProperty(window, \"__inlayerTransport\", { value: Object.freeze({" +
        " postMessage: function (text) { window.webkit.messageHandlers.__inlayer.postMessage(String(text)); } }) });" +
        " window.webkit.messageHandlers.__inlayer.postMessage(\"__inlayer:load\");"

/**
 * The bridge's transport on iOS (`spec/RPC.md`): puts the private `window.__inlayerTransport` into
 * the main frame and passes each message, with its frame and origin, to [onMessage].
 */
internal class WebTransport(
    private val onMessage: (text: String, origin: String, mainFrame: Boolean) -> Unit,
) : NSObject(),
    WKScriptMessageHandlerProtocol {
    fun install(controller: WKUserContentController) {
        controller.addUserScript(
            WKUserScript(PAGE_SCRIPT, WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart, true),
        )
        controller.addScriptMessageHandler(this, NAME)
    }

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage,
    ) {
        val text = didReceiveScriptMessage.body as? String ?: return
        val frame = didReceiveScriptMessage.frameInfo
        val origin =
            frame.securityOrigin.let {
                "${it.protocol}://${it.host}" +
                    if (it.port ==
                        0L
                    ) {
                        ""
                    } else {
                        ":${it.port}"
                    }
            }
        onMessage(text, origin, frame.isMainFrame())
    }

    /** Sends [text] to the page, but only while the main frame is on the app origin. */
    fun send(
        webView: WKWebView,
        text: String,
    ) {
        val url = webView.URL?.absoluteString ?: return
        if (url != IOS_ORIGIN && !url.startsWith("$IOS_ORIGIN/")) return
        webView.evaluateJavaScript(
            "window.dispatchEvent(new MessageEvent(\"$NAME\",{data:${JsonPrimitive(text)}}))",
            null,
        )
    }
}
