import { cpSync, existsSync, rmSync } from "node:fs";
import { join, resolve } from "node:path";

import { IOSConfig, withDangerousMod, withXcodeProject } from "expo/config-plugins";
import type { ConfigPlugin } from "expo/config-plugins";

import { ROUTE_TABLE_FILE, WEB_DIR } from "./consts/route.const";

type Options = {
  /** The Next app's export folder, relative to the Expo project, for example `../next/out`. */
  webDir: string;
};

function copyWeb(projectRoot: string, webDir: string, target: string) {
  const source = resolve(projectRoot, webDir);
  if (!existsSync(join(source, ROUTE_TABLE_FILE))) {
    throw new Error(
      `react-native-next: ${source} has no ${ROUTE_TABLE_FILE}. Run \`react-native-next build\` in the Next app first.`,
    );
  }
  rmSync(target, { recursive: true, force: true });
  cpSync(source, target, { recursive: true });
}

/** Copies the exported web app into the native projects at prebuild. */
const withReactNativeNext: ConfigPlugin<Options> = (config, { webDir }) => {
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

export default withReactNativeNext;
