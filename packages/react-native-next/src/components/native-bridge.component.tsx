"use client";
import { useEffect } from "react";

import { installBridge } from "../services/web-bridge.service";

/**
 * Put once in the root layout (or `_app`). It connects every page to the app, so deep links can
 * move the page and uncaught errors reach `onWebError`, even on pages that never call native code.
 */
export function NativeBridge(): null {
  useEffect(installBridge, []);
  return null;
}
