package dev.axonpack.inlayer

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

/**
 * The bridge's transport (`spec/RPC.md`) on any `WebView`, whoever created it. It puts the private
 * `window.__inlayerTransport` into pages from [origin] only, for the web package, hands every
 * message to [onMessage] with its sender, and [send]s to the page as an `__inlayer` event. Attach it before loading the page. The protocol on
 * top (ids, `$` methods, the ready queue) is the host's. [onLoad] runs when a new document starts in
 * the main frame, always before that document's messages: reset the ready queue there.
 */
/** Where a message came from: its frame's origin, and whether that frame is the main one. */
data class InlayerSender(val origin: String, val isMainFrame: Boolean)

class InlayerBridge(
  private val webView: WebView,
  private val origin: String = InlayerRequestInterceptor.ORIGIN,
  private val onLoad: () -> Unit = {},
  private val onMessage: (text: String, sender: InlayerSender) -> Unit,
) {
  init {
    for (feature in listOf(WebViewFeature.WEB_MESSAGE_LISTENER, WebViewFeature.DOCUMENT_START_SCRIPT)) {
      check(WebViewFeature.isFeatureSupported(feature)) { "This WebView is too old for the inlayer bridge (no $feature)." }
    }
    WebViewCompat.addWebMessageListener(webView, TRANSPORT, setOf(origin)) { _, message, sourceOrigin, isMainFrame, _ ->
      val text = message.data ?: return@addWebMessageListener
      // Only the main frame's marker counts; a frame's own document doesn't reset the page.
      if (text == LOAD_MARKER) {
        if (isMainFrame) onLoad()
        return@addWebMessageListener
      }
      // The host checks the sender, so it can answer FORBIDDEN in the order spec/RPC.md gives.
      onMessage(text, InlayerSender(sourceOrigin.toString(), isMainFrame))
    }
  }

  // Runs before page scripts, on the same channel as the page's messages, so it beats `ready`.
  private val loadScript: ScriptHandler =
    WebViewCompat.addDocumentStartJavaScript(webView, "$TRANSPORT.postMessage(\"$LOAD_MARKER\")", setOf(origin))

  /** Sends [text] to the page, but only while the main frame is on [origin]. Safe from any thread. */
  fun send(text: String) {
    webView.post {
      if (originOf(webView.url) != origin) return@post
      webView.evaluateJavascript(
        "window.dispatchEvent(new MessageEvent(\"$EVENT\",{data:${JSONObject.quote(text)}}))",
        null,
      )
    }
  }

  /** Removes the transport from pages loaded after this. */
  fun detach() {
    loadScript.remove()
    WebViewCompat.removeWebMessageListener(webView, TRANSPORT)
  }

  private fun originOf(url: String?): String? {
    val uri = url?.let(Uri::parse) ?: return null
    val port = if (uri.port == -1) "" else ":${uri.port}"
    return "${uri.scheme}://${uri.host}$port"
  }

  // Internal to the protocol: only the web package uses them.
  private companion object {
    const val TRANSPORT = "__inlayerTransport"
    const val EVENT = "__inlayer"
    const val LOAD_MARKER = "__inlayer:load"
  }
}
