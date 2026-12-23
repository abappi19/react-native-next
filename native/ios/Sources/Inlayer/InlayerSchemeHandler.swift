import Foundation
import UniformTypeIdentifiers
import WebKit

/// Serves the exported web app on `inlayer://localhost` (`spec/ROUTES.md`). WebKit only takes a scheme
/// handler before the web view exists, so the host calls `install(on:)` on the configuration it
/// creates the web view with.
@objc(InlayerSchemeHandler)
public final class InlayerSchemeHandler: NSObject, WKURLSchemeHandler {
  @objc public static let scheme = "inlayer"
  @objc public static let origin = "inlayer://localhost"

  private let files: InlayerFiles
  private lazy var table: RouteTable? = files.url("/_inlayer/routes.json")
    .flatMap { try? Data(contentsOf: $0) }
    .flatMap { try? JSONDecoder().decode(RouteTable.self, from: $0) }

  public init(files: InlayerFiles) {
    self.files = files
  }

  /// Serves the app bundle's `inlayer-www` folder.
  @objc public convenience override init() {
    self.init(files: .bundle)
  }

  @objc public func install(on configuration: WKWebViewConfiguration) {
    configuration.setURLSchemeHandler(self, forURLScheme: Self.scheme)
  }

  public func webView(_ webView: WKWebView, start task: WKURLSchemeTask) {
    guard let url = task.request.url, let table else {
      task.didFailWithError(URLError(.fileDoesNotExist))
      return
    }
    let path = URLComponents(url: url, resolvingAgainstBaseURL: false)?.percentEncodedPath ?? "/"
    let fileURL = { (file: String) in self.files.url(file.removingPercentEncoding ?? file) }
    let resolution = RouteResolver.resolve(path, table: table) { fileURL($0) != nil }

    var body = fileURL(resolution.file).flatMap { try? Data(contentsOf: $0) } ?? Data()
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

  public func webView(_ webView: WKWebView, stop task: WKURLSchemeTask) {}

  private static func contentType(_ ext: String) -> String {
    // Next's router only accepts its payloads with this type.
    if ext == "txt" { return "text/x-component" }
    return UTType(filenameExtension: ext)?.preferredMIMEType ?? "application/octet-stream"
  }
}
