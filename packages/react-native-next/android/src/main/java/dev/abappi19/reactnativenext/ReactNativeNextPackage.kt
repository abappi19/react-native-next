package dev.abappi19.reactnativenext

import dev.abappi19.reactnativenext.webview.RNNWebViewPackage
import dev.abappi19.reactnativenext.webview.RNNWebViewRequestInterceptors

/** The vendored web view's package, with the interceptor that serves the bundled web app. */
class ReactNativeNextPackage : RNNWebViewPackage() {
  companion object {
    init {
      RNNWebViewRequestInterceptors.register(NextRequestInterceptor())
    }
  }
}
