package dev.axonpack.inlayer

import android.webkit.PermissionRequest
import com.facebook.react.modules.core.PermissionAwareActivity
import dev.axonpack.inlayer.webview.InlayerWebView
import dev.axonpack.inlayer.webview.InlayerWebViewPackage
import dev.axonpack.inlayer.webview.InlayerWebViewPermissionRequestHandlers
import dev.axonpack.inlayer.webview.InlayerWebViewRequestInterceptors

/**
 * The vendored web view's package, with the interceptor from native/ that serves the bundled web app
 * and the camera and microphone rule from native/ (`InlayerMedia`), set per view by the `media` prop.
 */
class InlayerPackage : InlayerWebViewPackage() {
  companion object {
    @Volatile private var interceptor: InlayerRequestInterceptor? = null
    private const val MEDIA_REQUEST_CODE = 0x1a7e
    private val capture = setOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE, PermissionRequest.RESOURCE_AUDIO_CAPTURE)

    init {
      InlayerWebViewRequestInterceptors.register { view, request ->
        val serving = interceptor
          ?: InlayerRequestInterceptor(InlayerFiles.assets(view.context.applicationContext.assets)).also { interceptor = it }
        serving.intercept(request)
      }
      InlayerWebViewPermissionRequestHandlers.register { view, request ->
        // Other requests (protected media) keep the web view's own handling.
        if (view !is InlayerWebView || request.resources.none { it in capture }) return@register false
        val policy = when (view.mediaCapturePermissionGrantType) {
          "deny" -> InlayerMediaPolicy.DENY
          "grant" -> InlayerMediaPolicy.GRANT
          else -> InlayerMediaPolicy.PROMPT
        }
        InlayerMedia.onPermissionRequest(request, policy, view.context) { permissions, done ->
          val activity = view.themedReactContext.currentActivity as? PermissionAwareActivity
          if (activity == null) done() else activity.requestPermissions(permissions, MEDIA_REQUEST_CODE) { _, _, _ -> done(); true }
        }
        true
      }
    }
  }
}
