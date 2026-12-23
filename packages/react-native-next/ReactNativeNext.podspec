require 'json'

package = JSON.parse(File.read(File.join(__dir__, 'package.json')))

Pod::Spec.new do |s|
  s.name           = 'ReactNativeNext'
  s.version        = package['version']
  s.summary        = package['description']
  s.license        = package['license']
  s.author         = package['author']
  s.homepage       = package['homepage']
  s.platforms      = { :ios => '15.1' }
  s.swift_version  = '5.9'
  s.source         = { git: 'https://github.com/abappi19/react-native-next.git', tag: "v#{s.version}" }

  s.source_files = 'ios/**/*.{h,m,mm,swift}'
  # Only plain Objective-C headers go in the module, so the Swift files build without React's C++ headers.
  s.public_header_files = 'ios/webview/RNNWebViewSchemeHandlers.h'

  install_modules_dependencies(s)
end
