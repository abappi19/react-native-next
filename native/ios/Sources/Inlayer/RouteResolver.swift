import Foundation

/// Route table written by `inlayer build` (`_inlayer/routes.json`).
struct RouteTable: Decodable {
  struct Route: Decodable {
    let page: String
    let regex: String
    let file: String
    let emptyFile: String?
    let substitute: Bool
  }

  let placeholder: String
  let csp: String
  let routes: [Route]
  let fallback: String?
}

struct Resolution: Equatable {
  let file: String
  let status: Int
  let value: String?
}

/// Swift port of the TypeScript resolver (`spec/ROUTES.md`); every port runs against `spec/fixtures/routes`.
enum RouteResolver {
  private static let pageSuffix = try! NSRegularExpression(pattern: #"^(.*?)(\.html|\.txt|/__next\.[^/]*\.txt)$"#)
  private static let safeValue = try! NSRegularExpression(pattern: "^[A-Za-z0-9._~%/-]+$")
  private static let lastSegmentHasDot = try! NSRegularExpression(pattern: #"\.[^/]*$"#)

  static func resolve(_ pathname: String, table: RouteTable, isFile: (String) -> Bool) -> Resolution {
    var path = pathname.count > 1 ? trimTrailingSlashes(pathname) : "/"
    if path != "/" && isFile(path) { return Resolution(file: path, status: 200, value: nil) }
    if path == "/" { path = "/index" }

    var base = path
    var suffixes = [".html", "/index.html"]
    if let match = firstMatch(pageSuffix, path) {
      base = group(match, 1, in: path) ?? path
      suffixes = [group(match, 2, in: path) ?? ""]
    }

    for suffix in suffixes where isFile(base + suffix) {
      return Resolution(file: base + suffix, status: 200, value: nil)
    }

    let subject = base == "/index" ? "/" : base
    for route in table.routes {
      guard let regex = try? NSRegularExpression(pattern: route.regex), let match = firstMatch(regex, subject) else { continue }
      let value = group(match, 1, in: subject)
      guard let file = value == nil ? route.emptyFile : route.file else { continue }
      for suffix in suffixes where isFile(file + suffix) {
        let swap = route.substitute && value.map { firstMatch(safeValue, $0) != nil } == true
        return Resolution(file: file + suffix, status: 200, value: swap ? value : nil)
      }
    }

    if let fallback = table.fallback, firstMatch(lastSegmentHasDot, path) == nil, isFile(fallback) {
      return Resolution(file: fallback, status: 200, value: nil)
    }
    return Resolution(file: "/404.html", status: 404, value: nil)
  }

  private static func trimTrailingSlashes(_ path: String) -> String {
    var result = Substring(path)
    while result.hasSuffix("/") { result = result.dropLast() }
    return String(result)
  }

  private static func firstMatch(_ regex: NSRegularExpression, _ text: String) -> NSTextCheckingResult? {
    regex.firstMatch(in: text, range: NSRange(text.startIndex..., in: text))
  }

  private static func group(_ match: NSTextCheckingResult, _ index: Int, in text: String) -> String? {
    guard index < match.numberOfRanges, let range = Range(match.range(at: index), in: text) else { return nil }
    return String(text[range])
  }
}
