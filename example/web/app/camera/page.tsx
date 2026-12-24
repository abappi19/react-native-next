"use client";
import { useState } from "react";

/** Asks for the camera, so each host can check its media policy (spec/ROUTES.md). */
export default function CameraPage() {
  const [state, setState] = useState("off");

  const start = async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ video: true });
      stream.getTracks().forEach((track) => track.stop());
      setState("on");
    } catch (error) {
      setState(`refused (${(error as Error).name})`);
    }
  };

  return (
    <main>
      <h1>Camera</h1>
      <button id="camera" onClick={start}>
        Start camera
      </button>
      <p id="camera-state">Camera: {state}</p>
    </main>
  );
}
