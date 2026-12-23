package dev.axonpack.inlaid

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

/**
 * The bridge's transport (`spec/RPC.md`) on any `WebView`, whoever created it. It puts the private
 * `window.__inlaidTransport` into pages from [origin] only, for `@inlaid/web`, hands each
 * message from the main frame to [onMessage], and [send]s to the page as an `__inlaid` event. Attach it before loading the page. The protocol on
 * top (ids, `$` methods, the ready queue) is the host's.
 */
class InlaidBridge(
  private val webView: WebView,
  private val origin: String = InlaidRequestInterceptor.ORIGIN,
  private val onMessage: (String) -> Unit,
) {
  init {
    check(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      "This WebView is too old for the inlaid bridge (no WEB_MESSAGE_LISTENER)."
    }
    WebViewCompat.addWebMessageListener(webView, TRANSPORT, setOf(origin)) { _, message, sourceOrigin, isMainFrame, _ ->
      val text = message.data
      if (isMainFrame && sourceOrigin.toString() == origin && text != null) onMessage(text)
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

  // Internal to the protocol: only @axonpack/inlaid-web uses them.
  private companion object {
    const val TRANSPORT = "__inlaidTransport"
    const val EVENT = "__inlaid"
  }
}
