import Foundation
import WebKit
import XCTest

@testable import Inlayer

/// The load marker (`spec/RPC.md`) reaches the host before the page's own messages, on every load.
@MainActor
final class BridgeLoadTests: XCTestCase {
  func testLoadComesBeforeThePagesMessagesOnEveryLoad() throws {
    let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    defer { try? FileManager.default.removeItem(at: root) }
    try FileManager.default.createDirectory(at: root.appendingPathComponent("_inlayer"), withIntermediateDirectories: true)
    try #"{"version":1,"placeholder":"__inlayer__","csp":"script-src 'self' 'unsafe-inline'","routes":[]}"#
      .write(to: root.appendingPathComponent("_inlayer/routes.json"), atomically: true, encoding: .utf8)
    try #"<script>__inlayerTransport.postMessage("ready")</script>"#
      .write(to: root.appendingPathComponent("index.html"), atomically: true, encoding: .utf8)

    let configuration = WKWebViewConfiguration()
    InlayerSchemeHandler(files: .directory(root)).install(on: configuration)
    let webView = WKWebView(frame: .zero, configuration: configuration)
    var events: [String] = []
    let done = expectation(description: "two loads")
    let bridge = InlayerBridge(
      webView: webView,
      onMessage: { text, sender in
        XCTAssertEqual(sender, InlayerSender(origin: InlayerSchemeHandler.origin, isMainFrame: true))
        events.append(text)
        if events.count == 2 { webView.reload() }
        if events.count == 4 { done.fulfill() }
      },
      onLoad: { events.append("load") }
    )
    defer { bridge.detach() }
    webView.load(URLRequest(url: URL(string: "\(InlayerSchemeHandler.origin)/")!))
    wait(for: [done], timeout: 10)
    XCTAssertEqual(events, ["load", "ready", "load", "ready"])
  }
}
