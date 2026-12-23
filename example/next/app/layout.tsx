import { NativeBridge } from "react-native-next/web";

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>
        <NativeBridge />
        {children}
      </body>
    </html>
  );
}
