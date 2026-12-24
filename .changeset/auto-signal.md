---
"@inlayer/web": minor
"@inlayer/react-native": minor
---

Every contract method gets a `$` twin that doesn't wait.

- Declare each method once, with its plain name and a promise return: `track(event: string): Promise<void>`
- Callers get `$name` for every method on both sides: `bridge.native.$getUser("1")` and `bridge.web.$cartCount()` send without waiting and return `void`
- Handlers implement the plain name only. A `$track` signal runs the `track` handler, drops its result and never sends an error back
- A contract key that starts with `$` is now a type error, and `contract.json` lists plain names
- Migration: remove the `$` methods from your contract (declare them as plain methods that return a promise), rename their handlers to the plain name, and call `$name` wherever you don't want to wait
