import { EVENT } from "@inlayer/web/host";
import { forwardRef, useEffect, useImperativeHandle, useRef, useState } from "react";
import type { ComponentType, Ref } from "react";
import { BackHandler, Linking } from "react-native";

import { LOAD_MARKER } from "../consts/message.const";
import { bundleOrigin, TRANSPORT_SCRIPT } from "../consts/web-view.const";
import { isInlayerMessage } from "../utils/inlayer-message.util";
import { createBridge, wire } from "../services/bridge.service";
import type { InlayerViewProps, InlayerViewRef } from "../types/inlayer-view.type";
import { routeTarget } from "../utils/route-target.util";
import VendoredWebView from "../webview/WebView";
import type { WebViewMessageEvent } from "../webview/WebViewTypes";

declare const __DEV__: boolean;

/** The methods InlayerView uses on the web view's ref. */
type WebViewHandle = { goBack(): void; reload(): void; injectJavaScript(script: string): void };
// The platform files (`WebView.ios.tsx`, `WebView.android.tsx`) forward a ref; the fallback the
// type checker sees doesn't declare one.
const WebView = VendoredWebView as unknown as ComponentType<
  InlayerViewProps & Record<string, unknown> & { ref?: Ref<WebViewHandle> }
>;

/** Shows the bundled web app (or a dev server) and connects it to the app through `bridge`. */
export const InlayerView = forwardRef<InlayerViewRef, InlayerViewProps>(function InlayerView(
  { path = "/", bridge, routes, onNativeRoute, media = "prompt", devServerUrl, ...props },
  ref,
) {
  const webView = useRef<WebViewHandle>(null);
  const origin = __DEV__ && devServerUrl ? devServerUrl.replace(/\/$/, "") : bundleOrigin();
  const [initialUri] = useState(() => origin + path);
  const [canGoBack, setCanGoBack] = useState(false);
  const pageUrl = useRef(initialUri);
  // The send callback runs later, from the bridge, so reading the refs there is safe.
  // oxlint-disable-next-line react/refs
  const [link] = useState(() =>
    wire(bridge ?? createBridge({ native: {} }), origin, (text) => {
      // Only a page on the app's own origin hears from the app.
      if (pageUrl.current !== origin && !pageUrl.current.startsWith(`${origin}/`)) return;
      const event = `new MessageEvent(${JSON.stringify(EVENT)}, { data: ${JSON.stringify(text)} })`;
      webView.current?.injectJavaScript(`window.dispatchEvent(${event}); true;`);
    }),
  );

  useImperativeHandle(ref, () => ({
    goBack: () => webView.current?.goBack(),
    reload: () => webView.current?.reload(),
    navigate: (to: string) => link.navigate(to),
  }));

  // A new `path` (for example from a deep link) moves the page without reloading it. The bridge
  // holds it until the page is ready.
  const firstPath = useRef(path);
  useEffect(() => {
    if (path === firstPath.current) return;
    firstPath.current = path;
    link.navigate(path);
  }, [path, link]);

  useEffect(() => {
    const subscription = BackHandler.addEventListener("hardwareBackPress", () => {
      if (!canGoBack) return false;
      webView.current?.goBack();
      return true;
    });
    return () => subscription.remove();
  }, [canGoBack]);

  return (
    <WebView
      allowsBackForwardNavigationGestures
      {...props}
      ref={webView}
      source={{ uri: initialUri }}
      originWhitelist={[`${origin}*`]}
      // Ours runs first, so the transport exists before the app's own script (a debugging hook, say).
      injectedJavaScriptBeforeContentLoaded={
        props.injectedJavaScriptBeforeContentLoaded
          ? `${TRANSPORT_SCRIPT}\n${props.injectedJavaScriptBeforeContentLoaded}`
          : TRANSPORT_SCRIPT
      }
      // Read by the media handlers in InlayerPackage (Android) and InlayerSchemeSetup (iOS).
      mediaCapturePermissionGrantType={media}
      onMessage={(event: WebViewMessageEvent) => {
        const { data, url } = event.nativeEvent;
        // Anything that isn't the bridge's goes to the app's own handler.
        if (!isInlayerMessage(data)) return props.onMessage?.(event);
        if (data === LOAD_MARKER) {
          // A new document: hold messages for it until its bridge says it's ready.
          pageUrl.current = url;
          link.reset();
          return;
        }
        link.receive(data, url).catch(() => {});
      }}
      onLoadStart={(event) => {
        pageUrl.current = event.nativeEvent.url;
        props.onLoadStart?.(event);
      }}
      onNavigationStateChange={(state) => {
        pageUrl.current = state.url;
        setCanGoBack(state.canGoBack);
        props.onNavigationStateChange?.(state);
      }}
      onShouldStartLoadWithRequest={(request) => {
        // Frames inside the page (embeds, ads) load on their own terms.
        if (request.isTopFrame === false)
          return props.onShouldStartLoadWithRequest?.(request) ?? true;
        const { target, path: to } = routeTarget(request.url, origin, routes);
        if (target === "native") onNativeRoute?.(to);
        if (target === "external") Linking.openURL(request.url).catch(() => {});
        if (target !== "web") return false;
        return props.onShouldStartLoadWithRequest?.(request) ?? true;
      }}
    />
  );
});
