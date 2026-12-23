import Foundation
import WebKit

/// The bridge's transport (`spec/RPC.md`) on any `WKWebView`, whoever created it. It puts the private
/// `window.__inlayerTransport` into the main frame for the web package, hands every message to
/// `onMessage` with its sender, and `send`s to the page as an `__inlayer` event. Attach it before loading the page. The
/// protocol on top (ids, `$` methods, the ready queue) is the host's. `onLoad` runs when a new document
/// starts in the main frame, always before that document's messages: reset the ready queue there.
/// Where a message came from: its frame's origin, and whether that frame is the main one.
public struct InlayerSender: Equatable {
  public let origin: String
  public let isMainFrame: Bool
}

public final class InlayerBridge: NSObject, WKScriptMessageHandler {
  /// The message handler's name, the page global and the event type are internal to the protocol.
  static let name = "__inlayer"
  static let loadMarker = "__inlayer:load"

  private static let pageScript = """
    Object.defineProperty(window, "__inlayerTransport", { value: Object.freeze({
      postMessage: function (text) { window.webkit.messageHandlers.__inlayer.postMessage(String(text)); }
    }) });
    window.webkit.messageHandlers.__inlayer.postMessage("__inlayer:load");
    """

  private weak var webView: WKWebView?
  private let origin: String
  private let onMessage: (String, InlayerSender) -> Void
  private let onLoad: () -> Void

  public init(
    webView: WKWebView,
    origin: String = InlayerSchemeHandler.origin,
    onMessage: @escaping (String, InlayerSender) -> Void,
    onLoad: @escaping () -> Void = {}
  ) {
    self.webView = webView
    self.origin = origin
    self.onMessage = onMessage
    self.onLoad = onLoad
    super.init()
    let controller = webView.configuration.userContentController
    controller.addUserScript(WKUserScript(source: Self.pageScript, injectionTime: .atDocumentStart, forMainFrameOnly: true))
    // WebKit keeps a strong reference to the handler until `detach()`.
    controller.add(self, name: Self.name)
  }

  public func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
    guard let text = message.body as? String else { return }
    // Posted by the document-start script, before any page script, so it beats `ready`.
    if text == Self.loadMarker {
      if message.frameInfo.isMainFrame { onLoad() }
      return
    }
    // The host checks the sender, so it can answer FORBIDDEN in the order spec/RPC.md gives.
    onMessage(text, InlayerSender(origin: Self.origin(of: message.frameInfo.securityOrigin), isMainFrame: message.frameInfo.isMainFrame))
  }

  /// Sends `text` to the page, but only while the main frame is on `origin`. Call it on the main thread.
  public func send(_ text: String) {
    guard let webView, webView.url.flatMap(Self.origin(of:)) == origin,
      let data = try? JSONSerialization.data(withJSONObject: text, options: .fragmentsAllowed),
      let literal = String(data: data, encoding: .utf8)
    else { return }
    webView.evaluateJavaScript("window.dispatchEvent(new MessageEvent(\"\(Self.name)\",{data:\(literal)}))")
  }

  /// Stops receiving messages. Pages keep the transport global until the web view goes away.
  public func detach() {
    webView?.configuration.userContentController.removeScriptMessageHandler(forName: Self.name)
  }

  private static func origin(of origin: WKSecurityOrigin) -> String {
    "\(origin.protocol)://\(origin.host)\(origin.port == 0 ? "" : ":\(origin.port)")"
  }

  private static func origin(of url: URL) -> String? {
    guard let scheme = url.scheme, let host = url.host else { return nil }
    return "\(scheme)://\(host)\(url.port.map { ":\($0)" } ?? "")"
  }
}
