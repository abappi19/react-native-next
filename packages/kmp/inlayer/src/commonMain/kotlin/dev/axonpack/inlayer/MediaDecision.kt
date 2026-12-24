package dev.axonpack.inlayer

/** What a page's `getUserMedia` asks to capture. */
internal enum class Capture { Video, Audio }

/**
 * Whether iOS grants a camera or microphone request (`spec/ROUTES.md`), as `native/ios`'s
 * `InlayerMedia` decides: only the app [origin] in the main frame. [MediaPolicy.Prompt] grants, so
 * iOS's own dialog asks for what the app doesn't hold yet; [MediaPolicy.Grant] needs every capture
 * already authorized. Android's answer comes from the native core's `InlayerMedia`.
 */
internal fun grantsMedia(
    policy: MediaPolicy,
    origin: String,
    isMainFrame: Boolean,
    needed: List<Capture>,
    held: (Capture) -> Boolean,
    appOrigin: String,
): Boolean =
    policy != MediaPolicy.Deny && isMainFrame && origin == appOrigin &&
        (policy == MediaPolicy.Prompt || needed.all(held))
