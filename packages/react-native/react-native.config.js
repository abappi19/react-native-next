// Links the vendored web view through our own package class, which also adds the interceptor
// that serves the bundled web app.
module.exports = {
  dependency: {
    platforms: {
      android: {
        packageImportPath: "import dev.axonpack.inlayer.InlayerPackage;",
        packageInstance: "new InlayerPackage()",
      },
    },
  },
};
