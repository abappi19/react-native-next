import AVFoundation
import WebKit

/// What a page may do with the camera and microphone (`spec/ROUTES.md`). `deny` never grants,
/// `prompt` lets iOS ask for a permission the app doesn't hold yet, and `grant` grants only what the
/// app already holds, with no prompt.
@objc public enum InlayerMediaPolicy: Int {
  case deny, prompt, grant
}

/// Answers `getUserMedia` for the app's own origin in the main frame only. WebKit's own per-site
/// prompt never shows: iOS's permission dialog is the only one the user sees.
@objc public final class InlayerMedia: NSObject {
  /// Call from `WKUIDelegate.webView(_:requestMediaCapturePermissionFor:initiatedByFrame:type:decisionHandler:)`.
  @objc public static func decide(
    policy: InlayerMediaPolicy,
    origin: WKSecurityOrigin,
    frame: WKFrameInfo,
    type: WKMediaCaptureType
  ) -> WKPermissionDecision {
    let port = origin.port == 0 ? "" : ":\(origin.port)"
    return decide(
      policy: policy,
      origin: "\(origin.protocol)://\(origin.host)\(port)",
      isMainFrame: frame.isMainFrame,
      type: type,
      held: { AVCaptureDevice.authorizationStatus(for: $0) == .authorized }
    )
  }

  static func decide(
    policy: InlayerMediaPolicy,
    origin: String,
    isMainFrame: Bool,
    type: WKMediaCaptureType,
    held: (AVMediaType) -> Bool,
    appOrigin: String = InlayerSchemeHandler.origin
  ) -> WKPermissionDecision {
    guard policy != .deny, isMainFrame, origin == appOrigin else { return .deny }
    if policy == .prompt { return .grant }
    let needed: [AVMediaType] =
      switch type {
      case .camera: [.video]
      case .microphone: [.audio]
      default: [.video, .audio]
      }
    return needed.allSatisfy(held) ? .grant : .deny
  }
}
