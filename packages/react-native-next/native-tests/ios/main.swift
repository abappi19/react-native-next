// Runs RouteResolver against the shared fixtures: `bun run test:ios`.
import Foundation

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

let data = try Data(contentsOf: URL(fileURLWithPath: CommandLine.arguments[1]))
let fixture = try JSONDecoder().decode(Fixture.self, from: data)
let files = Set(fixture.files)
var failures = 0
for test in fixture.cases {
  let got = RouteResolver.resolve(test.path, table: fixture.table) { files.contains($0) }
  let want = Resolution(file: test.file, status: test.status, value: test.value)
  if got != want {
    failures += 1
    print("FAIL \(test.path): got \(got), want \(want)")
  }
}
print("\(fixture.cases.count - failures)/\(fixture.cases.count) passed")
exit(failures == 0 ? 0 : 1)
