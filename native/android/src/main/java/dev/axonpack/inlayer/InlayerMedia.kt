package dev.axonpack.inlayer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.webkit.PermissionRequest

/**
 * What a page may do with the camera and microphone (`spec/ROUTES.md`). `DENY` never grants,
 * `PROMPT` asks for missing runtime permissions and then grants what the user allowed, and `GRANT`
 * grants only what the app already holds, with no prompt.
 */
enum class InlayerMediaPolicy { DENY, PROMPT, GRANT }

/** The web resources to grant, and the runtime permissions to ask for first. */
data class InlayerMediaDecision(val grant: List<String>, val ask: List<String>)

/**
 * Answers `getUserMedia` for the app's own origin only. A frame on another origin is denied.
 * Android doesn't say which frame asked, so a same-origin frame counts as the page.
 */
object InlayerMedia {
  private val permissions = mapOf(
    PermissionRequest.RESOURCE_VIDEO_CAPTURE to Manifest.permission.CAMERA,
    PermissionRequest.RESOURCE_AUDIO_CAPTURE to Manifest.permission.RECORD_AUDIO,
  )

  fun decide(
    policy: InlayerMediaPolicy,
    origin: String,
    resources: List<String>,
    held: (String) -> Boolean,
    appOrigin: String = InlayerRequestInterceptor.ORIGIN,
  ): InlayerMediaDecision {
    if (policy == InlayerMediaPolicy.DENY || origin.trimEnd('/') != appOrigin) return InlayerMediaDecision(emptyList(), emptyList())
    val (granted, missing) = resources.filter { it in permissions }.partition { held(permissions.getValue(it)) }
    val ask = if (policy == InlayerMediaPolicy.PROMPT) missing.map { permissions.getValue(it) } else emptyList()
    return InlayerMediaDecision(granted, ask)
  }

  /**
   * Call from `WebChromeClient.onPermissionRequest`. [ask] requests the runtime permissions (through
   * the host's activity) and calls back once the user has answered.
   */
  fun onPermissionRequest(
    request: PermissionRequest,
    policy: InlayerMediaPolicy,
    context: Context,
    ask: (permissions: Array<String>, done: () -> Unit) -> Unit,
  ) {
    val held = { permission: String -> context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED }
    val decide = { decide(policy, request.origin.toString(), request.resources.toList(), held) }
    val first = decide()
    if (first.ask.isEmpty()) return answer(request, first.grant)
    ask(first.ask.toTypedArray()) { answer(request, decide().grant) }
  }

  private fun answer(request: PermissionRequest, grant: List<String>) =
    if (grant.isEmpty()) request.deny() else request.grant(grant.toTypedArray())
}
