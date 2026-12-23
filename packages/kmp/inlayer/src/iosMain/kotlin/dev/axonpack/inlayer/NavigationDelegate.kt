package dev.axonpack.inlayer

import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKWebView
import platform.darwin.NSObject

/** Applies the route rules to main-frame navigations and tells the bridge when a new document starts. */
internal class NavigationDelegate(
    private val bridge: Bridge,
    var rules: List<RouteRule>,
    var onNativeRoute: (String) -> Unit,
) : NSObject(),
    WKNavigationDelegateProtocol {
    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val url = decidePolicyForNavigationAction.request.URL
        if (url == null || decidePolicyForNavigationAction.targetFrame?.isMainFrame() != true) {
            return decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
        }
        val (target, path) = routeTarget(url.absoluteString ?: "", IOS_ORIGIN, rules)
        when (target) {
            RouteTarget.Web -> return decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
            RouteTarget.Native -> onNativeRoute(path)
            RouteTarget.External -> UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
        }
        decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
    }

    override fun webView(
        webView: WKWebView,
        didStartProvisionalNavigation: WKNavigation?,
    ) = bridge.pageStarted()
}
