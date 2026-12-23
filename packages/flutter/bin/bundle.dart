// `dart run inlaid:bundle <export dir>`, run in the Flutter app's folder: copies the web export into
// `inlaid-www/` and lists its folders in pubspec.yaml, since Flutter assets don't include subfolders.
import 'dart:io';

import 'package:inlaid/src/bundle.dart';

void main(List<String> args) {
  if (args.length != 1) {
    stderr.writeln('Usage: dart run inlaid:bundle <export dir>');
    exit(64);
  }
  try {
    final dirs = bundle(Directory(args.single), Directory.current);
    stdout.writeln('Copied ${args.single} into $webDir/ (${dirs.length} folders listed in pubspec.yaml)');
  } on BundleException catch (error) {
    stderr.writeln(error.message);
    exit(1);
  }
}
