import Foundation
import UniformTypeIdentifiers
import WebKit

/// Serves the bundled web app on `rnn://localhost`, resolving every path with `RouteResolver`.
final class NextSchemeHandler: NSObject, WKURLSchemeHandler {
  static let scheme = "rnn"
  static let origin = "rnn://localhost"
  static let shared = NextSchemeHandler()

  private lazy var root = Bundle.main.resourceURL?.appendingPathComponent("rnn-www")
  private lazy var table: RouteTable? = root.flatMap { root in
    (try? Data(contentsOf: root.appendingPathComponent("_rnn/routes.json")))
      .flatMap { try? JSONDecoder().decode(RouteTable.self, from: $0) }
  }

  /// Registers with the web view's scheme registry (added by the react-native-webview fork).
  static func install() throws {
    guard let registry = NSClassFromString("RNCWebViewSchemeHandlers") as? NSObject.Type else {
      throw NSError(domain: "ReactNativeNext", code: 1, userInfo: [
        NSLocalizedDescriptionKey: "react-native-webview has no scheme handler registry. Install the fork react-native-next needs (see its README).",
      ])
    }
    registry.perform(NSSelectorFromString("registerHandler:forScheme:"), with: shared, with: scheme)
  }

  func webView(_ webView: WKWebView, start task: WKURLSchemeTask) {
    guard let url = task.request.url, let root, let table else {
      task.didFailWithError(URLError(.fileDoesNotExist))
      return
    }
    let path = URLComponents(url: url, resolvingAgainstBaseURL: false)?.percentEncodedPath ?? "/"
    let fileURL = { (file: String) in root.appendingPathComponent(file.removingPercentEncoding ?? file) }
    let resolution = RouteResolver.resolve(path, table: table) { file in
      var isDirectory: ObjCBool = false
      return FileManager.default.fileExists(atPath: fileURL(file).path, isDirectory: &isDirectory) && !isDirectory.boolValue
    }

    var body = (try? Data(contentsOf: fileURL(resolution.file))) ?? Data()
    let ext = (resolution.file as NSString).pathExtension
    if let value = resolution.value, ext == "html" || ext == "txt", let text = String(data: body, encoding: .utf8) {
      body = Data(text.replacingOccurrences(of: table.placeholder, with: value).utf8)
    }

    var headers = ["Content-Type": Self.contentType(ext), "Cache-Control": "no-cache"]
    if ext == "html" { headers["Content-Security-Policy"] = table.csp }
    let response = HTTPURLResponse(url: url, statusCode: resolution.status, httpVersion: "HTTP/1.1", headerFields: headers)!
    task.didReceive(response)
    task.didReceive(body)
    task.didFinish()
  }

  func webView(_ webView: WKWebView, stop task: WKURLSchemeTask) {}

  private static func contentType(_ ext: String) -> String {
    // Next's router only accepts its payloads with this type.
    if ext == "txt" { return "text/x-component" }
    return UTType(filenameExtension: ext)?.preferredMIMEType ?? "application/octet-stream"
  }
}
