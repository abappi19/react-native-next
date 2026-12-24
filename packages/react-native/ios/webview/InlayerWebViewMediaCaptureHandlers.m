/**
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

#import "InlayerWebViewMediaCaptureHandlers.h"

static NSMutableArray<InlayerWebViewMediaCaptureHandler> *handlers;

@implementation InlayerWebViewMediaCaptureHandlers

+ (void)registerHandler:(InlayerWebViewMediaCaptureHandler)handler
{
  @synchronized(self) {
    if (handlers == nil) {
      handlers = [NSMutableArray new];
    }
    [handlers addObject:[handler copy]];
  }
}

+ (NSNumber *)handle:(InlayerWebViewImpl *)view origin:(WKSecurityOrigin *)origin frame:(WKFrameInfo *)frame type:(WKMediaCaptureType)type
{
  NSArray<InlayerWebViewMediaCaptureHandler> *list;
  @synchronized(self) {
    list = [handlers copy];
  }
  for (InlayerWebViewMediaCaptureHandler handler in list) {
    NSNumber *decision = handler(view, origin, frame, type);
    if (decision != nil) {
      return decision;
    }
  }
  return nil;
}

@end
