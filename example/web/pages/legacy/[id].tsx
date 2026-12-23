import { useRouter } from "next/router";

export default function Legacy() {
  const { query } = useRouter();
  return <h1>Legacy {query.id}</h1>;
}
