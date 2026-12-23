#import "RNNWebViewModule.h"

#import "RNNWebViewDecisionManager.h"

#import <React/RCTFabricComponentsPlugins.h>

@implementation RNNWebViewModule

RCT_EXPORT_MODULE(RNNWebViewModule)

RCT_EXPORT_METHOD(isFileUploadSupported:(RCTPromiseResolveBlock)resolve reject:(RCTPromiseRejectBlock)reject) {
    if (resolve) {
        resolve(@(YES));
    }
}

RCT_EXPORT_METHOD(shouldStartLoadWithLockIdentifier:(BOOL)shouldStart lockIdentifier:(double)lockIdentifier)
{
    [[RNNWebViewDecisionManager getInstance] setResult:shouldStart forLockIdentifier:(int)lockIdentifier];
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:(const facebook::react::ObjCTurboModule::InitParams &)params {
  return std::make_shared<facebook::react::NativeRNNWebViewModuleSpecJSI>(params);
}

Class RNNWebViewModuleCls(void) {
  return RNNWebViewModule.class;
}

@end
