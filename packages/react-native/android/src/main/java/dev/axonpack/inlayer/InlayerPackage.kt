package dev.axonpack.inlayer

import dev.axonpack.inlayer.webview.InlayerWebViewPackage
import dev.axonpack.inlayer.webview.InlayerWebViewRequestInterceptors

/** The vendored web view's package, with the interceptor from native/ that serves the bundled web app. */
class InlayerPackage : InlayerWebViewPackage() {
  companion object {
    @Volatile private var interceptor: InlayerRequestInterceptor? = null

    init {
      InlayerWebViewRequestInterceptors.register { view, request ->
        val serving = interceptor
          ?: InlayerRequestInterceptor(InlayerFiles.assets(view.context.applicationContext.assets)).also { interceptor = it }
        serving.intercept(request)
      }
    }
  }
}
