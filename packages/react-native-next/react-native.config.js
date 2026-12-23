// Links the vendored web view through our own package class, which also adds the interceptor
// that serves the bundled web app.
module.exports = {
  dependency: {
    platforms: {
      android: {
        packageImportPath: "import dev.abappi19.reactnativenext.ReactNativeNextPackage;",
        packageInstance: "new ReactNativeNextPackage()",
      },
    },
  },
};
