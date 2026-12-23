# Spec

What every inlayer host and the web package follow, and the fixtures they all test against. A host for a
new framework starts here.

| File                     | What it covers                                                                                  |
| ------------------------ | ----------------------------------------------------------------------------------------------- |
| `ROUTES.md`              | Serving the exported web app: origins, the route table, resolving a path, responses             |
| `RPC.md`                 | The bridge protocol: transport, messages, `$` methods, errors, checks, handshake, contract file |
| `WEB-BUILD.md`           | The web build: the inlayer switch and the `.inlayer.*` file variants                              |
| `fixtures/routes/*.json` | Resolver cases for the `next`, `spa` and `static` adapters                                      |
| `fixtures/rpc.json`      | Receiver cases for the bridge protocol                                                          |

The framework-free native code that implements `ROUTES.md` and the transport in `RPC.md` is in
`native/ios` (a Swift package) and `native/android` (an Android library).
