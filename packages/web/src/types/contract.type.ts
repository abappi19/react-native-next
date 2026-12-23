type Fn = (...args: any[]) => any;
type Side = Record<string, Fn>;

/** `$` methods return void; every other method returns a promise. Anything else becomes `never`. */
type CheckedSide<S> = {
  [K in keyof S]: S[K] extends (...args: any[]) => infer R
    ? K extends `$${string}`
      ? [R] extends [void]
        ? S[K]
        : never
      : R extends Promise<unknown>
        ? S[K]
        : never
    : never;
};

/**
 * The methods each side implements: `native` runs in the app, `web` in the page. A method whose
 * name starts with `$` is fire-and-forget and must return `void`; every other method returns a
 * promise.
 *
 * ```ts
 * export type AppBridge = InlayerContract<{
 *   native: { getUser(id: string): Promise<User>; $track(event: string): void };
 *   web: { cartCount(): Promise<number>; $refresh(): void };
 * }>;
 * ```
 */
export type InlayerContract<
  T extends { native: CheckedSide<T["native"]>; web: CheckedSide<T["web"]> },
> = T;

type AnyContract = { native: Side; web: Side };

/** The functions one side implements. A missing method is a type error, and so is an extra one. */
export type Handlers<S extends Side> = {
  [K in keyof S]: K extends `$${string}`
    ? (...args: Parameters<S[K]>) => void | Promise<void>
    : (...args: Parameters<S[K]>) => Awaited<ReturnType<S[K]>> | ReturnType<S[K]>;
};

/** Calls into the other side. `$` methods return nothing; the rest return a promise. */
export type Caller<S extends Side> = {
  readonly [K in keyof S]: K extends `$${string}`
    ? (...args: Parameters<S[K]>) => void
    : (...args: Parameters<S[K]>) => Promise<Awaited<ReturnType<S[K]>>>;
};

export type NativeSide<C extends AnyContract> = C["native"];
export type WebSide<C extends AnyContract> = C["web"];
export type { AnyContract };
