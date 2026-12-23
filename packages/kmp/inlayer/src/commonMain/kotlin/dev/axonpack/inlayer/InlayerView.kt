package dev.axonpack.inlayer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows the web app bundled in `inlayer-www`, served from the app origin (`spec/ROUTES.md`), with
 * [bridge] connected to the page. Navigations that [rules] send to [RouteTarget.Native] go to
 * [onNativeRoute]; [RouteTarget.External] ones open in the system browser.
 */
@Composable
public expect fun InlayerView(
    state: InlayerState,
    bridge: Bridge,
    modifier: Modifier = Modifier,
    rules: List<RouteRule> = emptyList(),
    onNativeRoute: (path: String) -> Unit = {},
)
