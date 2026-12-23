// swift-tools-version:5.9
// The framework-free iOS core: the resolver, the URL scheme handler and the bridge transport.
// Hosts (the React Native pod, the Flutter plugin) build these sources into their own module.
import PackageDescription

let package = Package(
  name: "Inlayer",
  platforms: [.iOS(.v15), .macOS(.v12)],
  products: [.library(name: "Inlayer", targets: ["Inlayer"])],
  targets: [
    .target(name: "Inlayer"),
    // Reads the shared fixtures from spec/fixtures in the repo.
    .testTarget(name: "InlayerTests", dependencies: ["Inlayer"]),
  ]
)
