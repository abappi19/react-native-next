#import <Foundation/Foundation.h>

#import "webview/InlayerWebViewSchemeHandlers.h"
// The Swift header's path depends on whether the pod builds as a framework or a static library.
#if __has_include(<InlayerReactNative/InlayerReactNative-Swift.h>)
#import <InlayerReactNative/InlayerReactNative-Swift.h>
#else
#import "InlayerReactNative-Swift.h"
#endif

/// Gives every web view the handler that serves the bundled web app on `inlayer://localhost`.
@interface InlayerSchemeSetup : NSObject
@end

@implementation InlayerSchemeSetup

+ (void)load
{
  // The handler from native/ (copied to ios/core), serving the app bundle's inlayer-www folder.
  [InlayerWebViewSchemeHandlers registerHandler:[InlayerSchemeHandler new] forScheme:InlayerSchemeHandler.scheme];
}

@end
