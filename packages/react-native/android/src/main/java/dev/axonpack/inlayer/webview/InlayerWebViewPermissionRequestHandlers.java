package dev.axonpack.inlayer.webview;

import android.webkit.PermissionRequest;
import android.webkit.WebView;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;

/**
 * App-wide list of handlers for a page's permission requests (camera, microphone). Native code
 * registers one once; every web view asks them in order before its own handling. A handler returns
 * true when it takes the request, and then must grant or deny it. Handlers run on the main thread.
 */
public final class InlayerWebViewPermissionRequestHandlers {
    private static final List<BiPredicate<WebView, PermissionRequest>> handlers = new CopyOnWriteArrayList<>();

    private InlayerWebViewPermissionRequestHandlers() {}

    public static void register(BiPredicate<WebView, PermissionRequest> handler) {
        handlers.add(handler);
    }

    public static boolean handle(WebView view, PermissionRequest request) {
        for (BiPredicate<WebView, PermissionRequest> handler : handlers) {
            if (handler.test(view, request)) return true;
        }
        return false;
    }
}
