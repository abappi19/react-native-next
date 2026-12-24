package dev.axonpack.inlayer

import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.WebKit.WKFrameInfo
import platform.WebKit.WKMediaCaptureType
import platform.WebKit.WKPermissionDecision
import platform.WebKit.WKPermissionDecision.WKPermissionDecisionDeny
import platform.WebKit.WKPermissionDecision.WKPermissionDecisionGrant
import platform.WebKit.WKSecurityOrigin
import platform.WebKit.WKUIDelegateProtocol
import platform.WebKit.WKWebView
import platform.darwin.NSObject

/** Answers the page's camera and microphone requests with [policy]; WebKit's own prompt never shows. */
internal class MediaDelegate(
    var policy: MediaPolicy,
) : NSObject(),
    WKUIDelegateProtocol {
    override fun webView(
        webView: WKWebView,
        requestMediaCapturePermissionForOrigin: WKSecurityOrigin,
        initiatedByFrame: WKFrameInfo,
        type: WKMediaCaptureType,
        decisionHandler: (WKPermissionDecision) -> Unit,
    ) {
        val origin = requestMediaCapturePermissionForOrigin
        val port = if (origin.port == 0L) "" else ":${origin.port}"
        val needed =
            when (type) {
                WKMediaCaptureType.WKMediaCaptureTypeCamera -> listOf(Capture.Video)
                WKMediaCaptureType.WKMediaCaptureTypeMicrophone -> listOf(Capture.Audio)
                else -> listOf(Capture.Video, Capture.Audio)
            }
        val from = "${origin.protocol}://${origin.host}$port"
        val granted = grantsMedia(policy, from, initiatedByFrame.isMainFrame(), needed, ::held, IOS_ORIGIN)
        decisionHandler(if (granted) WKPermissionDecisionGrant else WKPermissionDecisionDeny)
    }

    private fun held(capture: Capture): Boolean {
        val type = if (capture == Capture.Video) AVMediaTypeVideo else AVMediaTypeAudio
        return AVCaptureDevice.authorizationStatusForMediaType(type) == AVAuthorizationStatusAuthorized
    }
}
