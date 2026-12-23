package dev.abappi19.reactnativenext

import android.webkit.MimeTypeMap
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.net.URLDecoder
import java.util.function.BiFunction

/** Serves the bundled web app on `https://rnn.localhost`, resolving every path with `RouteResolver`. */
class NextRequestInterceptor : BiFunction<WebView, WebResourceRequest, WebResourceResponse?> {
  @Volatile private var assets: android.content.res.AssetManager? = null

  private val table: RouteTable? by lazy {
    runCatching { RouteTable.parse(JSONObject(read("_rnn/routes.json").decodeToString())) }.getOrNull()
  }

  override fun apply(view: WebView, request: WebResourceRequest): WebResourceResponse? {
    val url = request.url
    if (url.scheme != "https" || url.host != HOST) return null
    assets = view.context.applicationContext.assets
    val table = table ?: return null
    val resolution = RouteResolver.resolve(url.encodedPath ?: "/", table) { isFile(it) }

    var body = runCatching { read(decode(resolution.file)) }.getOrDefault(ByteArray(0))
    val ext = resolution.file.substringAfterLast('.', "")
    if (resolution.value != null && (ext == "html" || ext == "txt")) {
      body = body.decodeToString().replace(table.placeholder, resolution.value).toByteArray()
    }
    val headers = mutableMapOf("Cache-Control" to "no-cache")
    if (ext == "html") headers["Content-Security-Policy"] = table.csp
    val reason = if (resolution.status == 200) "OK" else "Not Found"
    return WebResourceResponse(contentType(ext), "utf-8", resolution.status, reason, headers, ByteArrayInputStream(body))
  }

  private fun isFile(path: String): Boolean =
    try {
      assets!!.open(WEB_DIR + decode(path)).close()
      true
    } catch (_: FileNotFoundException) {
      false
    } catch (_: java.io.IOException) {
      false
    }

  private fun read(path: String): ByteArray =
    assets!!.open(WEB_DIR + "/" + path.trimStart('/')).use { it.readBytes() }

  private fun decode(path: String) = URLDecoder.decode(path.replace("+", "%2B"), "UTF-8")

  // Next's router only accepts its payloads with this type.
  private fun contentType(ext: String) =
    if (ext == "txt") "text/x-component"
    else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"

  companion object {
    const val HOST = "rnn.localhost"
    const val WEB_DIR = "rnn-www"
  }
}
