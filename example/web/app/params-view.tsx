"use client";
import { useParams, usePathname } from "next/navigation";

export function ParamsView({ title }: { title: string }) {
  return (
    <main>
      <h1>{title}</h1>
      <pre id="params">{JSON.stringify(useParams())}</pre>
      <p>{usePathname()}</p>
    </main>
  );
}
