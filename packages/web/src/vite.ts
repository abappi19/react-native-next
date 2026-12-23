import { existsSync, readFileSync } from "node:fs";

import { isInlayerBuild, VARIANT_EXTENSIONS } from "./consts/build.const.js";

// Vite's own defaults, which `resolve.extensions` replaces rather than extends.
const VITE_EXTENSIONS = [".mjs", ".js", ".mts", ".ts", ".jsx", ".tsx", ".json"];

/**
 * Vite plugin. In an inlayer build (`INLAYER=1`) it resolves `./name` to `name.inlayer.ts` (and the
 * other `.inlayer.*` files) first, and builds from `index.inlayer.html` when it sits next to
 * `index.html`. Every other build is left alone.
 */
export function inlayer() {
  const on = isInlayerBuild();
  return {
    name: "inlayer",
    // Changed in place: a returned config would be merged after the project's own extensions.
    config(config: { resolve?: { extensions?: string[] } }) {
      if (!on) return;
      config.resolve ??= {};
      config.resolve.extensions = [
        ...VARIANT_EXTENSIONS,
        ...(config.resolve.extensions ?? VITE_EXTENSIONS),
      ];
    },
    transformIndexHtml: {
      order: "pre" as const,
      handler(html: string, context: { filename: string }) {
        const variant = context.filename.replace(/\.html$/, ".inlayer.html");
        return on && existsSync(variant) ? readFileSync(variant, "utf8") : html;
      },
    },
  };
}
