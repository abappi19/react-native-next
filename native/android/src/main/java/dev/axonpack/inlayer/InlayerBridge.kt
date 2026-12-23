package dev.axonpack.inlayer

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

/**
 * The bridge's transport (`spec/RPC.md`) on any `WebView`, whoever created it. It puts the private
 * `window.__inlayerTransport` into pages from [origin] only, for the web package, hands every
 * message to [onMessage] with its sender, and [send]s to the page as an `__inlayer` event. Attach it before loading the page. The protocol on
 * top (ids, `$` methods, the ready queue) is the host's.
 */
/** Where a message came from: its frame's origin, and whether that frame is the main one. */
data class InlayerSender(val origin: String, val isMainFrame: Boolean)

class InlayerBridge(
  private val webView: WebView,
  private val origin: String = InlayerRequestInterceptor.ORIGIN,
  private val onMessage: (text: String, sender: InlayerSender) -> Unit,
) {
  init {
    check(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      "This WebView is too old for the inlayer bridge (no WEB_MESSAGE_LISTENER)."
    }
    WebViewCompat.addWebMessageListener(webView, TRANSPORT, setOf(origin)) { _, message, sourceOrigin, isMainFrame, _ ->
      val text = message.data
      // The host checks the sender, so it can answer FORBIDDEN in the order spec/RPC.md gives.
      if (text != null) onMessage(text, InlayerSender(sourceOrigin.toString(), isMainFrame))
    }
  }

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
  fun detach() = WebViewCompat.removeWebMessageListener(webView, TRANSPORT)

  private fun originOf(url: String?): String? {
    val uri = url?.let(Uri::parse) ?: return null
    val port = if (uri.port == -1) "" else ":${uri.port}"
    return "${uri.scheme}://${uri.host}$port"
  }

  // Internal to the protocol: only the web package uses them.
  private companion object {
    const val TRANSPORT = "__inlayerTransport"
    const val EVENT = "__inlayer"
  }
}
