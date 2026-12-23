// swift-tools-version:5.9
// The framework-free iOS core: the resolver, the URL scheme handler and the bridge transport.
// Hosts (the React Native pod, the Flutter plugin) build these sources into their own module.
import PackageDescription

let package = Package(
  name: "Inlaid",
  platforms: [.iOS(.v15), .macOS(.v12)],
  products: [.library(name: "Inlaid", targets: ["Inlaid"])],
  targets: [
    .target(name: "Inlaid"),
    // Reads the shared fixtures from spec/fixtures in the repo.
    .testTarget(name: "InlaidTests", dependencies: ["Inlaid"]),
  ]
)
