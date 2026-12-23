import { defineConfig } from "oxlint";
import native from "oxlint-config-universe/native";

export default defineConfig({
  extends: [native],
  ignorePatterns: [
    "**/build",
    "example",
    "packages/react-native/example",
    "packages/react-native/src/webview",
  ],
  rules: {
    // Single-line guard clauses (`if (!x) return;`) are the house style.
    curly: "off",
  },
});
