package dev.axonpack.inlayer

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

/** The host calling the page: the ready queue, results, errors, timeouts and reloads. */
class BridgeCallTest {
    private val origin = "https://inlayer.localhost"
    private val sent = mutableListOf<String>()
    private val bridge =
        Bridge(timeout = 5.seconds).also {
            it.origin = origin
            it.transport = { text -> sent += text }
        }

    private suspend fun page(text: String) = bridge.receive(text, origin, mainFrame = true)

    @Test
    fun queuesUntilReadyThenGetsTheValue() =
        runTest {
            bridge.send("showBanner", "hi")
            val count = async { bridge.call<Int>("cartCount") }
            runCurrent()
            assertEquals(emptyList(), sent)

            page("""{"v":1,"ready":true}""")
            assertEquals(
                listOf(
                    """{"v":1,"method":"${'$'}showBanner","args":["hi"]}""",
                    """{"v":1,"id":"1","method":"cartCount","args":[]}""",
                ),
                sent,
            )
            page("""{"v":1,"id":"1","ok":true,"value":3}""")
            assertEquals(3, count.await())
        }

    @Test
    fun errorReplyThrows() =
        runTest {
            page("""{"v":1,"ready":true}""")
            val call = async { runCatching { bridge.call<String, Unit>("save", "x") } }
            runCurrent()
            page("""{"v":1,"id":"1","ok":false,"error":{"code":"HANDLER_FAILED","message":"nope"}}""")
            val error = call.await().exceptionOrNull() as BridgeException
            assertEquals("HANDLER_FAILED" to "nope", error.code to error.message)
        }

    @Test
    fun timesOut() =
        runTest {
            val error = assertFailsWith<BridgeException> { bridge.call<Unit>("never") }
            assertEquals("TIMEOUT", error.code)
        }

    @Test
    fun reloadFailsSentCalls() =
        runTest {
            page("""{"v":1,"ready":true}""")
            val call = async { runCatching { bridge.call<Unit>("slow") } }
            runCurrent()
            page("__inlayer:load")
            assertEquals("TIMEOUT", (call.await().exceptionOrNull() as BridgeException).code)
            // Back in queue mode until the new document is ready.
            bridge.send("ping")
            assertEquals(1, sent.size)
        }

    @Test
    fun loadMarkerFromAnotherFrameIsIgnored() =
        runTest {
            page("""{"v":1,"ready":true}""")
            bridge.receive("__inlayer:load", origin, mainFrame = false)
            bridge.receive("__inlayer:load", "https://example.com", mainFrame = true)
            bridge.send("ping")
            assertEquals(1, sent.size)
        }

    @Test
    fun typedHandler() =
        runTest {
            bridge.handle("add") { arg<Int>(0) + arg<Int>(1) }
            assertEquals(
                """{"v":1,"id":"1","ok":true,"value":5}""",
                page("""{"v":1,"id":"1","method":"add","args":[2,3]}"""),
            )
        }

    @Test
    fun rejectsDollarAndInvalidNames() {
        assertFailsWith<IllegalArgumentException> { bridge.send("\$ping") }
        assertFailsWith<IllegalArgumentException> { bridge.handle("\$track") { 1 } }
        assertFailsWith<IllegalArgumentException> { bridge.handle("bad name") { 1 } }
    }
}
