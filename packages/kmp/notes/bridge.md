# Bridge

Calls between the page and the app, following `spec/RPC.md`.

- [x] The page calls methods registered with `handle`; arguments decode with kotlinx.serialization
- [x] The app calls the page with `call` (suspends) and sends any page method without waiting with `send` (a `$name` signal)
- [x] A `$name` signal from the page runs the `name` handler and drops its result; handler names never start with `$`
- [x] Calls and signals to the page wait for the page's `ready`, then go out in order
- [x] Calls time out after 30 seconds by default, and fail with `TIMEOUT` when the page reloads first
- [x] Only the main frame on the app origin may call; frames inside the page get `FORBIDDEN`
- [x] The page's uncaught errors reach `onWebError`
- [ ] Debug-build warnings from `_inlayer/contract.json`

## How it's built

**One `handle` for any number of arguments.** The handler reads arguments with `arg<T>(index)`. Separate overloads for zero, one and two arguments were tried first, but Kotlin can't choose between them for a lambda with no parameters once ktlint removes the `->`.

**No generated bindings.** Kotlin/Native has no reflection, so dispatching from an interface would need KSP. Method names as strings with typed arguments keep the package free of code generation.

**The receiver checks in the spec's order:** version, then frame and origin, then method, then handler. On Android the transport passes each message's sender (`InlayerSender`), and on iOS the script message's frame info gives the same.

**A new document announces itself.** The transport script posts `__inlayer:load` on the bridge's own channel before anything else, and the bridge goes back to queueing when it arrives. Web view callbacks such as `onPageStarted` can't be used for this: some fire for history changes after the page is ready, which would leave calls queued forever. On Android `native/android`'s `InlayerBridge` sends it and calls `onLoad`.

**Use it from the main thread.** The pending calls and the queue aren't locked; Compose callers are on the main thread already.
