package dev.abappi19.reactnativenext

import org.json.JSONObject

/** Route table written by `react-native-next build` (`_rnn/routes.json`). */
data class RouteTable(val placeholder: String, val csp: String, val routes: List<Route>) {
  data class Route(val regex: Regex, val file: String, val emptyFile: String?, val substitute: Boolean)

  companion object {
    fun parse(json: JSONObject): RouteTable {
      val routes = json.getJSONArray("routes")
      return RouteTable(
        json.getString("placeholder"),
        json.getString("csp"),
        (0 until routes.length()).map { i ->
          val route = routes.getJSONObject(i)
          Route(
            Regex(route.getString("regex")),
            route.getString("file"),
            route.optString("emptyFile").ifEmpty { null },
            route.getBoolean("substitute"),
          )
        },
      )
    }
  }
}

data class Resolution(val file: String, val status: Int, val value: String? = null)

/** Kotlin port of `src/utils/resolve-route.util.ts`; both run against `fixtures/resolve-route.json`. */
object RouteResolver {
  private val pageSuffix = Regex("""^(.*?)(\.html|\.txt|/__next\.[^/]*\.txt)$""")
  private val safeValue = Regex("""^[A-Za-z0-9._~%/-]+$""")

  fun resolve(pathname: String, table: RouteTable, isFile: (String) -> Boolean): Resolution {
    var path = if (pathname.length > 1) pathname.trimEnd('/') else "/"
    if (path != "/" && isFile(path)) return Resolution(path, 200)
    if (path == "/") path = "/index"

    val suffixMatch = pageSuffix.find(path)
    val base = suffixMatch?.groupValues?.get(1) ?: path
    val suffixes = suffixMatch?.let { listOf(it.groupValues[2]) } ?: listOf(".html", "/index.html")

    suffixes.firstOrNull { isFile(base + it) }?.let { return Resolution(base + it, 200) }

    val subject = if (base == "/index") "/" else base
    for (route in table.routes) {
      val match = route.regex.find(subject) ?: continue
      val value = match.groups[1]?.value
      val file = (if (value == null) route.emptyFile else route.file) ?: continue
      val suffix = suffixes.firstOrNull { isFile(file + it) } ?: continue
      val swap = route.substitute && value != null && safeValue.matches(value)
      return Resolution(file + suffix, 200, if (swap) value else null)
    }

    return Resolution("/404.html", 404)
  }
}
