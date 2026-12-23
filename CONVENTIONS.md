# Conventions

- **File names** are kebab-case with a role suffix: `*.component.tsx`, `*.service.ts`, `*.util.ts`, `*.const.ts`, `*.type.ts`. Entry points (`index.ts`, `web.ts`, `next.ts`, `cli.ts`, `plugin.ts`) sit at the top of `src/`.
- **Layer folders** under `src/`: `components/`, `services/`, `utils/`, `consts/`, `types/`. Tests go in `__tests__/` beside the code they test.
- **One use case per file**, and no file much past 200 lines.
- **The route resolver has three copies** (`src/utils/resolve-route.util.ts`, `ios/RouteResolver.swift`, `android/.../RouteResolver.kt`). Change all three together and keep `fixtures/resolve-route.json` passing in each.
- **Tooling:** Bun, oxlint, oxfmt, Vitest, Changesets. Run `bun run format`, `bun run lint`, `bun run check-types` and `bun run test` before a commit.
