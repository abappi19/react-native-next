/// Where a navigation goes: stay in the web app, open a native screen, or leave the app.
enum InlaidTarget { web, native, external }

/// Checked in order; the first rule whose [match] fits the path (or the full URL, off the app
/// origin) decides.
class InlaidRoute {
  const InlaidRoute(this.match, this.target);

  final RegExp match;
  final InlaidTarget target;
}

/// Decides where [url] goes: the first matching rule, else `web` on [origin], else `external`.
/// Returns the target and the path (the full URL when it's off [origin]).
(InlaidTarget, String) routeTarget(String url, String origin, List<InlaidRoute> rules) {
  if (RegExp(r'^(about|data|blob):').hasMatch(url)) return (InlaidTarget.web, url);
  final own = url == origin || url.startsWith('$origin/');
  final path = own ? (url.length > origin.length ? url.substring(origin.length) : '/') : url;
  for (final rule in rules) {
    if (rule.match.hasMatch(path)) return (rule.target, path);
  }
  return (own ? InlaidTarget.web : InlaidTarget.external, path);
}
