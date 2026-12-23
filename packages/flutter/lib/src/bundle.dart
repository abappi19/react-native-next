import 'dart:io';

/// The folder every platform bundles the export in (`spec/ROUTES.md`).
const webDir = 'inlayer-www';

const _start =
    '    # inlayer-www: written by `dart run inlayer:bundle`, do not edit';
const _end = '    # inlayer-www end';

class BundleException implements Exception {
  const BundleException(this.message);
  final String message;
}

/// Copies [export] into `inlayer-www/` under [app] and rewrites the `inlayer-www` lines of the app's
/// pubspec.yaml `assets:`. `x.inlayer.html` replaces `x.html` and doesn't ship (`spec/WEB-BUILD.md`).
/// Returns the asset folders listed.
List<String> bundle(Directory export, Directory app) {
  if (!File('${export.path}/_inlayer/routes.json').existsSync()) {
    throw BundleException(
      '${export.path}/_inlayer/routes.json is missing. Run `inlayer build` first.',
    );
  }
  final pubspec = File('${app.path}/pubspec.yaml');
  if (!pubspec.existsSync()) {
    throw BundleException('No pubspec.yaml in ${app.path}');
  }

  final target = Directory('${app.path}/$webDir');
  if (target.existsSync()) target.deleteSync(recursive: true);
  final dirs = <String>{};
  for (final file in export.listSync(recursive: true).whereType<File>()) {
    var path = file.path
        .substring(export.path.length + 1)
        .replaceAll(r'\', '/');
    if (path.endsWith('.html') &&
        File(file.path.replaceFirst(RegExp(r'\.html$'), '.inlayer.html'))
            .existsSync()) {
      continue;
    }
    path = path.replaceFirst(RegExp(r'\.inlayer\.html$'), '.html');
    File('${target.path}/$path')
      ..createSync(recursive: true)
      ..writeAsBytesSync(file.readAsBytesSync());
    final slash = path.lastIndexOf('/');
    dirs.add('$webDir/${slash < 0 ? '' : '${path.substring(0, slash)}/'}');
  }
  final listed = dirs.toList()..sort();
  pubspec.writeAsStringSync(writeAssets(pubspec.readAsStringSync(), listed));
  return listed;
}

/// Puts [dirs] between the inlayer markers under `flutter: assets:`, adding the markers (and
/// `flutter:` and `assets:`) when they're missing.
String writeAssets(String pubspec, List<String> dirs) {
  final block = [_start, for (final dir in dirs) '    - $dir', _end].join('\n');
  final marked = RegExp(
    '${RegExp.escape(_start)}[\\s\\S]*?${RegExp.escape(_end)}',
  );
  if (marked.hasMatch(pubspec)) return pubspec.replaceFirst(marked, block);
  final assets = RegExp(
    r'^  assets:[ \t]*$',
    multiLine: true,
  ).firstMatch(pubspec);
  if (assets != null) {
    return pubspec.replaceRange(assets.end, assets.end, '\n$block');
  }
  final flutter = RegExp(
    r'^flutter:[ \t]*$',
    multiLine: true,
  ).firstMatch(pubspec);
  if (flutter != null) {
    return pubspec.replaceRange(
      flutter.end,
      flutter.end,
      '\n  assets:\n$block',
    );
  }
  return '${pubspec.trimRight()}\n\nflutter:\n  assets:\n$block\n';
}
