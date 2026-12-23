/**
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

#import "InlayerWebViewSchemeHandlers.h"

static NSMutableDictionary<NSString *, id<WKURLSchemeHandler>> *handlers;

@implementation InlayerWebViewSchemeHandlers

+ (void)registerHandler:(id<WKURLSchemeHandler>)handler forScheme:(NSString *)scheme
{
  @synchronized(self) {
    if (handlers == nil) {
      handlers = [NSMutableDictionary new];
    }
    handlers[scheme] = handler;
  }
}

+ (void)applyToConfiguration:(WKWebViewConfiguration *)configuration
{
  @synchronized(self) {
    [handlers enumerateKeysAndObjectsUsingBlock:^(NSString *scheme, id<WKURLSchemeHandler> handler, BOOL *stop) {
      [configuration setURLSchemeHandler:handler forURLScheme:scheme];
    }];
  }
}

@end
