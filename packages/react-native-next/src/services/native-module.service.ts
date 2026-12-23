import { requireNativeModule } from "expo";

type ReactNativeNextModule = {
  /** Registers the request handler with the web view and returns the origin it serves. */
  install(): string;
};

let origin: string | undefined;

/** Origin the bundled web app is served from (`rnn://localhost` on iOS, `https://rnn.localhost` on Android). */
export function bundleOrigin(): string {
  origin ??= requireNativeModule<ReactNativeNextModule>("ReactNativeNext").install();
  return origin;
}
