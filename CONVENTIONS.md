# Conventions

- **File names** are kebab-case with a role suffix: `*.component.tsx`, `*.service.ts`, `*.util.ts`, `*.const.ts`, `*.type.ts`. Entry points (`index.ts`, `next.ts`, `vite.ts`, `host.ts`, `cli.ts`) sit at the top of a package's `src/`.
- **Layer folders** under `src/`: `components/`, `services/`, `utils/`, `consts/`, `types/`. Tests go in `__tests__/` beside the code they test.
- **One use case per file**, and no file much past 200 lines.
- **`spec/` comes first.** A change to routing or the bridge protocol starts in `spec/ROUTES.md` or `spec/RPC.md` and its fixtures, then every implementation follows: the TypeScript in `packages/web`, `native/ios`, `native/android`, and each host package.
- **The route resolver has three copies** (`packages/web/src/utils/resolve-route.util.ts`, `native/ios`, `native/android`). Change them together and keep `spec/fixtures/routes` passing in each.
- **Tooling:** Bun, oxlint, oxfmt, Vitest, Changesets. Run `bun run format`, `bun run lint`, `bun run check-types` and `bun run test` before a commit.
