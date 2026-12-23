import Foundation

/// Where the host keeps the exported web app. `url` gets a path inside the export that starts with `/`
/// and is already percent-decoded, and returns the file's URL, or nil when there's no such file.
public struct InlaidFiles {
  /// The folder every platform bundles the export in.
  public static let webDir = "inlaid-www"

  public let url: (String) -> URL?

  public init(url: @escaping (String) -> URL?) {
    self.url = url
  }

  /// Files under `root`, a folder on disk.
  public static func directory(_ root: URL) -> InlaidFiles {
    InlaidFiles { path in
      let file = root.appendingPathComponent(String(path.drop { $0 == "/" }))
      var isDirectory: ObjCBool = false
      let exists = FileManager.default.fileExists(atPath: file.path, isDirectory: &isDirectory)
      return exists && !isDirectory.boolValue ? file : nil
    }
  }

  /// Files in the app bundle's `inlaid-www` folder.
  public static var bundle: InlaidFiles {
    directory(Bundle.main.bundleURL.appendingPathComponent(webDir))
  }
}
