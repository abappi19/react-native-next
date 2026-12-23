import { describe, expectTypeOf, it } from "vitest";

import type { Caller, Handlers, InlayerContract } from "../contract.type.js";

// Checked by `check-types`; the runtime part only keeps Vitest happy.
type AppBridge = InlayerContract<{
  native: { getUser(id: string): Promise<{ name: string }>; $track(event: string): void };
  web: { cartCount(): Promise<number>; $navigate(path: string): void };
}>;

describe("InlayerContract", () => {
  it("types callers from the contract", () => {
    expectTypeOf<Caller<AppBridge["native"]>["getUser"]>().toEqualTypeOf<
      (id: string) => Promise<{ name: string }>
    >();
    expectTypeOf<Caller<AppBridge["web"]>["$navigate"]>().toEqualTypeOf<(path: string) => void>();
  });

  it("types handlers from the contract", () => {
    const handlers: Handlers<AppBridge["web"]> = { cartCount: () => 3, $navigate: () => {} };
    expectTypeOf(handlers.cartCount).returns.toEqualTypeOf<number | Promise<number>>();

    // @ts-expect-error a handler is missing
    const missing: Handlers<AppBridge["web"]> = { cartCount: () => 3 };
    const extra: Handlers<AppBridge["web"]> = {
      cartCount: () => 3,
      $navigate: () => {},
      // @ts-expect-error a handler the contract doesn't have
      other: () => 1,
    };
    // @ts-expect-error a handler that returns the wrong type
    const wrong: Handlers<AppBridge["web"]> = { cartCount: () => "3", $navigate: () => {} };
    expectTypeOf([missing, extra, wrong]).not.toBeNever();
  });

  it("rejects a $ method that returns a value, and a call that doesn't return a promise", () => {
    // @ts-expect-error $ methods return void
    type BadSignal = InlayerContract<{
      native: { $track(): Promise<void> };
      web: Record<string, never>;
    }>;
    // @ts-expect-error other methods return a promise
    type BadCall = InlayerContract<{ native: { getUser(): string }; web: Record<string, never> }>;
    expectTypeOf<BadSignal | BadCall>().not.toBeNever();
  });
});
