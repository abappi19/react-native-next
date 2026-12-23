package dev.axonpack.inlayer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Drives an [InlayerView]: the path it opens with, client-side navigation and going back. */
public class InlayerState internal constructor(
    public val initialPath: String,
) {
    internal var bridge: Bridge? = null
    internal var goBackHandler: () -> Boolean = { false }

    /** Moves the page to [path] with the web app's own router, once the page is ready. */
    public fun navigate(path: String) {
        bridge?.navigate(path)
    }

    /** Goes back in the page's history. Returns false when there's nothing to go back to. */
    public fun goBack(): Boolean = goBackHandler()
}

@Composable
public fun rememberInlayerState(initialPath: String = "/"): InlayerState = remember { InlayerState(initialPath) }
