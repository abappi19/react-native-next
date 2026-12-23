package dev.axonpack.inlayer.flutter

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.axonpack.inlaid.InlaidBridge
import dev.axonpack.inlaid.InlaidFiles
import dev.axonpack.inlaid.InlaidRequestInterceptor
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory

/** Registers the `inlayer/view` platform view, which serves the app's `inlayer-www` Flutter assets. */
class InlayerPlugin : FlutterPlugin {
  override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
    val files = InlaidFiles.assets(
      binding.applicationContext.assets,
      binding.flutterAssets.getAssetFilePathByName("inlayer-www"),
    )
    val messenger = binding.binaryMessenger
    binding.platformViewRegistry.registerViewFactory(
      "inlayer/view",
      object : PlatformViewFactory(StandardMessageCodec.INSTANCE) {
        override fun create(context: Context, id: Int, args: Any?): PlatformView =
          InlayerPlatformView(context, id, args as? Map<*, *> ?: emptyMap<String, Any>(), messenger, files)
      },
    )
  }

  override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {}
}

/**
 * A `WebView` that serves the export through the core's interceptor and carries the bridge transport.
 * The protocol itself runs in Dart.
 */
private class InlayerPlatformView(
  context: Context,
  id: Int,
  args: Map<*, *>,
  messenger: BinaryMessenger,
  files: InlaidFiles,
) : PlatformView {
  private val webView = WebView(context)
  private val channel = MethodChannel(messenger, "inlayer/view_$id")
  private val interceptor = InlaidRequestInterceptor(files)
  private val bridge: InlaidBridge

  init {
    webView.settings.javaScriptEnabled = true
    webView.settings.domStorageEnabled = true
    val origin = args["origin"] as? String ?: InlaidRequestInterceptor.ORIGIN
    bridge = InlaidBridge(webView, origin) { text -> channel.invokeMethod("message", text) }
    webView.webViewClient = object : WebViewClient() {
      override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = interceptor.intercept(request)

      override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        // Frames inside the page load on their own terms; the route rules see top-level loads only.
        if (!request.isForMainFrame) return false
        // ponytail: Android needs the answer synchronously, so every top-level load is held and
        // reloaded once Dart says "web". That drops POST bodies, which static exports don't send.
        val url = request.url.toString()
        channel.invokeMethod("decide", url, object : MethodChannel.Result {
          override fun success(target: Any?) {
            when (target) {
              "web" -> view.loadUrl(url)
              "external" -> runCatching {
                view.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
              }
            }
          }

          override fun error(code: String, message: String?, details: Any?) {}

          override fun notImplemented() {}
        })
        return true
      }

      override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
        channel.invokeMethod("pageStarted", null)
      }

      override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
        channel.invokeMethod("canGoBack", view.canGoBack())
      }
    }
    channel.setMethodCallHandler { call, result ->
      when (call.method) {
        "send" -> bridge.send(call.arguments as String)
        "goBack" -> webView.goBack()
        "reload" -> webView.reload()
        else -> return@setMethodCallHandler result.notImplemented()
      }
      result.success(null)
    }
    webView.loadUrl(args["url"] as String)
  }

  override fun getView(): View = webView

  override fun dispose() {
    bridge.detach()
    channel.setMethodCallHandler(null)
    webView.destroy()
  }
}
