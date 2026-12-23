import { useSyncExternalStore } from "react";

let text = "";
const listeners = new Set<() => void>();

export function setBanner(next: string) {
  text = next;
  listeners.forEach((listener) => listener());
}

export const useBanner = () =>
  useSyncExternalStore(
    (listener) => (listeners.add(listener), () => void listeners.delete(listener)),
    () => text,
    () => "",
  );
