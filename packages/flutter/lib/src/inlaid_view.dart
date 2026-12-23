import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

import 'contract.dart';
import 'route_rule.dart';
import 'rpc.dart';

/// The origin the bundled web app is served from: `inlaid://localhost` on iOS,
/// `https://inlaid.localhost` on Android.
String bundleOrigin() => Platform.isIOS ? 'inlaid://localhost' : 'https://inlaid.localhost';

/// Drives an [InlaidView] from outside: call the page, go back, reload.
class InlaidController {
  _InlaidViewState? _state;

  /// Calls [method] on the page and completes with its result. A `$` method is fire-and-forget and
  /// completes with null at once. Calls wait for the page to load, and time out after 30 seconds.
  Future<Object?> call(String method, [List<Object?> args = const []]) {
    final state = _state;
    if (state == null) {
      return Future.error(const InlaidBridgeError('UNAVAILABLE', 'No InlaidView uses this controller'));
    }
    return state._rpc.call(method, args);
  }

  /// Goes back in the web app's history.
  Future<void> goBack() async => _state?._channel?.invokeMethod<void>('goBack');

  Future<void> reload() async => _state?._channel?.invokeMethod<void>('reload');
}

/// Shows the web app bundled in `inlaid-www` (or a dev server) and connects it to native code.
class InlaidView extends StatefulWidget {
  const InlaidView({
    super.key,
    this.path = '/',
    this.handlers = const {},
    this.routes = const [],
    this.controller,
    this.onNativeRoute,
    this.onBridgeCall,
    this.onWebError,
    this.devServerUrl,
  });

  /// Path to open, for example `/items/123`. Changing it later navigates the page in place.
  final String path;

  /// Functions the page can call. Names starting with `$` are fire-and-forget.
  final Map<String, InlaidHandler> handlers;

  /// Rules for paths the web app doesn't own. Off-origin URLs default to `external`.
  final List<InlaidRoute> routes;

  final InlaidController? controller;

  /// Called for a navigation a `native` rule matched.
  final void Function(String path)? onNativeRoute;

  /// Called after each call from the page, for logs and metrics.
  final void Function(InlaidBridgeCall call)? onBridgeCall;

  /// Called with errors the page didn't catch.
  final void Function(InlaidWebError error)? onWebError;

  /// In debug builds, load this dev server (for example `http://10.0.2.2:3000`) instead of the
  /// bundle. Ignored in release builds.
  final String? devServerUrl;

  @override
  State<InlaidView> createState() => _InlaidViewState();
}

class _InlaidViewState extends State<InlaidView> {
  late final String _origin = kDebugMode && widget.devServerUrl != null
      ? Uri.parse(widget.devServerUrl!).origin
      : bundleOrigin();
  late final InlaidRpc _rpc = InlaidRpc(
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
      json = await rootBundle.loadString('inlaid-www/_inlaid/contract.json');
    } catch (_) {
      return; // The app has no contract.
    }
    contractWarnings(json, widget.handlers.keys).forEach(debugPrint);
  }

  @override
  void didUpdateWidget(InlaidView old) {
    super.didUpdateWidget(old);
    if (old.controller != widget.controller) {
      old.controller?._state = null;
      widget.controller?._state = this;
    }
    _rpc
      ..handlers = widget.handlers
      ..onCall = widget.onBridgeCall
      ..onWebError = widget.onWebError;
    if (old.path != widget.path) _rpc.call(r'$inlaid:navigate', [widget.path]);
  }

  @override
  void dispose() {
    if (widget.controller?._state == this) widget.controller?._state = null;
    _channel?.setMethodCallHandler(null);
    super.dispose();
  }

  void _created(int id) {
    _channel = MethodChannel('inlaid/view_$id')..setMethodCallHandler(_onNative);
  }

  Future<Object?> _onNative(MethodCall call) async {
    switch (call.method) {
      case 'message':
        // The native transport only passes on messages from the main frame on the app origin.
        await _rpc.receive(call.arguments as String, from: _origin, mainFrame: true);
      case 'pageStarted':
        _rpc.pageStarted();
      case 'canGoBack':
        if (mounted) setState(() => _canGoBack = call.arguments as bool);
      case 'decide':
        final (target, path) = routeTarget(call.arguments as String, _origin, widget.routes);
        if (target == InlaidTarget.native) widget.onNativeRoute?.call(path);
        return target.name;
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final params = {'url': _origin + widget.path, 'origin': _origin};
    const codec = StandardMessageCodec();
    if (Platform.isIOS) {
      // The iOS swipe-back gesture walks the web history natively.
      return UiKitView(
        viewType: 'inlaid/view',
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
        viewType: 'inlaid/view',
        creationParams: params,
        creationParamsCodec: codec,
        onPlatformViewCreated: _created,
      ),
    );
  }
}
