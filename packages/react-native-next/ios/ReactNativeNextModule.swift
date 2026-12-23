import ExpoModulesCore

public class ReactNativeNextModule: Module {
  public func definition() -> ModuleDefinition {
    Name("ReactNativeNext")

    Function("install") { () throws -> String in
      try NextSchemeHandler.install()
      return NextSchemeHandler.origin
    }
  }
}
