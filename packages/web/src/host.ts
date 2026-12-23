// For inlayer hosts written in JavaScript (the React Native package). Web code doesn't need it.
export { createPeer } from "./services/peer.service.js";
export type { Peer, PeerOptions } from "./services/peer.service.js";
export { EVENT, NAVIGATE, PROTOCOL, TRANSPORT, WEB_ERROR } from "./consts/protocol.const.js";
export { InlayerError } from "./utils/inlayer-error.util.js";
export type { AnyContract, Caller, Handlers, InlayerContract } from "./types/contract.type.js";
export type { ErrorCode, Sender } from "./types/message.type.js";
