import 'dart:convert';

/// Compares the handler names with the `native` list in `_inlayer/contract.json` and returns one
/// warning per missing or extra name. Debug builds print them.
List<String> contractWarnings(String contractJson, Iterable<String> handlers) {
  final contract = jsonDecode(contractJson) as Map<String, Object?>;
  final expected = (contract['native'] as List? ?? const [])
      .cast<String>()
      .toSet();
  final have = handlers.toSet();
  return [
    for (final name in expected.difference(have))
      'inlayer: no handler for "$name", which the contract lists',
    for (final name in have.difference(expected))
      'inlayer: handler "$name" isn\'t in the contract',
  ];
}
