import type { InlayerBridge } from "../services/bridge.service";
import type { WebViewProps } from "../webview/WebView";

/** Where a navigation goes: stay in the web app, open a native screen, or leave the app. */
export type RouteTarget = "web" | "native" | "external";

/** Checked in order; the first rule whose `match` fits the path (or full URL) decides. */
export type RouteRule = { match: RegExp; target: RouteTarget };

export type InlayerViewProps = Omit<
  WebViewProps,
  | "source"
  | "onMessage"
  | "originWhitelist"
  | "injectedJavaScriptBeforeContentLoaded"
  | "mediaCapturePermissionGrantType"
> & {
  /** Path to open, for example `/items/123`. Changing it later moves the page in place. */
  path?: string;
  /** The app's side of the bridge, from `createBridge`. */
  bridge?: InlayerBridge<any>;
  /** Rules for paths the web app doesn't own. Off-origin URLs default to `external`. */
  routes?: RouteRule[];
  /** Called for a navigation a `native` rule matched. */
  onNativeRoute?: (path: string) => void;
  /**
   * The page's camera and microphone: `deny`, `prompt` (default, the system asks for a permission
   * the app doesn't hold yet) or `grant` (only what the app already holds). Only the app origin is
   * granted. On iOS the config plugin adds the usage keys `getUserMedia` needs unless this is `deny`.
   */
  media?: "deny" | "prompt" | "grant";
  /** In development, load this dev server (for example `http://localhost:3000`) instead of the bundle. */
  devServerUrl?: string;
};

export type InlayerViewRef = {
  goBack: () => void;
  reload: () => void;
  /** Moves the page to `path` in place, like a new `path` prop, even when it's the same path again. */
  navigate: (path: string) => void;
};
