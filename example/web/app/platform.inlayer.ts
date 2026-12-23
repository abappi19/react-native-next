import { bridge } from "./bridge";

/** Where the page runs, asked from the app. Replaces platform.ts in the app build. */
export const platformName = (() =>
  bridge.native.getPlatform()) satisfies typeof import("./platform").platformName;
