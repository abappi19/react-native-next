import 'dart:async';
import 'dart:io';

import 'package:flutter/widgets.dart';
import 'package:inlayer/inlayer.dart';

void main() => runApp(
  WidgetsApp(
    color: const Color(0xFFFFFFFF),
    // A route, so Android's back button reaches InlayerView's PopScope.
    onGenerateRoute: (_) =>
        PageRouteBuilder<void>(pageBuilder: (_, _, _) => const ExampleScreen()),
  ),
);

/// Shows example/web from `inlayer-www` and implements the native side of example/web/bridge.ts.
class ExampleScreen extends StatefulWidget {
  const ExampleScreen({super.key});

  @override
  State<ExampleScreen> createState() => _ExampleScreenState();
}

class _ExampleScreenState extends State<ExampleScreen> {
  final _controller = InlayerController();
  var _status = '';
  String? _question;
  Completer<bool>? _answer;
  String? _nativeRoute;
  var _path = '/';
  var _media = InlayerMediaPolicy.prompt;

  late final _handlers = <String, InlayerHandler>{
    'getPlatform': (_) => Platform.operatingSystem,
    'confirm': (args) {
      setState(() => _question = args.first as String);
      return (_answer = Completer<bool>()).future;
    },
    r'$track': (args) => setState(() => _status = 'Tracked: ${args.first}'),
  };

  void _reply(bool yes) {
    _answer?.complete(yes);
    setState(() => _question = null);
  }

  @override
  Widget build(BuildContext context) => ColoredBox(
    color: const Color(0xFFFFFFFF),
    child: SafeArea(
      child: Stack(
        children: [
          Column(
            children: [
              Row(
                children: [
                  _Button('Back', _controller.goBack),
                  _Button('Cart', () async {
                    final count = await _controller.call('cartCount');
                    setState(() => _status = 'Cart: $count');
                  }),
                  _Button('Banner', () {
                    _controller.call(r'$showBanner', ['Hello from Dart']);
                    setState(() => _status = 'Banner sent');
                  }),
                  // A new path moves the running page, as a deep link would.
                  _Button(
                    'Link',
                    () => setState(() => _path = '/docs/deep/link'),
                  ),
                ],
              ),
              Row(
                children: [
                  // Cycles the camera policy: prompt, grant, deny.
                  _Button(
                    'Media: ${_media.name}',
                    () => setState(
                      () => _media =
                          InlayerMediaPolicy.values[(_media.index + 1) %
                              InlayerMediaPolicy.values.length],
                    ),
                  ),
                  Expanded(child: Text(_status, style: _text)),
                ],
              ),
              Expanded(
                child: InlayerView(
                  path: _path,
                  media: _media,
                  controller: _controller,
                  handlers: _handlers,
                  routes: [
                    InlayerRoute(
                      RegExp(r'^/native-only/'),
                      InlayerTarget.native,
                    ),
                  ],
                  onNativeRoute: (path) => setState(() => _nativeRoute = path),
                ),
              ),
            ],
          ),
          if (_question case final question?)
            _Sheet(question, [
              _Button('Yes', () => _reply(true)),
              _Button('No', () => _reply(false)),
            ]),
          if (_nativeRoute case final path?)
            _Sheet('Native screen for $path', [
              _Button('Close', () => setState(() => _nativeRoute = null)),
            ]),
        ],
      ),
    ),
  );
}

const _text = TextStyle(color: Color(0xFF000000), fontSize: 16);

class _Button extends StatelessWidget {
  const _Button(this.label, this.onTap);

  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => GestureDetector(
    onTap: onTap,
    child: Padding(
      padding: const EdgeInsets.all(12),
      child: Text(label, style: _text),
    ),
  );
}

/// A full-screen panel standing in for a native dialog or screen.
class _Sheet extends StatelessWidget {
  const _Sheet(this.title, this.actions);

  final String title;
  final List<Widget> actions;

  @override
  Widget build(BuildContext context) => BlockSemantics(
    child: Semantics(
      container: true,
      explicitChildNodes: true,
      child: ColoredBox(
        color: const Color(0xFFFFFFFF),
        child: Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(title, style: _text),
              Row(mainAxisSize: MainAxisSize.min, children: actions),
            ],
          ),
        ),
      ),
    ),
  );
}
