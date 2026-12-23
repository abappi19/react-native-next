// swift-tools-version: 5.9
import PackageDescription

let package = Package(
  name: "inlayer",
  platforms: [.iOS("15.1")],
  products: [.library(name: "inlayer", targets: ["inlayer"])],
  dependencies: [.package(name: "FlutterFramework", path: "../FlutterFramework")],
  targets: [
    // `Sources/inlayer/core` is the shared native core (native/ios in the repo, copied in before publishing).
    .target(name: "inlayer", dependencies: [.product(name: "FlutterFramework", package: "FlutterFramework")])
  ]
)
