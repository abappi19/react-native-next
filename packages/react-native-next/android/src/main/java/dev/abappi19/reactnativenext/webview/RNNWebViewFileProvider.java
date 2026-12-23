package dev.abappi19.reactnativenext.webview;

import androidx.core.content.FileProvider;

/**
 * Providing a custom {@code FileProvider} prevents manifest {@code <provider>} name collisions.
 * <p>
 * See https://developer.android.com/guide/topics/manifest/provider-element.html for details.
 */
public class RNNWebViewFileProvider extends FileProvider {

  // This class intentionally left blank.

}