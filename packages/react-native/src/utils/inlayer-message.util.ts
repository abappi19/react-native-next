import { LOAD_MARKER } from "../consts/message.const";

/** True for the bridge's own messages (`spec/RPC.md`): the load marker, or JSON with a protocol version. */
export function isInlayerMessage(data: string): boolean {
  if (data === LOAD_MARKER) return true;
  try {
    const message: unknown = JSON.parse(data);
    return typeof message === "object" && message !== null && "v" in message;
  } catch {
    return false;
  }
}
