import { placeholderParams } from "react-native-next/next";
import { ParamsView } from "../../params-view";

export const generateStaticParams = placeholderParams("...slug");

export default function DocsPage() {
  return <ParamsView title="Docs" />;
}
