"use client";
import Link from "next/link";
import { useParams, usePathname } from "next/navigation";

export function ItemView() {
  const id = useParams<{ id: string }>()?.id;
  return (
    <main>
      <h1 id="item">Item {id}</h1>
      <p>{usePathname()}</p>
      <Link href={`/items/${Number(id) + 1}`}>Next item</Link>
      <button onClick={() => window.location.reload()}>Reload page</button>
    </main>
  );
}
