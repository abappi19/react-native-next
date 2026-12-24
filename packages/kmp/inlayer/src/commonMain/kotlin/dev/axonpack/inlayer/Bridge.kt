package dev.axonpack.inlayer

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The JSON arguments of a call the page made. */
public class Args(
    public val json: JsonArray,
) {
    /** Argument [index], decoded as [T]. A missing argument decodes from `null`. */
    public inline fun <reified T> arg(index: Int): T = Json.decodeFromJsonElement(json.getOrElse(index) { JsonNull })
}

/** A failed bridge call. [code] is one of the error codes in `spec/RPC.md`, such as `TIMEOUT`. */
public class BridgeException(
    public val code: String,
    message: String,
) : Exception(message)

/**
 * The app's side of the bridge protocol (`spec/RPC.md`). Register the methods the page may call with
 * [handle], call the page's methods with [call], and send any of them without waiting with [send] (a `$`
 * signal). A `$name` signal from the page runs the `name` handler and drops its result.
 * Arguments and results go through kotlinx.serialization. Use it from the main thread.
 */
public class Bridge(
    public val timeout: Duration = 30.seconds,
) {
    private val handlers: MutableMap<String, suspend (JsonArray) -> JsonElement?> = mutableMapOf()
    private val pending = mutableMapOf<String, CompletableDeferred<JsonElement?>>()
    private val queue = mutableListOf<String>()
    private var ready = false
    private var nextId = 0

    /** The page's uncaught errors and rejections: `message` and `stack`. */
    public var onWebError: ((message: String, stack: String?) -> Unit)? = null

    /** Set by the view: sends text to the page, and the app origin the page must be on. */
    internal var transport: ((String) -> Unit)? = null
    internal var origin: String = ""

    /** Registers [method] with a handler that gets the raw JSON arguments. Return null for no value. */
    public fun handleJson(
        method: String,
        handler: suspend (args: JsonArray) -> JsonElement?,
    ) {
        require(METHOD.matches(method)) { "$method isn't a valid method name" }
        handlers[method] = handler
    }

    /**
     * Registers [method]. The handler reads its arguments with [Args.arg] and returns a value that
     * kotlinx.serialization can encode, or `Unit` for none: `handle("getUser") { repo.user(arg<String>(0)) }`.
     */
    public inline fun <reified R> handle(
        method: String,
        noinline handler: suspend Args.() -> R,
    ): Unit = handleJson(method) { encode(Args(it).handler()) }

    /** Calls the page's [method] and waits for its value. Throws [BridgeException] on an error reply or [timeout]. */
    public suspend fun callJson(
        method: String,
        args: List<JsonElement> = emptyList(),
    ): JsonElement? {
        require(METHOD.matches(method)) { "$method isn't a valid method name" }
        val id = (++nextId).toString()
        val result = CompletableDeferred<JsonElement?>()
        pending[id] = result
        try {
            post(message(id, method, args))
            return withTimeout(timeout) { result.await() }
        } catch (_: TimeoutCancellationException) {
            throw BridgeException("TIMEOUT", "$method got no answer in $timeout")
        } finally {
            pending.remove(id)
        }
    }

    public suspend inline fun <reified R> call(method: String): R = decodeValue(callJson(method))

    public suspend inline fun <reified A, reified R> call(
        method: String,
        a: A,
    ): R = decodeValue(callJson(method, listOf(Json.encodeToJsonElement(a))))

    public suspend inline fun <reified A, reified B, reified R> call(
        method: String,
        a: A,
        b: B,
    ): R = decodeValue(callJson(method, listOf(Json.encodeToJsonElement(a), Json.encodeToJsonElement(b))))

    /** Sends the page's [method] without waiting, as a `$method` signal. It waits in a queue until the page is ready. */
    public fun sendJson(
        method: String,
        args: List<JsonElement> = emptyList(),
    ) {
        require(METHOD.matches(method)) { "$method isn't a valid method name" }
        post(message(null, "\$$method", args))
    }

    public fun send(method: String): Unit = sendJson(method)

    public inline fun <reified A> send(
        method: String,
        a: A,
    ): Unit = sendJson(method, listOf(Json.encodeToJsonElement(a)))

    /** Reserved host-to-page signal: client-side navigation to [path]. */
    internal fun navigate(path: String) = post(message(null, "\$inlayer:navigate", listOf(JsonPrimitive(path))))

    /** The main frame started loading a new document: hold messages until it's ready again. */
    internal fun pageStarted() {
        ready = false
        pending.values.forEach { it.completeExceptionally(BridgeException("TIMEOUT", "The page reloaded")) }
    }

    /**
     * Handles one message from the page sent by a frame on [senderOrigin], and returns the reply to
     * send back, or null for none (`spec/RPC.md`, "Errors" and "Origin and frame checks").
     */
    internal suspend fun receive(
        text: String,
        senderOrigin: String,
        mainFrame: Boolean,
    ): String? {
        // Each new document sends this first, so the reset always comes before that document's ready.
        if (text == LOAD_MARKER) {
            if (mainFrame && senderOrigin == origin) pageStarted()
            return null
        }
        val message = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val version = (message["v"] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: return null
        val allowed = mainFrame && senderOrigin == origin
        val id = (message["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content

        val methodField = message["method"]
        if (methodField == null) {
            if (!allowed || version != VERSION.toDouble()) return null
            if (message["ready"] == JsonPrimitive(true)) markReady() else id?.let { settle(it, message) }
            return null
        }
        val wireMethod = (methodField as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        val args = message["args"].let { if (it == null) JsonArray(emptyList()) else it as? JsonArray } ?: return null

        // `$name` is a signal for the handler `name`, and never gets an answer.
        val isSignal = wireMethod.startsWith("$")
        val method = if (isSignal) wireMethod.substring(1) else wireMethod
        val replyId = id?.takeUnless { isSignal }

        fun fail(
            code: String,
            text: String,
        ) = replyId?.let { reply(it, error(code, text)) }

        if (version !=
            VERSION.toDouble()
        ) {
            return fail("VERSION", "Protocol $version isn't supported (expected $VERSION)")
        }
        if (!allowed) return fail("FORBIDDEN", "Only the app's main frame may call native methods")
        if (method == "inlayer:error") {
            val error = args.firstOrNull() as? JsonObject
            onWebError?.invoke(
                error?.get("message")?.jsonPrimitive?.content ?: "",
                error?.get("stack")?.jsonPrimitive?.content,
            )
            return null
        }
        val handler = handlers[method] ?: return fail("UNKNOWN_METHOD", "No native method named $method")
        return try {
            val value = handler(args)
            replyId?.let {
                reply(
                    it,
                    buildJsonObject {
                        put("ok", true)
                        value?.let { v -> put("value", v) }
                    },
                )
            }
        } catch (e: Exception) {
            fail("HANDLER_FAILED", e.message ?: e.toString())
        }
    }

    private fun markReady() {
        ready = true
        queue.forEach { transport?.invoke(it) }
        queue.clear()
    }

    private fun settle(
        id: String,
        message: JsonObject,
    ) {
        val result = pending[id] ?: return
        if (message["ok"] == JsonPrimitive(true)) {
            result.complete(message["value"])
        } else {
            val error = message["error"] as? JsonObject
            result.completeExceptionally(
                BridgeException(
                    error?.get("code")?.jsonPrimitive?.content ?: "HANDLER_FAILED",
                    error?.get("message")?.jsonPrimitive?.content ?: "",
                ),
            )
        }
    }

    private fun post(text: String) {
        if (ready) transport?.invoke(text) else queue += text
    }

    private fun message(
        id: String?,
        method: String,
        args: List<JsonElement>,
    ) = buildJsonObject {
        put("v", VERSION)
        id?.let { put("id", it) }
        put("method", method)
        put("args", JsonArray(args))
    }.toString()

    private fun reply(
        id: String,
        body: JsonObject,
    ) = JsonObject(mapOf("v" to JsonPrimitive(VERSION), "id" to JsonPrimitive(id)) + body).toString()

    private fun error(
        code: String,
        text: String,
    ) = buildJsonObject {
        put("ok", false)
        put(
            "error",
            buildJsonObject {
                put("code", code)
                put("message", text)
            },
        )
    }

    internal companion object {
        const val VERSION = 1
        const val LOAD_MARKER = "__inlayer:load"
        val METHOD = Regex("""^[A-Za-z_][A-Za-z0-9_]*$""")
    }
}

@PublishedApi
internal inline fun <reified R> encode(value: R): JsonElement? =
    if (value is Unit) null else Json.encodeToJsonElement(value)

@PublishedApi
internal inline fun <reified R> decodeValue(value: JsonElement?): R =
    if (R::class == Unit::class) Unit as R else Json.decodeFromJsonElement(value ?: JsonNull)
