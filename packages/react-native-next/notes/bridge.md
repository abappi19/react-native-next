# Bridge

Calling native functions from the page.

- [x] The page calls `nativeBridge<T>().method(...)` and gets a typed promise
- [x] Only own keys of `handlers` can be called
- [x] Only pages on the app's origin can call; other frames and origins get `FORBIDDEN`
- [x] Every message carries a protocol version; a mismatch gets `VERSION`
- [x] Calls time out after 30 seconds by default
- [x] The app sends events with `emit`, and the page listens with `onNativeEvent`
- [x] `onBridgeCall` reports each call's method, time and error code
- [x] The page's uncaught errors and rejections reach `onWebError`
- [x] Messages to the page are JSON; nothing is evaluated as code

## Won't do

- **Generated bindings.** The handler type is shared as a TypeScript type, which keeps the bridge one object on each side.
