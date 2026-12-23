const path = require("path");

// Until the react-native-webview fork is published, RNN_WEBVIEW_PATH points at a local checkout
// of its `packages/react-native-webview`, and native builds link that instead of the npm package.
// The fork only changes native code, so the JavaScript still comes from the npm package.
const webviewPath = process.env.RNN_WEBVIEW_PATH;

module.exports = {
  dependencies: webviewPath ? { "react-native-webview": { root: path.resolve(webviewPath) } } : {},
};
