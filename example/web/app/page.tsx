import Link from "next/link";

import { NativeInfo } from "./native-info";

export default function Home() {
  return (
    <main>
      <h1>Home</h1>
      <NativeInfo />
      <ul>
        <li>
          <Link href="/items/123">Item 123</Link>
        </li>
        <li>
          <Link href="/docs/getting/started">Docs: getting/started</Link>
        </li>
        <li>
          <Link href="/shop">Shop</Link>
        </li>
        <li>
          <Link href="/legacy/7">Pages Router: legacy 7</Link>
        </li>
        <li>
          <Link href="/camera">Camera</Link>
        </li>
        <li>
          <a href="/native-only/scanner">Native screen</a>
        </li>
      </ul>
    </main>
  );
}
