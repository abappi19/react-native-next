package dev.axonpack.inlayer

import android.Manifest
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A page on the app origin asks for the camera, and [InlayerMedia] answers for the web view. */
@RunWith(AndroidJUnit4::class)
class MediaPermissionTest {
  @get:Rule val camera: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

  private val files = mapOf(
    "/_inlayer/routes.json" to """{"version":1,"placeholder":"__inlayer__","csp":"script-src 'self' 'unsafe-inline'","routes":[]}""",
    "/index.html" to """<script>
      navigator.mediaDevices.getUserMedia({ video: true }).then(
        (stream) => { stream.getTracks().forEach((t) => t.stop()); __inlayerTransport.postMessage("granted"); },
        (error) => __inlayerTransport.postMessage(error.name));
    </script>""",
  )

  @Test fun grantLetsThePageUseTheCamera() = assertEquals("granted", run(InlayerMediaPolicy.GRANT))

  @Test fun denyRefusesIt() = assertEquals("NotAllowedError", run(InlayerMediaPolicy.DENY))

  private fun run(policy: InlayerMediaPolicy): String? {
    var result: String? = null
    val done = CountDownLatch(1)
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    instrumentation.runOnMainSync {
      val context = instrumentation.targetContext
      val webView = WebView(context)
      webView.settings.javaScriptEnabled = true
      val interceptor = InlayerRequestInterceptor { path -> files[path]?.byteInputStream() }
      webView.webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = interceptor.intercept(request)
      }
      webView.webChromeClient = object : WebChromeClient() {
        override fun onPermissionRequest(request: PermissionRequest) =
          InlayerMedia.onPermissionRequest(request, policy, context) { _, answered -> answered() }
      }
      InlayerBridge(webView) { text, _ ->
        result = text
        done.countDown()
      }
      webView.loadUrl("${InlayerRequestInterceptor.ORIGIN}/")
    }
    done.await(20, TimeUnit.SECONDS)
    return result
  }
}
