import 'package:flutter_test/flutter_test.dart';
import 'package:inlayer/src/contract.dart';

void main() {
  test('warns about missing and extra handlers', () {
    final warnings = contractWarnings(
      '{"version":1,"native":["getUser","\$track"],"web":[]}',
      ['getUser', 'extra'],
    );
    expect(warnings, hasLength(2));
    expect(warnings[0], contains(r'$track'));
    expect(warnings[1], contains('extra'));
  });
}
