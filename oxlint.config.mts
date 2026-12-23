import { defineConfig } from "oxlint";
import native from "oxlint-config-universe/native";

export default defineConfig({
  extends: [native],
  ignorePatterns: ["**/build", "example"],
  rules: {
    // Single-line guard clauses (`if (!x) return;`) are the house style.
    curly: "off",
  },
});
