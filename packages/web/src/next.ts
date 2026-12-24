import { isInlayerBuild, VARIANT_EXTENSIONS } from "./consts/build.const.js";
import { PLACEHOLDER } from "./consts/route.const.js";

type WebpackConfig = { resolve?: { extensions?: string[] }; cache?: unknown };
// Only the fields it touches, kept loose so Next's own `NextConfig` type passes.
type NextConfig = {
  images?: object;
  turbopack?: { resolveExtensions?: string[] };
  webpack?: ((config: WebpackConfig, context: any) => WebpackConfig) | null;
};

// Next's own defaults, which `resolveExtensions` replaces rather than extends.
const TURBOPACK_EXTENSIONS = [".tsx", ".ts", ".jsx", ".js", ".mjs", ".json"];

/**
 * Wraps a Next config. In an inlayer build (`INLAYER=1`, set by `inlayer build`) it switches to a static
 * export with unoptimized images, and resolves `./name` to `name.inlayer.tsx` (and the other
 * `.inlayer.*` files) first, with webpack and with Turbopack. Every other build gets the config as it is.
 */
export function withInlayer<T extends NextConfig>(config: T): T & NextConfig {
  if (!isInlayerBuild()) return config;
  const { webpack } = config;
  return {
    ...config,
    output: "export",
    images: { ...config.images, unoptimized: true },
    turbopack: {
      ...config.turbopack,
      resolveExtensions: [
        ...VARIANT_EXTENSIONS,
        ...(config.turbopack?.resolveExtensions ?? TURBOPACK_EXTENSIONS),
      ],
    },
    webpack: (base: WebpackConfig, context: unknown) => {
      const result = webpack ? webpack(base, context) : base;
      result.resolve = {
        ...result.resolve,
        extensions: [...VARIANT_EXTENSIONS, ...(result.resolve?.extensions ?? [])],
      };
      // Its own persistent cache, so a browser build in the same folder never hands it stale modules.
      if (result.cache && typeof result.cache === "object") {
        const cache = result.cache as { name?: string };
        result.cache = { ...cache, name: `${cache.name ?? "default"}-inlayer` };
      }
      return result;
    },
  };
}

/**
 * `generateStaticParams` for an App Router dynamic page. Pass the segment as its folder spells it:
 * `"id"` for `[id]`, `"...slug"` for `[...slug]`, `"[...slug]"` for `[[...slug]]`. In an inlayer
 * build it exports one placeholder page that serves every value; elsewhere it returns no params.
 */
export function placeholderParams(segment: string) {
  return (): Record<string, string | string[] | undefined>[] => {
    if (!isInlayerBuild()) return [];
    const optional = segment.startsWith("[...");
    const name = segment.replace(/^\[?\.\.\./, "").replace(/\]$/, "");
    if (!segment.includes("...")) return [{ [name]: PLACEHOLDER }];
    return optional ? [{ [name]: [] }, { [name]: [PLACEHOLDER] }] : [{ [name]: [PLACEHOLDER] }];
  };
}
