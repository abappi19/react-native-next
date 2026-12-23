package dev.axonpack.inlayer

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The load marker (`spec/RPC.md`) reaches the host before the page's own messages, on every load. */
@RunWith(AndroidJUnit4::class)
class BridgeLoadTest {
  private val files = mapOf(
    "/_inlayer/routes.json" to """{"version":1,"placeholder":"__inlayer__","csp":"script-src 'self' 'unsafe-inline'","routes":[]}""",
    "/index.html" to """<script>__inlayerTransport.postMessage("ready")</script>""",
  )

  @Test fun loadComesBeforeThePagesMessagesOnEveryLoad() {
    val events = mutableListOf<String>()
    val done = CountDownLatch(1)
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.runOnMainSync {
      val webView = WebView(instrumentation.targetContext)
      webView.settings.javaScriptEnabled = true
      val interceptor = InlayerRequestInterceptor { path -> files[path]?.byteInputStream() }
      webView.webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = interceptor.intercept(request)
      }
      InlayerBridge(webView, onLoad = { events += "load" }) { text, sender ->
        assertEquals(InlayerSender(InlayerRequestInterceptor.ORIGIN, true), sender)
        events += text
        if (events.size == 2) webView.reload()
        if (events.size == 4) done.countDown()
      }
      webView.loadUrl("${InlayerRequestInterceptor.ORIGIN}/")
    }
    assertTrue("timed out with $events", done.await(20, TimeUnit.SECONDS))
    assertEquals(listOf("load", "ready", "load", "ready"), events)
  }
}
