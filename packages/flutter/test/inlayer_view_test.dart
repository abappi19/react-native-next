import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:inlayer/inlayer.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  testWidgets('passes the media policy to the Android view, and changes to it', (tester) async {
    debugDefaultTargetPlatformOverride = TargetPlatform.android;
    final calls = <MethodCall>[];
    // Stands in for the engine, so the view gets created and opens its channel.
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
      SystemChannels.platform_views,
      (call) async => call.method == 'create' ? 0 : null,
    );
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
      const MethodChannel('inlayer/view_0'),
      (call) async => calls.add(call),
    );

    Widget view(InlayerMediaPolicy? media) => Directionality(
      textDirection: TextDirection.ltr,
      child: media == null ? const InlayerView() : InlayerView(media: media),
    );
    await tester.pumpWidget(view(null));
    await tester.pump();
    final android = tester.widget<AndroidView>(find.byType(AndroidView));
    expect(android.creationParams, {'origin': 'https://inlayer.localhost', 'media': 'prompt'});

    await tester.pumpWidget(view(InlayerMediaPolicy.deny));
    expect(calls.where((c) => c.method == 'media').map((c) => c.arguments), ['deny']);
    debugDefaultTargetPlatformOverride = null;
  });
}
