import 'dart:async';
import 'dart:convert';

/// The bridge protocol version (`spec/RPC.md`).
const protocolVersion = 1;

/// A native function the page can call. [args] are the JSON values the page passed; the result must
/// be a JSON value too.
typedef InlayerHandler = FutureOr<Object?> Function(List<Object?> args);

/// What a call to the page fails with, or what the page got from a failed call. [code] is one of
/// `UNKNOWN_METHOD`, `FORBIDDEN`, `HANDLER_FAILED`, `VERSION`, `TIMEOUT`, `UNAVAILABLE`.
class InlayerBridgeError implements Exception {
  const InlayerBridgeError(this.code, this.message);

  final String code;
  final String message;

  @override
  String toString() => 'InlayerBridgeError($code): $message';
}

/// One call from the page, reported after it ran, for logs and metrics.
class InlayerBridgeCall {
  const InlayerBridgeCall(this.method, this.time, [this.error]);

  final String method;
  final Duration time;

  /// The error code, when the call failed.
  final String? error;
}

/// An uncaught error or rejection in the page.
class InlayerWebError {
  const InlayerWebError(this.message, [this.stack]);

  final String message;
  final String? stack;
}

/// The host side of the bridge protocol: ids, `$` signals, the ready queue, timeouts and the checks
/// on every message from the page. It moves text only; the platform view carries it.
class InlayerRpc {
  InlayerRpc({
    required this.origin,
    required this.send,
    this.handlers = const {},
    this.onCall,
    this.onWebError,
    this.timeout = const Duration(seconds: 30),
  });

  /// The app origin. Messages from anywhere else are refused.
  final String origin;

  /// Sends a message text to the page.
  final void Function(String text) send;

  Map<String, InlayerHandler> handlers;
  void Function(InlayerBridgeCall call)? onCall;
  void Function(InlayerWebError error)? onWebError;
  final Duration timeout;

  bool _ready = false;
  final _queue = <(String?, String)>[];
  final _pending = <String, Completer<Object?>>{};
  var _nextId = 0;

  /// A new document started in the main frame (the native core's `onLoad`, which always comes
  /// before that document's messages): hold messages until it's ready. Calls sent to the old
  /// document run into their timeout. Never call it from a page-started callback, which Android
  /// also fires for history changes, after the page is ready.
  void pageStarted() => _ready = false;

  /// Calls [method] on the page and completes with its result.
  Future<Object?> call(String method, [List<Object?> args = const []]) {
    assert(
      !method.startsWith(r'$'),
      'Use signal() to send $method without waiting',
    );
    final id = '${++_nextId}';
    final completer = _pending[id] = Completer<Object?>();
    final timer = Timer(timeout, () {
      _queue.removeWhere((entry) => entry.$1 == id);
      _pending
          .remove(id)
          ?.completeError(
            InlayerBridgeError(
              'TIMEOUT',
              'The page didn\'t answer $method in time',
            ),
          );
    });
    _post(id, {'v': protocolVersion, 'id': id, 'method': method, 'args': args});
    return completer.future.whenComplete(timer.cancel);
  }

  /// Sends [method] to the page as a signal (`\$method`): no id, no answer, nothing to wait for.
  void signal(String method, [List<Object?> args = const []]) =>
      _post(null, {'v': protocolVersion, 'method': '\$$method', 'args': args});

  void _post(String? id, Map<String, Object?> message) {
    final text = jsonEncode(message);
    if (_ready) {
      send(text);
    } else {
      _queue.add((id, text));
    }
  }

  /// Handles one message text from the page. [from] is the sender's origin and [mainFrame] whether
  /// it came from the main frame.
  Future<void> receive(
    String text, {
    required String from,
    required bool mainFrame,
  }) async {
    final Object? message;
    try {
      message = jsonDecode(text);
    } on FormatException {
      return;
    }
    if (message is! Map<String, Object?> || message['v'] is! num) return;
    final allowed = from == origin && mainFrame;

    if (message['ready'] == true) {
      if (!allowed || message['v'] != protocolVersion) return;
      _ready = true;
      for (final (_, text) in _queue) {
        send(text);
      }
      _queue.clear();
      return;
    }

    final id = message['id'];
    final method = message['method'];
    if (method == null && id is String && message['ok'] is bool) {
      if (allowed) _settle(id, message);
      return;
    }
    final args = message['args'] ?? const <Object?>[];
    if (method is! String || args is! List<Object?>) return;
    // `$name` is a signal for the handler `name`, and never gets an answer.
    final isSignal = method.startsWith(r'$');
    final name = isSignal ? method.substring(1) : method;
    final isCall = id is String && !isSignal;

    final started = DateTime.now();
    void reply(Map<String, Object?> result) {
      final error = (result['error'] as Map?)?['code'] as String?;
      onCall?.call(
        InlayerBridgeCall(method, DateTime.now().difference(started), error),
      );
      if (isCall) send(jsonEncode({'v': protocolVersion, 'id': id, ...result}));
    }

    void fail(String code, String text) => reply({
      'ok': false,
      'error': {'code': code, 'message': text},
    });

    if (message['v'] != protocolVersion) {
      return fail(
        'VERSION',
        'Protocol ${message['v']} isn\'t supported (expected $protocolVersion)',
      );
    }
    if (!allowed) return fail('FORBIDDEN', '$from may not call native methods');
    if (name == 'inlayer:error') {
      final error = args.firstOrNull;
      if (error is Map && error['message'] is String) {
        onWebError?.call(
          InlayerWebError(
            error['message'] as String,
            error['stack'] as String?,
          ),
        );
      }
      return;
    }
    final handler = handlers[name];
    if (handler == null) {
      return fail('UNKNOWN_METHOD', 'No native method named $name');
    }
    try {
      final value = await handler(args);
      reply({'ok': true, 'value': ?value});
    } catch (error) {
      fail(
        'HANDLER_FAILED',
        error is InlayerBridgeError ? error.message : '$error',
      );
    }
  }

  void _settle(String id, Map<String, Object?> result) {
    final completer = _pending.remove(id);
    if (completer == null) return;
    if (result['ok'] == true) return completer.complete(result['value']);
    final error = result['error'] as Map?;
    completer.completeError(
      InlayerBridgeError(
        error?['code'] as String? ?? 'HANDLER_FAILED',
        error?['message'] as String? ?? '',
      ),
    );
  }
}
