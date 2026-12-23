package dev.axonpack.inlayer

import org.json.JSONObject

/** Reads `_inlayer/routes.json`. Kept apart from the resolver so the resolver stays plain Kotlin. */
fun parseRouteTable(text: String): RouteTable {
  val json = JSONObject(text)
  val routes = json.getJSONArray("routes")
  return RouteTable(
    json.getString("placeholder"),
    json.getString("csp"),
    (0 until routes.length()).map { i ->
      val route = routes.getJSONObject(i)
      RouteTable.Route(
        Regex(route.getString("regex")),
        route.getString("file"),
        route.optString("emptyFile").ifEmpty { null },
        route.getBoolean("substitute"),
      )
    },
    json.optString("fallback").ifEmpty { null },
  )
}
