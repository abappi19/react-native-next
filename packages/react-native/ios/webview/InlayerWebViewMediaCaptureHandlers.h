/**
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

#import <WebKit/WebKit.h>

#import "InlayerWebViewImpl.h"

NS_ASSUME_NONNULL_BEGIN

/** Returns a `WKPermissionDecision` to answer the request, or nil to leave it to the next handler. */
typedef NSNumber *_Nullable (^InlayerWebViewMediaCaptureHandler)(InlayerWebViewImpl *view, WKSecurityOrigin *origin, WKFrameInfo *frame, WKMediaCaptureType type);

/**
 * App-wide list of handlers for the page's camera and microphone requests. Native code registers a
 * handler once; the first one that returns a decision answers the request.
 */
API_AVAILABLE(ios(15.0))
@interface InlayerWebViewMediaCaptureHandlers : NSObject

+ (void)registerHandler:(InlayerWebViewMediaCaptureHandler)handler;
+ (nullable NSNumber *)handle:(InlayerWebViewImpl *)view origin:(WKSecurityOrigin *)origin frame:(WKFrameInfo *)frame type:(WKMediaCaptureType)type;

@end

NS_ASSUME_NONNULL_END
