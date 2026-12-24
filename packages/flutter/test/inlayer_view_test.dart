import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:inlayer/inlayer.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  for (final (platform, origin) in [
    (TargetPlatform.android, 'https://inlayer.localhost'),
    (TargetPlatform.iOS, 'inlayer://localhost'),
  ]) {
    testWidgets(
      'passes the media policy to the ${platform.name} view, and changes to it',
      (tester) async {
        debugDefaultTargetPlatformOverride = platform;
        final calls = <MethodCall>[];
        final messenger = tester.binding.defaultBinaryMessenger;
        // Stands in for the engine, so the view gets created and opens its channel.
        messenger.setMockMethodCallHandler(SystemChannels.platform_views, (
          call,
        ) async {
          if (call.method != 'create') return null;
          final id = (call.arguments as Map)['id'];
          messenger.setMockMethodCallHandler(
            MethodChannel('inlayer/view_$id'),
            (call) async => calls.add(call),
          );
          return id;
        });

        Widget view(InlayerMediaPolicy? media) => Directionality(
          textDirection: TextDirection.ltr,
          child: media == null
              ? const InlayerView()
              : InlayerView(media: media),
        );
        await tester.pumpWidget(view(null));
        await tester.pump();
        final params = platform == TargetPlatform.iOS
            ? tester.widget<UiKitView>(find.byType(UiKitView)).creationParams
            : tester
                  .widget<AndroidView>(find.byType(AndroidView))
                  .creationParams;
        expect(params, {'origin': origin, 'media': 'prompt'});

        await tester.pumpWidget(view(InlayerMediaPolicy.deny));
        expect(
          calls.where((c) => c.method == 'media').map((c) => c.arguments),
          ['deny'],
        );
        debugDefaultTargetPlatformOverride = null;
      },
    );
  }
}
