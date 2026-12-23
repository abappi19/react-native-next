package dev.axonpack.inlayer

import dev.axonpack.inlaid.RouteResolver
import dev.axonpack.inlaid.RouteTable
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSString
import platform.Foundation.NSURLComponents
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.stringByRemovingPercentEncoding
import platform.UniformTypeIdentifiers.UTType
import platform.WebKit.WKURLSchemeHandlerProtocol
import platform.WebKit.WKURLSchemeTaskProtocol
import platform.WebKit.WKWebView
import platform.darwin.NSObject

internal const val IOS_SCHEME = "inlayer"
internal const val IOS_ORIGIN = "inlayer://localhost"

/** Serves the app bundle's `inlayer-www` folder on `inlayer://localhost` (`spec/ROUTES.md`). */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class SchemeHandler(
    private val root: String = NSBundle.mainBundle.resourcePath + "/inlayer-www",
) : NSObject(),
    WKURLSchemeHandlerProtocol {
    private val table: RouteTable? by lazy {
        read("/_inlayer/routes.json")?.let { runCatching { decodeRouteTable(it.text()) }.getOrNull() }
    }

    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        startURLSchemeTask: WKURLSchemeTaskProtocol,
    ) {
        val url = startURLSchemeTask.request.URL
        val table = table
        if (url == null || table == null) {
            startURLSchemeTask.didFailWithError(platform.Foundation.NSError.errorWithDomain("inlayer", 404, null))
            return
        }
        val path = NSURLComponents(url, resolvingAgainstBaseURL = false).percentEncodedPath ?: "/"
        val resolution = RouteResolver.resolve(path.ifEmpty { "/" }, table) { isFile(it) }

        var body = read(resolution.file) ?: NSData()
        val ext = resolution.file.substringAfterLast('.', "")
        val value = resolution.value
        if (value != null && (ext == "html" || ext == "txt")) {
            body = body.text().replace(table.placeholder, value).data()
        }
        val headers = mutableMapOf<Any?, Any?>("Content-Type" to contentType(ext), "Cache-Control" to "no-cache")
        if (ext == "html") headers["Content-Security-Policy"] = table.csp
        val response = NSHTTPURLResponse(url, resolution.status.toLong(), "HTTP/1.1", headers)
        startURLSchemeTask.didReceiveResponse(response)
        startURLSchemeTask.didReceiveData(body)
        startURLSchemeTask.didFinish()
    }

    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        stopURLSchemeTask: WKURLSchemeTaskProtocol,
    ) = Unit

    private fun decoded(path: String) =
        root + ((NSString.create(string = path).stringByRemovingPercentEncoding) ?: path)

    private fun isFile(path: String) =
        decoded(path).let {
            NSFileManager.defaultManager.fileExistsAtPath(it) &&
                !isDirectory(it)
        }

    private fun isDirectory(path: String) = NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, null) != null

    private fun read(path: String) = if (isFile(path)) NSData.dataWithContentsOfFile(decoded(path)) else null

    private fun NSData.text() = NSString.create(this, NSUTF8StringEncoding)?.toString() ?: ""

    private fun String.data() = NSString.create(string = this).dataUsingEncoding(NSUTF8StringEncoding) ?: NSData()

    // Next's router only accepts its payloads with this type.
    private fun contentType(ext: String) =
        if (ext ==
            "txt"
        ) {
            "text/x-component"
        } else {
            UTType.typeWithFilenameExtension(ext)?.preferredMIMEType
                ?: "application/octet-stream"
        }
}
