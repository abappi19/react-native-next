import { createBridge, InlayerView } from "@inlayer/react-native";
import type { InlayerViewRef } from "@inlayer/react-native";
import * as Linking from "expo-linking";
import { StatusBar } from "expo-status-bar";
import { useEffect, useRef, useState } from "react";
import { Alert, Button, Platform, Text, View } from "react-native";
import { SafeAreaProvider, SafeAreaView } from "react-native-safe-area-context";

// The contract the example site defines; both sides type their calls from it.
import type { AppBridge } from "../../../example/web/bridge";

let tracked = 0;
let onTrack = (_count: number) => {};

const bridge = createBridge<AppBridge>({
  native: {
    getPlatform: async () => `${Platform.OS} ${Platform.Version}`,
    confirm: (question) =>
      new Promise<boolean>((resolve) =>
        Alert.alert("Web asks", question, [
          { text: "No", onPress: () => resolve(false) },
          { text: "Yes", onPress: () => resolve(true) },
        ]),
      ),
    $track: () => onTrack(++tracked),
  },
  onWebError: (error) => console.warn("web error", error.message),
});

/** `inlayerexample://items/123` opens `/items/123` in the web app. */
function pathFromUrl(url: string | null) {
  if (!url) return "/";
  const { hostname, path } = Linking.parse(url);
  return `/${[hostname, path].filter(Boolean).join("/")}`;
}

export default function App() {
  const url = Linking.useLinkingURL();
  const [path, setPath] = useState(() => pathFromUrl(url));
  useEffect(() => setPath(pathFromUrl(url)), [url]);
  const web = useRef<InlayerViewRef>(null);
  const [canGoBack, setCanGoBack] = useState(false);
  const [status, setStatus] = useState("");
  useEffect(() => {
    onTrack = (count) => setStatus(`tracked: ${count}`);
  }, []);

  return (
    <SafeAreaProvider>
      <SafeAreaView style={{ flex: 1 }}>
        <View style={{ flexDirection: "row", flexWrap: "wrap", alignItems: "center" }}>
          <Button title="Back" disabled={!canGoBack} onPress={() => web.current?.goBack()} />
          <Button
            title="Cart count"
            onPress={async () => setStatus(`cart: ${await bridge.web.cartCount()}`)}
          />
          <Button title="Banner" onPress={() => bridge.web.$showBanner("Hello from the app")} />
          <Button title="Shop" onPress={() => web.current?.navigate("/shop")} />
          <Text testID="status">{status}</Text>
        </View>
        <InlayerView
          ref={web}
          bridge={bridge}
          path={path}
          onNavigationStateChange={(state) => setCanGoBack(state.canGoBack)}
          routes={[{ match: /^\/native-only/, target: "native" }]}
          onNativeRoute={(to) => Alert.alert("Native screen", to)}
        />
        <StatusBar style="dark" />
      </SafeAreaView>
    </SafeAreaProvider>
  );
}
