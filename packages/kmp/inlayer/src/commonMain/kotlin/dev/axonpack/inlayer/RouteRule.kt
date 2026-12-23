package dev.axonpack.inlayer

/** Where a navigation goes: stay in the web app, open a native screen, or leave the app. */
public enum class RouteTarget { Web, Native, External }

/** Checked in order; the first rule whose [match] finds the path (or the full URL, off the app origin) decides. */
public class RouteRule(
    public val match: Regex,
    public val target: RouteTarget,
)

/** The first matching rule's target, else [RouteTarget.Web] on the app [origin], else [RouteTarget.External]. */
internal fun routeTarget(
    url: String,
    origin: String,
    rules: List<RouteRule>,
): Pair<RouteTarget, String> {
    if (url.startsWith("about:") || url.startsWith("data:") || url.startsWith("blob:")) return RouteTarget.Web to url
    val own = url == origin || url.startsWith("$origin/")
    val path = if (own) url.removePrefix(origin).ifEmpty { "/" } else url
    val rule = rules.firstOrNull { it.match.containsMatchIn(path) }
    return (rule?.target ?: if (own) RouteTarget.Web else RouteTarget.External) to path
}
