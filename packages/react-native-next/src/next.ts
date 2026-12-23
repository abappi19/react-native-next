import { BUILD_ENV } from "./consts/env.const";
import { PLACEHOLDER } from "./consts/route.const";

type NextConfig = Record<string, unknown> & { images?: Record<string, unknown> };

/**
 * Wraps a Next config. Under `react-native-next build` it switches to a static export with
 * unoptimized images; every other build (the web deploy, `next dev`) gets the config unchanged.
 */
export function withReactNativeNext<T extends NextConfig>(config: T): T {
  if (process.env[BUILD_ENV] !== "1") return config;
  return { ...config, output: "export", images: { ...config.images, unoptimized: true } };
}

/**
 * `generateStaticParams` for an App Router dynamic page. Pass the segment as its folder spells it:
 * `"id"` for `[id]`, `"...slug"` for `[...slug]`, `"[...slug]"` for `[[...slug]]`. In the app build
 * it exports one placeholder page that serves every value; elsewhere it returns no params.
 */
export function placeholderParams(segment: string) {
  return (): Record<string, string | string[] | undefined>[] => {
    if (process.env[BUILD_ENV] !== "1") return [];
    const optional = segment.startsWith("[...");
    const name = segment.replace(/^\[?\.\.\./, "").replace(/\]$/, "");
    if (!segment.includes("...")) return [{ [name]: PLACEHOLDER }];
    return optional ? [{ [name]: [] }, { [name]: [PLACEHOLDER] }] : [{ [name]: [PLACEHOLDER] }];
  };
}
