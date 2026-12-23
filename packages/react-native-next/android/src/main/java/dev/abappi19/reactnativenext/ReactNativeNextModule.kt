package dev.abappi19.reactnativenext

import expo.modules.kotlin.exception.CodedException
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.util.function.BiFunction

class ReactNativeNextModule : Module() {
  override fun definition() = ModuleDefinition {
    Name("ReactNativeNext")

    Function("install") {
      if (!installed) {
        val context = appContext.reactContext ?: throw CodedException("React context isn't ready")
        // Registered through reflection so the module builds without a compile-time dependency on the fork.
        val registry = try {
          Class.forName("com.reactnativecommunity.webview.RNCWebViewRequestInterceptors")
        } catch (_: ClassNotFoundException) {
          throw CodedException("react-native-webview has no request interceptor registry. Install the fork react-native-next needs (see its README).")
        }
        registry.getMethod("register", BiFunction::class.java).invoke(null, NextRequestInterceptor(context.assets))
        installed = true
      }
      NextRequestInterceptor.ORIGIN
    }
  }

  companion object {
    @Volatile private var installed = false
  }
}
