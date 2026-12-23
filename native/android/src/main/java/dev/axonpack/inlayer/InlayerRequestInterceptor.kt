package dev.axonpack.inlayer

import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URLDecoder

/**
 * Serves the exported web app on `https://inlayer.localhost` (`spec/ROUTES.md`). The host calls
 * [intercept] from its web view client's `shouldInterceptRequest` and returns the result when it
 * isn't null. It works with any `WebView`, whoever created it.
 */
class InlayerRequestInterceptor(private val files: InlayerFiles) {
  private val table: RouteTable? by lazy {
    runCatching { parseRouteTable(read("/_inlayer/routes.json")!!.decodeToString()) }.getOrNull()
  }

  fun intercept(request: WebResourceRequest): WebResourceResponse? = intercept(request.url)

  fun intercept(url: Uri): WebResourceResponse? {
    if (url.scheme != "https" || url.host != HOST) return null
    val table = table ?: return null
    val resolution = RouteResolver.resolve(url.encodedPath ?: "/", table) { isFile(it) }

    var body = read(resolution.file) ?: ByteArray(0)
    val ext = resolution.file.substringAfterLast('.', "")
    if (resolution.value != null && (ext == "html" || ext == "txt")) {
      body = body.decodeToString().replace(table.placeholder, resolution.value).toByteArray()
    }
    val headers = mutableMapOf("Cache-Control" to "no-cache")
    if (ext == "html") headers["Content-Security-Policy"] = table.csp
    val reason = if (resolution.status == 200) "OK" else "Not Found"
    return WebResourceResponse(contentType(ext), "utf-8", resolution.status, reason, headers, ByteArrayInputStream(body))
  }

  private fun isFile(path: String) = files.open(decode(path))?.use { true } ?: false

  private fun read(path: String) = files.open(decode(path))?.use { it.readBytes() }

  private fun decode(path: String) = URLDecoder.decode(path.replace("+", "%2B"), "UTF-8")

  // Next's router only accepts its payloads with this type.
  private fun contentType(ext: String) =
    if (ext == "txt") "text/x-component"
    else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"

  companion object {
    const val HOST = "inlayer.localhost"
    const val ORIGIN = "https://$HOST"
  }
}
