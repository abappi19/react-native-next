package dev.abappi19.reactnativenext.webview

import com.facebook.react.bridge.JavaScriptModule
import com.facebook.react.bridge.WritableMap

internal interface RNNWebViewMessagingModule : JavaScriptModule {
  fun onShouldStartLoadWithRequest(event: WritableMap)
  fun onMessage(event: WritableMap)
}
