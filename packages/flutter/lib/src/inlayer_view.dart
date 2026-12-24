import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

import 'contract.dart';
import 'route_rule.dart';
import 'rpc.dart';

/// The origin the bundled web app is served from: `inlayer://localhost` on iOS,
/// `https://inlayer.localhost` on Android.
String bundleOrigin() => defaultTargetPlatform == TargetPlatform.iOS
    ? 'inlayer://localhost'
    : 'https://inlayer.localhost';

/// What a page may do with the camera and microphone on Android (`getUserMedia`). Only the app's
/// origin is ever granted, and only camera and microphone.
enum InlayerMediaPolicy {
  /// Every request is refused.
  deny,

  /// Granted, and the system asks for a permission the app doesn't hold yet: on Android missing
  /// `CAMERA` or `RECORD_AUDIO` permissions are requested, on iOS the system dialog shows.
  prompt,

  /// Granted when the app already holds the permission, with no prompt.
  grant,
}

/// Drives an [InlayerView] from outside: call the page, go back, reload.
class InlayerController {
  _InlayerViewState? _state;

  /// Calls [method] on the page and completes with its result. Calls wait for the page to load, and
  /// time out after 30 seconds.
  Future<Object?> call(String method, [List<Object?> args = const []]) {
    final state = _state;
    if (state == null) {
      return Future.error(
        const InlayerBridgeError(
          'UNAVAILABLE',
          'No InlayerView uses this controller',
        ),
      );
    }
    return state._rpc.call(method, args);
  }

  /// Sends [method] to the page without waiting (a `$` signal): its result and errors are dropped.
  /// Like calls, it waits for the page to load. Does nothing when no [InlayerView] uses this controller.
  void send(String method, [List<Object?> args = const []]) =>
      _state?._rpc.signal(method, args);

  /// Goes back in the web app's history.
  Future<void> goBack() async => _state?._channel?.invokeMethod<void>('goBack');

  Future<void> reload() async => _state?._channel?.invokeMethod<void>('reload');
}

/// Shows the web app bundled in `inlayer-www` (or a dev server) and connects it to native code.
class InlayerView extends StatefulWidget {
  const InlayerView({
    super.key,
    this.path = '/',
    this.handlers = const {},
    this.routes = const [],
    this.controller,
    this.onNativeRoute,
    this.onBridgeCall,
    this.onWebError,
    this.devServerUrl,
    this.media = InlayerMediaPolicy.prompt,
  });

  /// Path to open, for example `/items/123`. Changing it later navigates the page in place.
  final String path;

  /// Functions the page can call, by plain name. The page can also send any of them as a `$` signal
  /// (`$track` runs `track`), which drops the result.
  final Map<String, InlayerHandler> handlers;

  /// Rules for paths the web app doesn't own. Off-origin URLs default to `external`.
  final List<InlayerRoute> routes;

  final InlayerController? controller;

  /// Called for a navigation a `native` rule matched.
  final void Function(String path)? onNativeRoute;

  /// Called after each call from the page, for logs and metrics.
  final void Function(InlayerBridgeCall call)? onBridgeCall;

  /// Called with errors the page didn't catch.
  final void Function(InlayerWebError error)? onWebError;

  /// In debug builds, load this dev server (for example `http://10.0.2.2:3000`) instead of the
  /// bundle. Ignored in release builds.
  final String? devServerUrl;

  /// What the page may do with the camera and microphone.
  final InlayerMediaPolicy media;

  @override
  State<InlayerView> createState() => _InlayerViewState();
}

class _InlayerViewState extends State<InlayerView> {
  late final String _origin = kDebugMode && widget.devServerUrl != null
      ? Uri.parse(widget.devServerUrl!).origin
      : bundleOrigin();
  late final InlayerRpc _rpc = InlayerRpc(
    origin: _origin,
    send: (text) => _channel?.invokeMethod<void>('send', text),
    handlers: widget.handlers,
    onCall: widget.onBridgeCall,
    onWebError: widget.onWebError,
  );
  MethodChannel? _channel;
  var _canGoBack = false;

  @override
  void initState() {
    super.initState();
    widget.controller?._state = this;
    if (kDebugMode) _checkContract();
  }

  Future<void> _checkContract() async {
    final String json;
    try {
      json = await rootBundle.loadString('inlayer-www/_inlayer/contract.json');
    } catch (_) {
      return; // The app has no contract.
    }
    contractWarnings(json, widget.handlers.keys).forEach(debugPrint);
  }

  @override
  void didUpdateWidget(InlayerView old) {
    super.didUpdateWidget(old);
    if (old.controller != widget.controller) {
      old.controller?._state = null;
      widget.controller?._state = this;
    }
    _rpc
      ..handlers = widget.handlers
      ..onCall = widget.onBridgeCall
      ..onWebError = widget.onWebError;
    if (old.path != widget.path) _rpc.signal('inlayer:navigate', [widget.path]);
    if (old.media != widget.media) {
      _channel?.invokeMethod<void>('media', widget.media.name);
    }
  }

  @override
  void dispose() {
    if (widget.controller?._state == this) widget.controller?._state = null;
    _channel?.setMethodCallHandler(null);
    super.dispose();
  }

  void _created(int id) {
    // The page loads once Dart listens, so the first navigation's checks reach it.
    _channel = MethodChannel('inlayer/view_$id')
      ..setMethodCallHandler(_onNative)
      ..invokeMethod<void>('load', _origin + widget.path);
  }

  Future<Object?> _onNative(MethodCall call) async {
    switch (call.method) {
      case 'message':
        final message = call.arguments as Map;
        await _rpc.receive(
          message['text'] as String,
          from: message['origin'] as String,
          mainFrame: message['mainFrame'] as bool,
        );
      case 'pageStarted':
        _rpc.pageStarted();
      case 'canGoBack':
        if (mounted) setState(() => _canGoBack = call.arguments as bool);
      case 'decide':
        final (target, path) = routeTarget(
          call.arguments as String,
          _origin,
          widget.routes,
        );
        if (target == InlayerTarget.native) widget.onNativeRoute?.call(path);
        return target.name;
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final params = {'origin': _origin, 'media': widget.media.name};
    const codec = StandardMessageCodec();
    if (defaultTargetPlatform == TargetPlatform.iOS) {
      // The iOS swipe-back gesture walks the web history natively.
      return UiKitView(
        viewType: 'inlayer/view',
        creationParams: params,
        creationParamsCodec: codec,
        onPlatformViewCreated: _created,
      );
    }
    return PopScope(
      canPop: !_canGoBack,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) _channel?.invokeMethod<void>('goBack');
      },
      child: AndroidView(
        viewType: 'inlayer/view',
        creationParams: params,
        creationParamsCodec: codec,
        onPlatformViewCreated: _created,
      ),
    );
  }
}
