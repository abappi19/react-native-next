import { placeholderParams } from "@inlayer/web/next";
import { ParamsView } from "../../params-view";

export const generateStaticParams = placeholderParams("[...opt]");

export default function ShopPage() {
  return <ParamsView title="Shop" />;
}
