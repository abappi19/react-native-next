require 'json'

package = JSON.parse(File.read(File.join(__dir__, 'package.json')))

Pod::Spec.new do |s|
  s.name           = 'InlayerReactNative'
  s.version        = package['version']
  s.summary        = package['description']
  s.license        = package['license']
  s.author         = package['author']
  s.homepage       = package['homepage']
  s.platforms      = { :ios => '15.1' }
  s.swift_version  = '5.9'
  s.source         = { git: 'https://github.com/axonpack/inlayer.git', tag: "v#{s.version}" }

  # ios/core is the shared native/ios code, copied in by scripts/copy-native-core.sh.
  s.source_files = 'ios/**/*.{h,m,mm,swift}'
  # Only plain Objective-C headers go in the module, so the Swift files build without React's C++ headers.
  s.public_header_files = 'ios/webview/InlayerWebViewSchemeHandlers.h'

  install_modules_dependencies(s)
end
