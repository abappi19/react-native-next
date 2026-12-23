package dev.axonpack.inlayer.flutter

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.axonpack.inlayer.InlayerBridge
import dev.axonpack.inlayer.InlayerFiles
import dev.axonpack.inlayer.InlayerMedia
import dev.axonpack.inlayer.InlayerMediaPolicy
import dev.axonpack.inlayer.InlayerRequestInterceptor
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.PluginRegistry
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory

/** Registers the `inlayer/view` platform view, which serves the app's `inlayer-www` Flutter assets. */
class InlayerPlugin : FlutterPlugin, ActivityAware, PluginRegistry.RequestPermissionsResultListener {
  private var activity: ActivityPluginBinding? = null
  private val waiting = mutableMapOf<Int, () -> Unit>()
  private var nextCode = 0x1a70

  /** Asks for runtime permissions through the app's activity, then calls [done] whatever the answer. */
  private fun ask(permissions: Array<String>, done: () -> Unit) {
    val activity = activity ?: return done()
    val code = nextCode++
    waiting[code] = done
    activity.activity.requestPermissions(permissions, code)
  }

  override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray): Boolean {
    val done = waiting.remove(code) ?: return false
    done()
    return true
  }

  override fun onAttachedToActivity(binding: ActivityPluginBinding) {
    activity = binding
    binding.addRequestPermissionsResultListener(this)
  }

  override fun onDetachedFromActivity() {
    activity?.removeRequestPermissionsResultListener(this)
    activity = null
  }

  override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) = onAttachedToActivity(binding)

  override fun onDetachedFromActivityForConfigChanges() = onDetachedFromActivity()

  override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
    val assets = InlayerFiles.assets(
      binding.applicationContext.assets,
      binding.flutterAssets.getAssetFilePathByName(InlayerFiles.WEB_DIR),
    )
    // Flutter stores each asset under its percent-encoded name (`[id].html` as `%5Bid%5D.html`),
    // like Dart's `Uri.encodeFull`.
    val files = InlayerFiles { path -> assets.open(Uri.encode(path, "!#$&'()*+,-./:;=?@_~")) }
    val messenger = binding.binaryMessenger
    binding.platformViewRegistry.registerViewFactory(
      "inlayer/view",
      object : PlatformViewFactory(StandardMessageCodec.INSTANCE) {
        override fun create(context: Context, id: Int, args: Any?): PlatformView =
          InlayerPlatformView(context, id, args as? Map<*, *> ?: emptyMap<String, Any>(), messenger, files, ::ask)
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
  files: InlayerFiles,
  ask: (permissions: Array<String>, done: () -> Unit) -> Unit,
) : PlatformView {
  private val webView = WebView(context)
  private val channel = MethodChannel(messenger, "inlayer/view_$id")
  private val interceptor = InlayerRequestInterceptor(files)
  private val bridge: InlayerBridge
  private var media = mediaPolicy(args["media"])

  init {
    webView.settings.javaScriptEnabled = true
    webView.settings.domStorageEnabled = true
    // Everything is served from the app's origin; the page never needs file:// (on before API 30).
    webView.settings.allowFileAccess = false
    val origin = args["origin"] as? String ?: InlayerRequestInterceptor.ORIGIN
    bridge = InlayerBridge(webView, origin, onLoad = { channel.invokeMethod("pageStarted", null) }) { text, sender ->
      channel.invokeMethod("message", mapOf("text" to text, "origin" to sender.origin, "mainFrame" to sender.isMainFrame))
    }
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

      override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
        channel.invokeMethod("canGoBack", view.canGoBack())
      }
    }
    webView.webChromeClient = object : WebChromeClient() {
      override fun onPermissionRequest(request: PermissionRequest) =
        InlayerMedia.onPermissionRequest(request, media, context, ask)
    }
    channel.setMethodCallHandler { call, result ->
      when (call.method) {
        "send" -> bridge.send(call.arguments as String)
        "goBack" -> webView.goBack()
        "reload" -> webView.reload()
        "load" -> webView.loadUrl(call.arguments as String)
        "media" -> media = mediaPolicy(call.arguments)
        else -> return@setMethodCallHandler result.notImplemented()
      }
      result.success(null)
    }
  }

  private fun mediaPolicy(name: Any?) =
    InlayerMediaPolicy.entries.find { it.name.equals(name as? String, ignoreCase = true) } ?: InlayerMediaPolicy.PROMPT

  override fun getView(): View = webView

  override fun dispose() {
    bridge.detach()
    channel.setMethodCallHandler(null)
    webView.destroy()
  }
}
