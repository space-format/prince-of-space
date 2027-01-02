# Prince of Space - AI Agent Instructions

## What is this project?

A configurable Java code formatter. See `README.md` for an overview and `docs/technical-decision-register.md` for decision rationale/history.

## Before writing any code, read

| Document | What it covers |
|----------|---------------|
| `docs/architecture.md` | Package layout, coding conventions, module structure, config options |
| `docs/contributing.md` | Commit conventions, build requirements, PR checks |
| `docs/technical-decision-register.md` | Canonical log of technical/product decisions and rationale |
| `docs/canonical-formatting-rules.md` | Canonical, normative formatter behavior rules (MUST follow for formatter changes) |
| `docs/formatting-rules.md` | User-facing explainer and examples for config knobs and formatting behavior |

## Build commands

```
./gradlew :core:test          # run core tests (fast feedback loop)
./gradlew build               # full build: compile, test, Spotless, Checkstyle, SpotBugs
```

Always run `:core:test` after any change to `modules/core/`. A clean `./gradlew build` is required before a PR.

## Language choices

- Prefer languages already in play in this repository; do not introduce a new language where an existing one can do the job.
- Existing Python tooling can stay; for new work, prefer an established alternative over Python where one can do the job.
- For build-related tasks, prefer Java or Gradle tasks.

## Version control and showroom goldens

- Whenever you create **new tracked files** (sources, tests, `examples/` goldens, IDE plugin files, `package-lock.json`, and so on), **stage them explicitly** with `git add` and confirm `git status` is clean for intended changes before committing. Do not leave new files untracked.
- Showroom scenarios live one per folder under `examples/scenarios/java<level>/<number>-<name>/`, each stored once under the first Java release that has what it shows. In a scenario folder, write or edit only `input.java`, the unformatted source, and the optional `notes.md`. After adding or editing a scenario, or changing formatter output, refresh its generated `output/` folder with: `REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens`. It holds one `<config>.java` per configuration, identical ones as symbolic links to the first, and `java<M>/` only where a later Java level differs. Never write, copy or link these files by hand, and commit the links as links. Do not commit the comparison viewer or other formatters' outputs: `./gradlew generateCompareHtml` builds them, as the pull request check and the publish workflow do. See `docs/showroom-scenarios.md`.

## Key rules (detail in `docs/architecture.md`)

- Implementation goes in `io.princeofspace.internal`; classes there are **package-private** by default.
- `Formatter` must not import JavaParser or any other third-party library directly.
- Tests for package-private classes live in the same package as the class (`src/test/java/io/princeofspace/internal/`).
- Every test touching `Formatter` must assert idempotency: `format(format(x)) == format(x)`.
- For any formatter behavior change or bugfix, treat `docs/canonical-formatting-rules.md` as the canonical contract. If behavior changes intentionally, update that document in the same PR.
- **Keep rules and documentation aligned:** For any change to **output shape**, update in the same PR: `docs/canonical-formatting-rules.md` (normative Rule 1–10), `docs/formatting-rules.md` if the user-facing story or examples need to change, and `docs/technical-decision-register.md` for policy or public-knob decisions, unless the contributor leaves that entry to a maintainer. Keep tests and showroom goldens in sync. The canonical file wins if other docs disagree. Code comments may cite rules (e.g. `R3: …`) but must stay accurate.
- Never use dynamic dependency versions (for example `latest.release`, version ranges, or `+`).
- Declare dependency coordinates and versions in `gradle/libs.versions.toml`; Gradle build scripts should reference `libs.*` entries rather than hardcoding module/version strings.
- Keep each section in `gradle/libs.versions.toml` alphabetically ordered by key.
