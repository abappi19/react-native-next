import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:inlayer/src/bundle.dart';

void main() {
  late Directory tmp;
  setUp(() => tmp = Directory.systemTemp.createTempSync('inlayer'));
  tearDown(() => tmp.deleteSync(recursive: true));

  void write(String path, [String body = '']) => File('${tmp.path}/$path')
    ..createSync(recursive: true)
    ..writeAsStringSync(body);

  test('copies the export, swaps .inlayer.html, and lists every folder', () {
    write('out/_inlayer/routes.json', '{}');
    write('out/index.html', 'web');
    write('out/index.inlayer.html', 'app');
    write('out/items/__inlayer__.html');
    write(
      'app/pubspec.yaml',
      'name: app\n\nflutter:\n  uses-material-design: true\n',
    );
    write('app/inlayer-www/stale.html');

    final dirs = bundle(
      Directory('${tmp.path}/out'),
      Directory('${tmp.path}/app'),
    );

    expect(dirs, [
      'inlayer-www/',
      'inlayer-www/_inlayer/',
      'inlayer-www/items/',
    ]);
    expect(
      File('${tmp.path}/app/inlayer-www/index.html').readAsStringSync(),
      'app',
    );
    expect(
      File('${tmp.path}/app/inlayer-www/index.inlayer.html').existsSync(),
      isFalse,
    );
    expect(
      File('${tmp.path}/app/inlayer-www/stale.html').existsSync(),
      isFalse,
    );
    final pubspec = File('${tmp.path}/app/pubspec.yaml').readAsStringSync();
    expect(pubspec, contains('flutter:\n  assets:\n    # inlayer-www'));
    expect(pubspec, contains('    - inlayer-www/items/\n'));
  });

  test('fails without a route table', () {
    write('out/index.html');
    expect(
      () => bundle(Directory('${tmp.path}/out'), tmp),
      throwsA(isA<BundleException>()),
    );
  });

  test('replaces its own lines and keeps the rest', () {
    const before = 'flutter:\n  assets:\n    - images/\n';
    final once = writeAssets(before, ['inlayer-www/', 'inlayer-www/a/']);
    final twice = writeAssets(once, ['inlayer-www/']);
    expect(twice, contains('    - images/'));
    expect(twice, isNot(contains('inlayer-www/a/')));
    expect(
      writeAssets('name: x\n', ['inlayer-www/']),
      endsWith(
        'flutter:\n  assets:\n    # inlayer-www: written by `dart run inlayer:bundle`, do not edit\n    - inlayer-www/\n    # inlayer-www end\n',
      ),
    );
  });
}
