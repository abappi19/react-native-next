/**
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

#import <WebKit/WebKit.h>

/**
 * App-wide registry of custom URL scheme handlers. Native code registers a handler once
 * (for example from a module's setup); every web view created afterwards gets it.
 */
@interface InlayerWebViewSchemeHandlers : NSObject

+ (void)registerHandler:(id<WKURLSchemeHandler>)handler forScheme:(NSString *)scheme;
+ (void)applyToConfiguration:(WKWebViewConfiguration *)configuration;

@end
