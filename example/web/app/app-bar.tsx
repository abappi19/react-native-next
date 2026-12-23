"use client";
import { useBanner } from "./banner";
// Importing the bridge connects the page to the app, so every page loads it through this bar.
import "./bridge";

export function AppBar() {
  const banner = useBanner();
  return banner ? <p id="banner">{banner}</p> : null;
}
