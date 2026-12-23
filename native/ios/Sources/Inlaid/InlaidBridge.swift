import Foundation
import WebKit

/// The bridge's transport (`spec/RPC.md`) on any `WKWebView`, whoever created it. It puts the private
/// `window.__inlaidTransport` into the main frame for `@inlaid/web`, hands each message from the
/// main frame on `origin` to `onMessage`, and `send`s to the page as an `__inlaid` event. Attach it before loading the page. The
/// protocol on top (ids, `$` methods, the ready queue) is the host's.
public final class InlaidBridge: NSObject, WKScriptMessageHandler {
  /// The message handler's name, the page global and the event type are internal to the protocol.
  static let name = "__inlaid"

  private static let pageScript = """
    Object.defineProperty(window, "__inlaidTransport", { value: Object.freeze({
      postMessage: function (text) { window.webkit.messageHandlers.__inlaid.postMessage(String(text)); }
    }) });
    """

  private weak var webView: WKWebView?
  private let origin: String
  private let onMessage: (String) -> Void

  public init(webView: WKWebView, origin: String = InlaidSchemeHandler.origin, onMessage: @escaping (String) -> Void) {
    self.webView = webView
    self.origin = origin
    self.onMessage = onMessage
    super.init()
    let controller = webView.configuration.userContentController
    controller.addUserScript(WKUserScript(source: Self.pageScript, injectionTime: .atDocumentStart, forMainFrameOnly: true))
    // WebKit keeps a strong reference to the handler until `detach()`.
    controller.add(self, name: Self.name)
  }

  public func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
    guard message.frameInfo.isMainFrame, Self.origin(of: message.frameInfo.securityOrigin) == origin,
      let text = message.body as? String
    else { return }
    onMessage(text)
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
