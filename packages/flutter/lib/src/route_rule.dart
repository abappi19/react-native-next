/// Where a navigation goes: stay in the web app, open a native screen, or leave the app.
enum InlayerTarget { web, native, external }

/// Checked in order; the first rule whose [match] fits the path (or the full URL, off the app
/// origin) decides.
class InlayerRoute {
  const InlayerRoute(this.match, this.target);

  final RegExp match;
  final InlayerTarget target;
}

/// Decides where [url] goes: the first matching rule, else `web` on [origin], else `external`.
/// Returns the target and the path (the full URL when it's off [origin]).
(InlayerTarget, String) routeTarget(
  String url,
  String origin,
  List<InlayerRoute> rules,
) {
  if (RegExp(r'^(about|data|blob):').hasMatch(url)) {
    return (InlayerTarget.web, url);
  }
  final own = url == origin || url.startsWith('$origin/');
  final path = own
      ? (url.length > origin.length ? url.substring(origin.length) : '/')
      : url;
  for (final rule in rules) {
    if (rule.match.hasMatch(path)) return (rule.target, path);
  }
  return (own ? InlayerTarget.web : InlayerTarget.external, path);
}
