import type { InlayerContract } from "@inlayer/web";

/** What the app and this site call on each other. The React Native, Flutter and KMP examples share it. */
export type AppBridge = InlayerContract<{
  native: {
    getPlatform(): Promise<string>;
    confirm(question: string): Promise<boolean>;
    track(event: string): Promise<void>;
  };
  web: {
    cartCount(): Promise<number>;
    showBanner(text: string): Promise<void>;
  };
}>;
