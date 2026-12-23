import { withInlayer } from "@inlayer/web/next";

export default withInlayer({
  // Does nothing, on purpose. A webpack() in the config (a disabled bundle analyzer adds one) makes
  // Next's webpack cache version the same for browser and inlayer builds, so check:variants only
  // catches a shared cache when this is here.
  webpack: (config) => config,
});
