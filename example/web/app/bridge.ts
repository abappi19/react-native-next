import { inlayer } from "@inlayer/web";

import type { AppBridge } from "../bridge";
import { setBanner } from "./banner";

/** This page's side of the bridge. In a plain browser `available` is false and calls fail at once. */
export const bridge = inlayer<AppBridge>({
  web: {
    cartCount: async () => 3,
    $showBanner: (text) => setBanner(text),
  },
});
