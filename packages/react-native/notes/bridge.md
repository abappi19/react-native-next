# Bridge

Calls between the page and the app, over the protocol in `spec/RPC.md`.

- [x] One contract type gives both sides their types; `createBridge<C>` checks the app's handlers
- [x] The app calls the page through `bridge.web`; calls made before the page is ready wait for it
- [x] Every method has a `$` twin that sends without waiting, in both directions; handlers use plain names
- [x] Only own keys of `native` can be called
- [x] Only the main frame on the app's origin can call; anything else gets `FORBIDDEN`
- [x] Every message carries a protocol version; a mismatch gets `VERSION`
- [x] Calls time out after 30 seconds by default
- [x] The page's uncaught errors and rejections reach `onWebError`
- [x] Messages are JSON; nothing is evaluated as code
- [x] The app's `injectedJavaScriptBeforeContentLoaded` runs after the bridge script, and messages that aren't the bridge's reach the app's `onMessage`
- [ ] Warn when the app's handlers don't match `_inlayer/contract.json`

## Won't do

- **Generated bindings.** The contract is a TypeScript type both apps import, which keeps the bridge
  one object on each side.
