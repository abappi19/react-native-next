import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:inlaid/src/bundle.dart';

void main() {
  late Directory tmp;
  setUp(() => tmp = Directory.systemTemp.createTempSync('inlaid'));
  tearDown(() => tmp.deleteSync(recursive: true));

  void write(String path, [String body = '']) => File('${tmp.path}/$path')
    ..createSync(recursive: true)
    ..writeAsStringSync(body);

  test('copies the export, swaps .inlaid.html, and lists every folder', () {
    write('out/_inlaid/routes.json', '{}');
    write('out/index.html', 'web');
    write('out/index.inlaid.html', 'app');
    write('out/items/__inlaid__.html');
    write('app/pubspec.yaml', 'name: app\n\nflutter:\n  uses-material-design: true\n');
    write('app/inlaid-www/stale.html');

    final dirs = bundle(Directory('${tmp.path}/out'), Directory('${tmp.path}/app'));

    expect(dirs, ['inlaid-www/', 'inlaid-www/_inlaid/', 'inlaid-www/items/']);
    expect(File('${tmp.path}/app/inlaid-www/index.html').readAsStringSync(), 'app');
    expect(File('${tmp.path}/app/inlaid-www/index.inlaid.html').existsSync(), isFalse);
    expect(File('${tmp.path}/app/inlaid-www/stale.html').existsSync(), isFalse);
    final pubspec = File('${tmp.path}/app/pubspec.yaml').readAsStringSync();
    expect(pubspec, contains('flutter:\n  assets:\n    # inlaid-www'));
    expect(pubspec, contains('    - inlaid-www/items/\n'));
  });

  test('fails without a route table', () {
    write('out/index.html');
    expect(() => bundle(Directory('${tmp.path}/out'), tmp), throwsA(isA<BundleException>()));
  });

  test('replaces its own lines and keeps the rest', () {
    const before = 'flutter:\n  assets:\n    - images/\n';
    final once = writeAssets(before, ['inlaid-www/', 'inlaid-www/a/']);
    final twice = writeAssets(once, ['inlaid-www/']);
    expect(twice, contains('    - images/'));
    expect(twice, isNot(contains('inlaid-www/a/')));
    expect(writeAssets('name: x\n', ['inlaid-www/']), endsWith('flutter:\n  assets:\n    # inlaid-www: written by `dart run inlaid:bundle`, do not edit\n    - inlaid-www/\n    # inlaid-www end\n'));
  });
}
