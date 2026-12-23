import Flutter
import UIKit
import WebKit

/// Registers the `inlayer/view` platform view, which serves the app's `inlayer-www` Flutter assets.
public final class InlayerPlugin: NSObject, FlutterPlugin {
  public static func register(with registrar: FlutterPluginRegistrar) {
    let root = Bundle.main.bundleURL.appendingPathComponent(registrar.lookupKey(forAsset: InlayerFiles.webDir))
    registrar.register(ViewFactory(messenger: registrar.messenger(), files: .directory(root)), withId: "inlayer/view")
  }

  private final class ViewFactory: NSObject, FlutterPlatformViewFactory {
    let messenger: FlutterBinaryMessenger
    let files: InlayerFiles

    init(messenger: FlutterBinaryMessenger, files: InlayerFiles) {
      self.messenger = messenger
      self.files = files
    }

    func createArgsCodec() -> FlutterMessageCodec & NSObjectProtocol { FlutterStandardMessageCodec.sharedInstance() }

    func create(withFrame frame: CGRect, viewIdentifier id: Int64, arguments args: Any?) -> FlutterPlatformView {
      InlayerPlatformView(frame: frame, id: id, args: args as? [String: Any] ?? [:], messenger: messenger, files: files)
    }
  }
}

/// A `WKWebView` that serves the export through the core's scheme handler and carries the bridge
/// transport. The protocol itself runs in Dart.
final class InlayerPlatformView: NSObject, FlutterPlatformView, WKNavigationDelegate {
  private let webView: WKWebView
  private let channel: FlutterMethodChannel
  private var bridge: InlayerBridge?
  private var canGoBack: NSKeyValueObservation?

  init(frame: CGRect, id: Int64, args: [String: Any], messenger: FlutterBinaryMessenger, files: InlayerFiles) {
    // WebKit takes scheme handlers only on the configuration the web view is created with.
    let configuration = WKWebViewConfiguration()
    InlayerSchemeHandler(files: files).install(on: configuration)
    webView = WKWebView(frame: frame, configuration: configuration)
    webView.allowsBackForwardNavigationGestures = true
    channel = FlutterMethodChannel(name: "inlayer/view_\(id)", binaryMessenger: messenger)
    super.init()

    let origin = args["origin"] as? String ?? InlayerSchemeHandler.origin
    bridge = InlayerBridge(webView: webView, origin: origin) { [weak self] text, sender in
      self?.channel.invokeMethod("message", arguments: ["text": text, "origin": sender.origin, "mainFrame": sender.isMainFrame])
    }
    webView.navigationDelegate = self
    canGoBack = webView.observe(\.canGoBack) { [weak self] webView, _ in
      self?.channel.invokeMethod("canGoBack", arguments: webView.canGoBack)
    }
    channel.setMethodCallHandler { [weak self] call, result in
      switch call.method {
      case "send": self?.bridge?.send(call.arguments as? String ?? "")
      case "goBack": self?.webView.goBack()
      case "reload": self?.webView.reload()
      case "load":
        if let url = (call.arguments as? String).flatMap(URL.init(string:)) { self?.webView.load(URLRequest(url: url)) }
      default: return result(FlutterMethodNotImplemented)
      }
      result(nil)
    }
  }

  deinit {
    bridge?.detach()
    channel.setMethodCallHandler(nil)
  }

  func view() -> UIView { webView }

  func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
    channel.invokeMethod("pageStarted", arguments: nil)
  }

  func webView(
    _ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
    decisionHandler: @escaping (WKNavigationActionPolicy) -> Void
  ) {
    // Frames inside the page load on their own terms; the route rules see top-level loads only.
    guard action.targetFrame?.isMainFrame != false, let url = action.request.url else { return decisionHandler(.allow) }
    channel.invokeMethod("decide", arguments: url.absoluteString) { [weak webView] target in
      switch target as? String {
      case "web" where action.targetFrame == nil:
        // A link that asked for a new window opens in place.
        webView?.load(action.request)
        decisionHandler(.cancel)
      case "web": decisionHandler(.allow)
      case "external":
        UIApplication.shared.open(url)
        decisionHandler(.cancel)
      default: decisionHandler(.cancel)
      }
    }
  }
}
