import 'package:flutter_test/flutter_test.dart';
import 'package:inlaid/src/route_rule.dart';

void main() {
  const origin = 'https://inlaid.localhost';
  final rules = [InlaidRoute(RegExp(r'^/settings'), InlaidTarget.native)];

  test('own paths stay in the web app, other origins leave it', () {
    expect(routeTarget('$origin/items/1', origin, []), (InlaidTarget.web, '/items/1'));
    expect(routeTarget(origin, origin, []), (InlaidTarget.web, '/'));
    expect(routeTarget('https://example.com/a', origin, []), (InlaidTarget.external, 'https://example.com/a'));
    expect(routeTarget('about:blank', origin, rules), (InlaidTarget.web, 'about:blank'));
  });

  test('the first matching rule wins', () {
    expect(routeTarget('$origin/settings/a', origin, rules), (InlaidTarget.native, '/settings/a'));
    expect(routeTarget('https://inlaid.localhost.evil.com/settings', origin, rules).$1, InlaidTarget.external);
  });
}
