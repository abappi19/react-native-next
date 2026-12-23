import type { AppProps } from "next/app";
import { NativeBridge } from "react-native-next/web";

export default function App({ Component, pageProps }: AppProps) {
  return (
    <>
      <NativeBridge />
      <Component {...pageProps} />
    </>
  );
}
