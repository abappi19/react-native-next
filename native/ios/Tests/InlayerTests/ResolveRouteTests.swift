import Foundation
import XCTest

@testable import Inlayer

/// Runs RouteResolver against the shared fixtures in `spec/fixtures/routes`, like every other port.
final class ResolveRouteTests: XCTestCase {
  struct Fixture: Decodable {
    struct Case: Decodable {
      let path: String
      let file: String
      let status: Int
      let value: String?
    }

    let files: [String]
    let table: RouteTable
    let cases: [Case]
  }

  func testNext() throws { try check("next.json") }
  func testSpa() throws { try check("spa.json") }
  func testStatic() throws { try check("static.json") }

  private func check(_ name: String) throws {
    let url = URL(fileURLWithPath: #filePath)
      .deletingLastPathComponent().appendingPathComponent("../../../../spec/fixtures/routes/\(name)")
    let fixture = try JSONDecoder().decode(Fixture.self, from: Data(contentsOf: url))
    let files = Set(fixture.files)
    for test in fixture.cases {
      let got = RouteResolver.resolve(test.path, table: fixture.table) { files.contains($0) }
      XCTAssertEqual(got, Resolution(file: test.file, status: test.status, value: test.value), "\(name) \(test.path)")
    }
  }
}
