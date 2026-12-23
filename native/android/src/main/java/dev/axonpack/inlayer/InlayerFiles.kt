package dev.axonpack.inlayer

import android.content.res.AssetManager
import java.io.IOException
import java.io.InputStream

/**
 * Where the host keeps the exported web app. [open] gets a path inside the export that starts with
 * `/` and is already percent-decoded, and returns null when there's no such file.
 */
fun interface InlayerFiles {
  fun open(path: String): InputStream?

  companion object {
    /** The folder every platform bundles the export in. */
    const val WEB_DIR = "inlayer-www"

    /** Files from the app's assets, under [dir]. */
    fun assets(assets: AssetManager, dir: String = WEB_DIR) = InlayerFiles { path ->
      try {
        assets.open(dir + path)
      } catch (_: IOException) {
        null
      }
    }
  }
}
