/** The one switch that marks a build as being for inlayer. `inlayer build` sets it to `1`. */
export const BUILD_ENV = "INLAYER";

export const isInlayerBuild = (): boolean => process.env[BUILD_ENV] === "1";

/** Resolved before the usual extensions in an inlayer build, so `./api` finds `api.inlayer.ts`. */
export const VARIANT_EXTENSIONS = [
  ".inlayer.tsx",
  ".inlayer.ts",
  ".inlayer.jsx",
  ".inlayer.js",
  ".inlayer.mjs",
];
