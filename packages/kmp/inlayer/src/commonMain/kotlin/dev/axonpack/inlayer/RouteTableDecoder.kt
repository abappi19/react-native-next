package dev.axonpack.inlayer

import dev.axonpack.inlaid.RouteTable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reads `_inlayer/routes.json` (`spec/ROUTES.md`) on every target. */
internal fun decodeRouteTable(text: String): RouteTable {
    val json = Json.parseToJsonElement(text).jsonObject
    return RouteTable(
        json.getValue("placeholder").jsonPrimitive.content,
        json.getValue("csp").jsonPrimitive.content,
        json.getValue("routes").jsonArray.map {
            val route = it.jsonObject
            RouteTable.Route(
                Regex(route.getValue("regex").jsonPrimitive.content),
                route.getValue("file").jsonPrimitive.content,
                (route["emptyFile"] as? JsonPrimitive)?.content,
                route.getValue("substitute").jsonPrimitive.boolean,
            )
        },
        (json["fallback"] as? JsonPrimitive)?.content,
    )
}
