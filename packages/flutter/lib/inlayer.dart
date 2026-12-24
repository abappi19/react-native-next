/// Runs a web app's static build inside a Flutter app, with a two-way bridge to Dart.
library;

export 'src/inlayer_view.dart'
    show InlayerController, InlayerMediaPolicy, InlayerView, bundleOrigin;
export 'src/route_rule.dart' show InlayerRoute, InlayerTarget;
export 'src/rpc.dart'
    show InlayerBridgeCall, InlayerBridgeError, InlayerHandler, InlayerWebError;
