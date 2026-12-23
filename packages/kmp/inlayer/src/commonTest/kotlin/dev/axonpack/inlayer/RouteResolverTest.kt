package dev.axonpack.inlayer

import dev.axonpack.inlaid.Resolution
import dev.axonpack.inlaid.RouteResolver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Runs the resolver against `spec/fixtures/routes`, like every other port. */
class RouteResolverTest {
    @Test fun next() = check("next")

    @Test fun spa() = check("spa")

    @Test fun static() = check("static")

    private fun check(name: String) {
        val json = Json.parseToJsonElement(specFixtures.getValue("routes/$name.json")).jsonObject
        val files =
            json
                .getValue("files")
                .jsonArray
                .map { it.jsonPrimitive.content }
                .toSet()
        val table = decodeRouteTable(json.getValue("table").toString())
        for (case in json.getValue("cases").jsonArray.map { it.jsonObject }) {
            val path = case.getValue("path").jsonPrimitive.content
            val want =
                Resolution(
                    case.getValue("file").jsonPrimitive.content,
                    case.getValue("status").jsonPrimitive.int,
                    case["value"]?.jsonPrimitive?.content,
                )
            assertEquals(want, RouteResolver.resolve(path, table) { it in files }, "$name $path")
        }
    }
}
