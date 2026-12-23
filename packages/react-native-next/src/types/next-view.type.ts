import type { WebViewProps } from "react-native-webview";

import type { BridgeCall, ErrorReport, Handlers } from "./bridge.type";

/** Where a navigation goes: stay in the web app, open a native screen, or leave the app. */
export type RouteTarget = "web" | "native" | "external";

/** Checked in order; the first rule whose `match` fits the path (or full URL) decides. */
export type RouteRule = { match: RegExp; target: RouteTarget };

export type NextViewProps = Omit<WebViewProps, "source" | "onMessage" | "originWhitelist"> & {
  /** Path to open, for example `/items/123`. Changing it later navigates the page in place. */
  path?: string;
  /** Functions the page can call through `nativeBridge()`. */
  handlers?: Handlers;
  /** Rules for paths the web app doesn't own. Off-origin URLs default to `external`. */
  routes?: RouteRule[];
  /** Called for a navigation a `native` rule matched. */
  onNativeRoute?: (path: string) => void;
  /** Called after each bridge call, for logs and metrics. */
  onBridgeCall?: (call: BridgeCall) => void;
  /** Called with errors the page didn't catch. */
  onWebError?: (error: ErrorReport["webError"]) => void;
  /** In development, load this Next dev server (for example `http://localhost:3000`) instead of the bundle. */
  devServerUrl?: string;
};

export type NextViewRef = {
  /** Sends an event the page receives with `onNativeEvent`. */
  emit: (event: string, data?: unknown) => void;
  goBack: () => void;
  reload: () => void;
};
