import { forwardRef, useEffect, useImperativeHandle, useRef, useState } from "react";
import type { ComponentType, Ref } from "react";
import { BackHandler, Linking } from "react-native";

import { bundleOrigin } from "../consts/route.const";
import { NAVIGATE_EVENT, PROTOCOL } from "../types/bridge.type";
import type { NextViewProps, NextViewRef } from "../types/next-view.type";
import { handleBridgeMessage } from "../utils/handle-bridge-message.util";
import { routeTarget } from "../utils/route-target.util";
import VendoredWebView from "../webview/WebView";
import type { WebViewMessageEvent } from "../webview/WebViewTypes";

declare const __DEV__: boolean;

/** The methods NextView uses on the web view's ref. */
type WebViewHandle = { goBack(): void; reload(): void; postMessage(message: string): void };
// The platform files (`WebView.ios.tsx`, `WebView.android.tsx`) forward a ref; the fallback the
// type checker sees doesn't declare one.
const WebView = VendoredWebView as unknown as ComponentType<
  NextViewProps & Record<string, unknown> & { ref?: Ref<WebViewHandle> }
>;

/** Shows the bundled Next.js app (or a dev server) and connects it to native code. */
export const NextView = forwardRef<NextViewRef, NextViewProps>(function NextView(
  {
    path = "/",
    handlers = {},
    routes,
    onNativeRoute,
    onBridgeCall,
    onWebError,
    devServerUrl,
    ...props
  },
  ref,
) {
  const webView = useRef<WebViewHandle>(null);
  const origin = __DEV__ && devServerUrl ? devServerUrl.replace(/\/$/, "") : bundleOrigin();
  const [initialUri] = useState(() => origin + path);
  const [canGoBack, setCanGoBack] = useState(false);
  const shownPath = useRef(path);

  const emit = (event: string, data?: unknown) =>
    webView.current?.postMessage(JSON.stringify({ rnn: PROTOCOL, event, data }));

  useImperativeHandle(ref, () => ({
    emit,
    goBack: () => webView.current?.goBack(),
    reload: () => webView.current?.reload(),
  }));

  const loaded = useRef(false);
  const latestPath = useRef(path);

  // A new `path` (for example from a deep link) moves the page without reloading it. One that
  // arrives before the page has loaded is sent once it has.
  const syncPath = () => {
    if (!loaded.current || latestPath.current === shownPath.current) return;
    shownPath.current = latestPath.current;
    emit(NAVIGATE_EVENT, latestPath.current);
  };
  useEffect(() => {
    latestPath.current = path;
    syncPath();
  }, [path]);

  useEffect(() => {
    const subscription = BackHandler.addEventListener("hardwareBackPress", () => {
      if (!canGoBack) return false;
      webView.current?.goBack();
      return true;
    });
    return () => subscription.remove();
  }, [canGoBack]);

  const onMessage = async (event: WebViewMessageEvent) => {
    const { data, url } = event.nativeEvent;
    const reply = await handleBridgeMessage(data, url, origin, handlers, {
      onCall: onBridgeCall,
      onWebError,
    });
    if (reply) webView.current?.postMessage(reply);
  };

  return (
    <WebView
      allowsBackForwardNavigationGestures
      {...props}
      ref={webView}
      source={{ uri: initialUri }}
      originWhitelist={[`${origin}*`]}
      onMessage={onMessage}
      onLoadEnd={(event) => {
        loaded.current = true;
        syncPath();
        props.onLoadEnd?.(event);
      }}
      onNavigationStateChange={(state) => {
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
