import 'package:flutter_test/flutter_test.dart';
import 'package:inlayer/src/route_rule.dart';

void main() {
  const origin = 'https://inlayer.localhost';
  final rules = [InlayerRoute(RegExp(r'^/settings'), InlayerTarget.native)];

  test('own paths stay in the web app, other origins leave it', () {
    expect(routeTarget('$origin/items/1', origin, []), (
      InlayerTarget.web,
      '/items/1',
    ));
    expect(routeTarget(origin, origin, []), (InlayerTarget.web, '/'));
    expect(routeTarget('https://example.com/a', origin, []), (
      InlayerTarget.external,
      'https://example.com/a',
    ));
    expect(routeTarget('about:blank', origin, rules), (
      InlayerTarget.web,
      'about:blank',
    ));
  });

  test('the first matching rule wins', () {
    expect(routeTarget('$origin/settings/a', origin, rules), (
      InlayerTarget.native,
      '/settings/a',
    ));
    expect(
      routeTarget(
        'https://inlayer.localhost.evil.com/settings',
        origin,
        rules,
      ).$1,
      InlayerTarget.external,
    );
  });
}
