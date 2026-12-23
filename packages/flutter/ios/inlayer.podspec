Pod::Spec.new do |s|
  s.name             = 'inlayer'
  s.version          = '0.1.0'
  s.summary          = 'Runs a web app\'s static build inside a Flutter app.'
  s.homepage         = 'https://github.com/axonpack/inlayer'
  s.license          = { :file => '../LICENSE' }
  s.author           = { 'axonpack' => 'https://github.com/axonpack' }
  s.source           = { :path => '.' }
  # `core` is the shared native core (native/ios in the repo, copied in before publishing).
  s.source_files     = 'inlayer/Sources/inlayer/*.swift', 'inlayer/Sources/inlayer/core/*.swift'
  s.dependency 'Flutter'
  s.platform = :ios, '15.1'
  s.pod_target_xcconfig = { 'DEFINES_MODULE' => 'YES' }
  s.swift_version = '5.9'
end
