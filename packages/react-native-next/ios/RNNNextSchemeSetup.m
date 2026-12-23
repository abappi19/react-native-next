#import <Foundation/Foundation.h>

#import "webview/RNNWebViewSchemeHandlers.h"
// The Swift header's path depends on whether the pod builds as a framework or a static library.
#if __has_include(<ReactNativeNext/ReactNativeNext-Swift.h>)
#import <ReactNativeNext/ReactNativeNext-Swift.h>
#else
#import "ReactNativeNext-Swift.h"
#endif

/// Gives every web view the handler that serves the bundled web app on `rnn://localhost`.
@interface RNNNextSchemeSetup : NSObject
@end

@implementation RNNNextSchemeSetup

+ (void)load
{
  [RNNWebViewSchemeHandlers registerHandler:RNNNextSchemeHandler.shared forScheme:RNNNextSchemeHandler.scheme];
}

@end
