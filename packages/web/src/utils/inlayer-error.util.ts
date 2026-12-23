import type { ErrorCode } from "../types/message.type.js";

/** A failed bridge call, with the code from `spec/RPC.md`. */
export class InlayerError extends Error {
  constructor(
    readonly code: ErrorCode,
    message: string,
  ) {
    super(message);
    this.name = "InlayerError";
  }
}
