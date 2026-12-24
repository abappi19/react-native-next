package dev.axonpack.inlayer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows the web app bundled in `inlayer-www`, served from the app origin (`spec/ROUTES.md`), with
 * [bridge] connected to the page. Navigations that [rules] send to [RouteTarget.Native] go to
 * [onNativeRoute]; [RouteTarget.External] ones open in the system browser. [media] decides the
 * page's camera and microphone requests on Android; iOS ignores it.
 */
@Composable
public expect fun InlayerView(
    state: InlayerState,
    bridge: Bridge,
    modifier: Modifier = Modifier,
    rules: List<RouteRule> = emptyList(),
    onNativeRoute: (path: String) -> Unit = {},
    media: MediaPolicy = MediaPolicy.Prompt,
)

/**
 * What the page may do with the camera and microphone on Android. [Deny] refuses every request,
 * [Prompt] asks for missing `CAMERA` or `RECORD_AUDIO` permissions and then grants what the user
 * allowed, and [Grant] grants what the app already holds, with no prompt.
 */
public enum class MediaPolicy { Deny, Prompt, Grant }
