package dev.axonpack.inlayer

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Runs the receiver against `spec/fixtures/rpc.json`. */
class BridgeReceiveTest {
    @Test
    fun fixtures() =
        runTest {
            val fixture = Json.parseToJsonElement(specFixtures.getValue("rpc.json")).jsonObject
            for (case in fixture.getValue("cases").jsonArray.map { it.jsonObject }) {
                val calls = mutableListOf<JsonElement>()
                val bridge = Bridge().apply { origin = fixture.getValue("origin").jsonPrimitive.content }
                bridge.handleJson("echo") {
                    calls.add(call("echo", it))
                    it.getOrNull(0)
                }
                bridge.handleJson("fail") {
                    calls.add(call("fail", it))
                    error("boom")
                }
                bridge.handleJson("\$log") {
                    calls.add(call("\$log", it))
                    null
                }

                val from = case.getValue("from").jsonObject
                val reply =
                    bridge.receive(
                        case.getValue("message").jsonPrimitive.content,
                        from.getValue("origin").jsonPrimitive.content,
                        from.getValue("mainFrame").jsonPrimitive.boolean,
                    )
                val name = case.getValue("name").jsonPrimitive.content
                assertEquals(
                    comparable(case.getValue("reply")),
                    comparable(reply?.let(Json::parseToJsonElement) ?: JsonNull),
                    name,
                )
                assertEquals(case.getValue("calls").jsonArray.toList(), calls, name)
            }
        }

    private fun call(
        method: String,
        args: JsonArray,
    ) = JsonArray(listOf(JsonPrimitive(method), args))

    // Errors compare by code, except HANDLER_FAILED, which compares the message too.
    private fun comparable(reply: JsonElement): JsonElement {
        val obj = reply as? JsonObject ?: return reply
        val error = obj["error"]?.jsonObject ?: return obj
        val code = error.getValue("code")
        val kept = if (code.jsonPrimitive.content == "HANDLER_FAILED") error else JsonObject(mapOf("code" to code))
        return JsonObject(obj + ("error" to kept))
    }
}
