import { join } from "node:path";

import {
  AndroidConfig,
  IOSConfig,
  withAppBuildGradle,
  withDangerousMod,
  withInfoPlist,
  withXcodeProject,
} from "expo/config-plugins";
import type { ConfigPlugin } from "expo/config-plugins";

import { WEB_DIR } from "./consts/route.const";
import { copyWeb } from "./utils/copy-web.util";

type Options = {
  /** The web export, relative to the Expo project, for example `../web/out`. */
  webDir: string;
  /** Set to `deny` when every `InlayerView` uses `media="deny"`, to leave out the iOS usage keys. */
  media?: "deny" | "prompt" | "grant";
  /** iOS camera usage text, shown in the permission dialog. */
  cameraUsage?: string;
  /** iOS microphone usage text, shown in the permission dialog. */
  microphoneUsage?: string;
};

// AGP's default without `<dir>_*`, which would drop `_inlayer/` and `_next/` from the APK.
const IGNORE_ASSETS = "!.svn:!.cvs:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~";

/** Copies the exported web app into the native projects at prebuild. */
const withInlayer: ConfigPlugin<Options> = (
  config,
  { webDir, media, cameraUsage, microphoneUsage },
) => {
  // WebKit exposes `getUserMedia` only when these keys exist. An app's own text wins.
  if (media !== "deny") {
    config = withInfoPlist(config, (mod) => {
      mod.modResults.NSCameraUsageDescription ??=
        cameraUsage ?? "The app's web pages can use the camera.";
      mod.modResults.NSMicrophoneUsageDescription ??=
        microphoneUsage ?? "The app's web pages can use the microphone.";
      return mod;
    });
  }
  // The web view fails every load without it, intercepted ones included.
  config = AndroidConfig.Permissions.withPermissions(config, ["android.permission.INTERNET"]);
  config = withAppBuildGradle(config, (mod) => {
    const gradle = mod.modResults.contents;
    // Keep an app's own pattern (Expo's template has one) and only drop `<dir>_*` from it.
    mod.modResults.contents = gradle.includes("ignoreAssetsPattern")
      ? gradle.replaceAll(":<dir>_*", "")
      : gradle.replace(
          /^android \{/m,
          `android {\n    androidResources {\n        ignoreAssetsPattern = "${IGNORE_ASSETS}"\n    }`,
        );
    return mod;
  });
  config = withDangerousMod(config, [
    "android",
    (mod) => {
      const assets = join(mod.modRequest.platformProjectRoot, "app/src/main/assets", WEB_DIR);
      copyWeb(mod.modRequest.projectRoot, webDir, assets);
      return mod;
    },
  ]);
  config = withDangerousMod(config, [
    "ios",
    (mod) => {
      const name = IOSConfig.XcodeUtils.getProjectName(mod.modRequest.projectRoot);
      copyWeb(
        mod.modRequest.projectRoot,
        webDir,
        join(mod.modRequest.platformProjectRoot, name, WEB_DIR),
      );
      return mod;
    },
  ]);
  return withXcodeProject(config, (mod) => {
    const project = mod.modResults;
    const groupName = IOSConfig.XcodeUtils.getProjectName(mod.modRequest.projectRoot);
    // The app's group has no folder of its own, so the path starts from the ios folder.
    const filePath = `${groupName}/${WEB_DIR}`;
    if (!project.hasFile(filePath)) {
      // A folder reference, so Xcode copies the whole tree with its paths kept.
      const file = project.addResourceFile(
        filePath,
        { lastKnownFileType: "folder" },
        project.findPBXGroupKey({ name: groupName }),
      );
      if (file) file.target = project.getFirstTarget().uuid;
    }
    return mod;
  });
};

export default withInlayer;
