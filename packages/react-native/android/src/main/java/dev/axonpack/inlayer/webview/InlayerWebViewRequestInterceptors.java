package dev.axonpack.inlayer.webview;

import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;

import androidx.annotation.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;

/**
 * App-wide list of request interceptors. Native code registers one once (for example from a
 * module's setup); every web view asks them in order before loading a request. An interceptor
 * returns a response to serve it, or null to let the next one (or the network) handle it.
 * Interceptors run on a background thread.
 */
public final class InlayerWebViewRequestInterceptors {
    private static final List<BiFunction<WebView, WebResourceRequest, WebResourceResponse>> interceptors =
        new CopyOnWriteArrayList<>();

    private InlayerWebViewRequestInterceptors() {}

    public static void register(BiFunction<WebView, WebResourceRequest, WebResourceResponse> interceptor) {
        interceptors.add(interceptor);
    }

    public static @Nullable WebResourceResponse intercept(WebView view, WebResourceRequest request) {
        for (BiFunction<WebView, WebResourceRequest, WebResourceResponse> interceptor : interceptors) {
            WebResourceResponse response = interceptor.apply(view, request);
            if (response != null) return response;
        }
        return null;
    }
}
