import AVFoundation
import WebKit
import XCTest

@testable import Inlayer

/// The media policy (`spec/ROUTES.md`): app origin and main frame only, and `grant` never prompts.
final class MediaTests: XCTestCase {
  private let app = InlayerSchemeHandler.origin

  private func decide(
    _ policy: InlayerMediaPolicy,
    origin: String? = nil,
    mainFrame: Bool = true,
    type: WKMediaCaptureType = .camera,
    held: Set<AVMediaType> = []
  ) -> WKPermissionDecision {
    InlayerMedia.decide(policy: policy, origin: origin ?? app, isMainFrame: mainFrame, type: type, held: held.contains)
  }

  func testDenyNeverGrants() {
    XCTAssertEqual(decide(.deny, held: [.video, .audio]), .deny)
  }

  func testPromptGrantsSoIOSCanAsk() {
    XCTAssertEqual(decide(.prompt), .grant)
    XCTAssertEqual(decide(.prompt, type: .cameraAndMicrophone), .grant)
  }

  func testGrantOnlyWhatTheAppHolds() {
    XCTAssertEqual(decide(.grant, held: [.video]), .grant)
    XCTAssertEqual(decide(.grant), .deny)
    XCTAssertEqual(decide(.grant, type: .microphone, held: [.video]), .deny)
    XCTAssertEqual(decide(.grant, type: .cameraAndMicrophone, held: [.video]), .deny)
    XCTAssertEqual(decide(.grant, type: .cameraAndMicrophone, held: [.video, .audio]), .grant)
  }

  func testOtherOriginsAndFramesAreDenied() {
    for policy in [InlayerMediaPolicy.prompt, .grant] {
      XCTAssertEqual(decide(policy, origin: "https://example.com", held: [.video]), .deny)
      XCTAssertEqual(decide(policy, origin: "inlayer://other", held: [.video]), .deny)
      XCTAssertEqual(decide(policy, mainFrame: false, held: [.video]), .deny)
    }
  }
}
