import { placeholderParams } from "react-native-next/next";
import { ItemView } from "./item-view";

export const generateStaticParams = placeholderParams("id");

export default function ItemPage() {
  return <ItemView />;
}
