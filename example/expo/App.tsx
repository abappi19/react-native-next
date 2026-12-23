import * as Linking from "expo-linking";
import { StatusBar } from "expo-status-bar";
import { useEffect, useRef, useState } from "react";
import { Alert, Button, Platform } from "react-native";
import { SafeAreaProvider, SafeAreaView } from "react-native-safe-area-context";
import { NextView } from "react-native-next";
import type { NextViewRef } from "react-native-next";

/** Native functions the web app calls through `nativeBridge()`. Shared with the web app as a type. */
const handlers = {
  getPlatform: () => `${Platform.OS} ${Platform.Version}`,
  confirm: (message: string) =>
    new Promise<boolean>((resolve) =>
      Alert.alert("Web asks", message, [
        { text: "No", onPress: () => resolve(false) },
        { text: "Yes", onPress: () => resolve(true) },
      ]),
    ),
};

export type NativeHandlers = typeof handlers;

/** `rnnexample://items/123` opens `/items/123` in the web app. */
function pathFromUrl(url: string | null) {
  if (!url) return "/";
  const { hostname, path } = Linking.parse(url);
  return `/${[hostname, path].filter(Boolean).join("/")}`;
}

export default function App() {
  const url = Linking.useLinkingURL();
  const [path, setPath] = useState(() => pathFromUrl(url));
  useEffect(() => setPath(pathFromUrl(url)), [url]);
  const web = useRef<NextViewRef>(null);
  const [canGoBack, setCanGoBack] = useState(false);

  return (
    <SafeAreaProvider>
      <SafeAreaView style={{ flex: 1 }}>
        <Button title="Back" disabled={!canGoBack} onPress={() => web.current?.goBack()} />
        <NextView
          ref={web}
          onNavigationStateChange={(state) => setCanGoBack(state.canGoBack)}
          path={path}
          handlers={handlers}
          routes={[{ match: /^\/native-only/, target: "native" }]}
          onNativeRoute={(to) => Alert.alert("Native screen", to)}
          onBridgeCall={(call) => console.log("bridge", call)}
          onWebError={(error) => console.warn("web error", error.message)}
        />
        <StatusBar style="dark" />
      </SafeAreaView>
    </SafeAreaProvider>
  );
}
