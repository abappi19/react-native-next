import type { AppProps } from "next/app";

import { AppBar } from "../app/app-bar";

export default function App({ Component, pageProps }: AppProps) {
  return (
    <>
      <AppBar />
      <Component {...pageProps} />
    </>
  );
}
