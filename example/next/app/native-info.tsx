"use client";
import { useEffect, useState } from "react";
import { isInApp, nativeBridge } from "react-native-next/web";

type NativeHandlers = {
  getPlatform: () => string;
  confirm: (message: string) => boolean;
};

export function NativeInfo() {
  const [platform, setPlatform] = useState("browser");
  const [answer, setAnswer] = useState("");
  const [inApp, setInApp] = useState(false);

  useEffect(() => {
    if (!isInApp()) return;
    setInApp(true);
    nativeBridge<NativeHandlers>().getPlatform().then(setPlatform);
  }, []);

  const ask = async () => {
    const yes = await nativeBridge<NativeHandlers>().confirm("Do you like it?");
    setAnswer(yes ? "yes" : "no");
  };

  return (
    <section>
      <p id="platform">Running on: {platform}</p>
      {inApp && (
        <button id="ask" onClick={ask}>
          Ask native {answer && `(answer: ${answer})`}
        </button>
      )}
    </section>
  );
}
