#import "InlayerWebViewModule.h"

#import "InlayerWebViewDecisionManager.h"

#import <React/RCTFabricComponentsPlugins.h>

@implementation InlayerWebViewModule

RCT_EXPORT_MODULE(InlayerWebViewModule)

RCT_EXPORT_METHOD(isFileUploadSupported:(RCTPromiseResolveBlock)resolve reject:(RCTPromiseRejectBlock)reject) {
    if (resolve) {
        resolve(@(YES));
    }
}

RCT_EXPORT_METHOD(shouldStartLoadWithLockIdentifier:(BOOL)shouldStart lockIdentifier:(double)lockIdentifier)
{
    [[InlayerWebViewDecisionManager getInstance] setResult:shouldStart forLockIdentifier:(int)lockIdentifier];
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:(const facebook::react::ObjCTurboModule::InitParams &)params {
  return std::make_shared<facebook::react::NativeInlayerWebViewModuleSpecJSI>(params);
}

Class InlayerWebViewModuleCls(void) {
  return InlayerWebViewModule.class;
}

@end
