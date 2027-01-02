---
description: How to fork, build, commit and open a pull request for Prince of Space.
---

# Contributing

## Your first fix

The short path from an open issue to a merged fix in the formatter. You need [JDK 21 or newer](#build-jdk).

### 1. Claim the issue

Comment on the issue to say you are working on it. You do not need to be assigned. If someone else has recently claimed
it, pick another one. If the issue does not settle what the output should be, ask there before you write code. If your
bug has no issue yet, [open one](https://github.com/space-format/prince-of-space/issues/new/choose).

### 2. Get the code

Clone your own fork. On Windows, [turn on symbolic links first](#fork-and-pull-request-workflow).

### 3. Show the bug before you fix it

Start with one of these:

- **A failing test** fits most bugs: a crash, a comment that is lost or moved, output that no longer does what the source
  did, or a result that is wrong under one setting.
- **A showroom scenario** fits a layout that looks wrong, such as wrapping, indentation or blank lines. It shows one
  piece of code under six combinations of settings, so you see every layout your fix changes.

**For a test**, open the class closest to your bug in `modules/core/src/test/java/io/princeofspace/`, such as
`CommentPreservationTest` or `WrappingFormattingTest`. Add the Java from the issue and the output you expect:

```java
@Test
void keepsCommentAfterLastEnumConstant() {
    String input = """
            enum Mode { READ, WRITE
                // Append is not supported yet
            }
            """;
    String expected = """
            enum Mode {
                READ,
                WRITE
                // Append is not supported yet
            }
            """;

    Formatter formatter = new Formatter(FormatterConfig.defaults());
    assertThat(formatter.format(input)).isEqualTo(expected);
    assertThat(formatter.format(expected)).isEqualTo(expected);
}
```

The last line checks that formatting the result again changes nothing. Run the class, and check that your test fails
because of the bug:

```bash
./gradlew :core:test --tests CommentPreservationTest
```

**For a scenario**, [create its folder](showroom-scenarios.md#adding-or-changing-a-scenario) and
[write its `input.java`](showroom-scenarios.md#writing-inputjava), with the Java from the issue inside `class Scenario`.
Then run:

```bash
REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens
```

On Windows, run it in Git Bash, because PowerShell does not accept the `REGENERATE_SHOWROOM=true` part.

This writes what the formatter prints today, bug included, to the scenario's `output/` folder, so no test fails yet.
After your fix, run the command again and check every file it changes, because it accepts whatever the formatter prints.
From then on `./gradlew :core:test` compares the formatter with these files, so the scenario is also your test.

If you started with a test and your fix changes what the formatter prints, [add or update a scenario too](#code).

### 4. Find the code

The formatter is in `modules/core/src/main/java/io/princeofspace/internal/`. Start in `PrincePrettyPrinterVisitor`. Each
of its `visit` methods lays out one kind of Java syntax, and many of them call a class named for its job, such as
`MethodChainFormatter`. Much of the comment handling is in `CommentUtils`. The
[canonical formatting rules](canonical-formatting-rules.md) say what the output should be. The command line tool and the
editor plugins are in [other modules](architecture.md#modules).

### 5. Run the checks

```bash
./gradlew build
```

This is the build that the pull request's Java checks run. The first run takes longer, because it also downloads tools
and libraries that fill about 4 GB of disk. If it reports a formatting problem, `./gradlew spotlessApply` fixes it.

### 6. Open a pull request

Give the pull request a title such as `fix: keep comments at the end of an enum`. If you added a new scenario, the title
usually starts with `feat:` instead ([which type to use](#conventional-commits)). Write `Fixes #123` with your issue's
number in the description. If formatted code changes,
[update the documents that describe it too](#rules-and-documentation-alignment). Most fixes need no decision record
(ADR). If yours does, [leave it to a maintainer or let an AI tool draft it](#decision-records). Open the pull request as
ready for review, because the automated reviewers skip drafts.

Then:

- **Checks start by themselves.** They need no setup from you. If you are new to GitHub, a maintainer has to start them.
  These must pass: `Java 17`, `Java 21` and `Java 25` (the build), `conventional` (the title), `analyze` and `CodeQL` (a
  security scan), and `External eval smoke (spring-framework)` (formats the Spring Framework's source). If one fails and
  you cannot see why, say so in a comment.
- **Two automated reviewers comment,** CodeRabbit and Greptile, often within an hour. Fix what they get right, and reply
  with the reason where they are wrong. Then resolve the conversation: one left open blocks the merge. Their approval
  does not replace a maintainer's.
- **A maintainer reviews and merges it.** If you push after the approval, it needs a new one. Your fix goes out in the
  next release.

## Fork and pull request workflow

Work on a branch in your own fork of [`space-format/prince-of-space`](https://github.com/space-format/prince-of-space),
and open the pull request against its `main` branch.

On Windows, first turn on Developer Mode, and clone with `git clone -c core.symlinks=true`: the showroom's expected
files include symbolic links, and its tests fail without them (see
[showroom scenarios](showroom-scenarios.md#expected-files)).

## Conventional Commits

Use [Conventional Commits](https://www.conventionalcommits.org/) so release version inference (Nyx) and changelogs stay consistent.

Examples:

- `feat: add folding strategy option`
- `fix: handle parse error message`
- `chore: bump javaparser`

With **squash merge**, the **PR title** should follow the convention (it becomes the merge commit message).

### How commit types affect releases (Nyx)

Nyx looks at commits **after the latest `v*.*.*` tag** and applies the **strongest** SemVer bump among them: **major** (breaking) > **minor** (`feat`) > **patch** (`fix`, `chore`, `ci`, `docs`, …). So:

- A release that includes **any** `feat:` will be a **minor** bump even if most commits are `fix:` or `chore:`. That is expected.
- To get **patch** releases more often, use release windows where the only bump-worthy types are **patch-level** (for example `fix:`, `chore:`, `ci:`, `refactor:`) and avoid mixing in `feat:` for the same line release—**or** ship `feat` work in its own release.

### Showroom, examples, and golden files

The scenario folders under `examples/scenarios/` are the public **showcase of formatter output**, not just internal tests. Do **not** default those changes to `fix:` unless you are strictly correcting **wrong** output.

**Heuristic — new showroom scenario → usually `feat`:** If you add a **new numbered scenario** under `examples/scenarios/` (or materially expand the showroom story), that almost always means the work is **broad and user-visible**—a bigger correction that covers more cases—so prefer **`feat:`**. It matches releases such as `7e619f8` (scenarios 54–55) better than a narrow `fix:`. A **one-off** layout bug with **no** new scenario can still be **`fix:`** when the story is “wrong output, tight patch.”

| Situation | Prefer |
|-----------|--------|
| **Bug**: formatter output was **wrong** relative to the **already intended** rule; goldens update to the corrected behavior | `fix:` — **Fixed** in the changelog. |
| **New numbered scenario** or **large** showcase expansion (see heuristic above) | `feat:` — **minor** bump; **Added** in the changelog. |
| **Substantive** change to `docs/canonical-formatting-rules.md` (redefined **Rule 1–10** behavior, removed or added **public** knobs, new normative requirements that change the product contract) | `feat!:` and a `BREAKING CHANGE:` **footer** when users must act — e.g. `bd21397` (remove `continuationIndentSize`, TDR-014), `846fa82` (wrapped method-chain indent, TDR-015). |
| **Small** clarification or a **narrow** rule tweak in `docs/canonical-formatting-rules.md` that mainly **documents a bugfix** (old output was incorrect or an invariant like idempotency failed) | `fix:` or **`feat:`** if the stress is on newly written normative detail — e.g. `db0658c` (enum idempotence) stayed **`fix:`**; **`feat:`** is optional when a minor line **extends** the written rule without redefining the whole contract. |
| **Breaking** in the SemVer sense: integrators who diff goldens, pin baselines, or depend on old output or API **must** react | `feat!:` / `BREAKING CHANGE:` — **major** when applicable; not every golden diff is a major (see [releasing](releasing.md) and TDR-018). |

Use **`chore:`** only for **mechanical** golden churn with **no** intended output change (rare: for example re-running regeneration after a no-op line-ending fix). If the formatted bytes change, pick **`fix`**, **`feat`**, or **breaking** as above.

## Git and hooks

This repository does **not** ship custom Git hooks under version control. A fresh clone only has Git’s default **`.sample`** files in `.git/hooks/` (inactive until renamed). Nothing under `.git/hooks/` in your clone is coming from this repository.

## Build (JDK)

Use **JDK 21+** to run Gradle here: the **Error Prone** compiler plugin needs a modern `javac`, while published bytecode stays **Java 17** via `--release 17`. The [Foojay toolchain resolver](https://github.com/gradle/foojay-toolchains) in `settings.gradle.kts` can auto-download a JDK when none matches the requested toolchain.

## PR checks

CI runs tests, Spotless, Checkstyle, SpotBugs, Error Prone, dependency health, and the
Gradle build-logic test suite. Keep `./gradlew build` green locally; when changing
`buildSrc`, also run `./gradlew -p buildSrc test --no-daemon`.

### GitHub Actions pushes to `main` (README sync, benchmark refresh, release housekeeping)

Workflows that commit back to the repo use **`permissions: contents: write`** and checkout with `token: ${{ secrets.GH_ACTIONS_PUSH_TOKEN || github.token }}` (the PAT is used when the secret exists).

**Why `GITHUB_TOKEN` is not enough on a protected `main`:** The default token authenticates as **`github-actions[bot]`**. That identity does **not** inherit *your* admin bypass, and rulesets do not list a generic “GitHub Actions” actor. Pushes can fail with `GH013: Repository rule violations` even with **Read and write** enabled. Dependabot auto-merge uses a maintainer PAT because the approving account must satisfy the repository’s code-owner review requirement.

Use the two steps below when you need **direct pushes** to `main` from automation, or an approving review for Dependabot auto-merge.

#### Step 1 — Create a fine-grained PAT and add it as `GH_ACTIONS_PUSH_TOKEN`

These substeps use **your GitHub account** (or a dedicated **machine user** — same flow, but every mention of “you” is that account).

1. Open **GitHub → your avatar (top right) → Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token**.
2. **Resource owner:** the **`space-format` organization**, which owns this repository.
   The organization must allow fine-grained personal access tokens and may require an
   organization owner to approve the request.
3. **Repository access:** **Only select repositories**, then pick **`space-format/prince-of-space`** (adjust if the repo path differs).
4. **Permissions → Repository permissions:**
    - **Contents:** **Read and write** (required for `git push`).
    - **Pull requests:** **Read and write** (required to approve Dependabot PRs — see below).
    - Leave everything else **No access** unless you know you need it (least privilege).
5. **Expiration:** choose something you can rotate (e.g. 90 days or 1 year). Put a calendar reminder to regenerate and update the secret before expiry.
6. **Generate** and **copy the token once** (GitHub will not show it again).
7. In the repo: **Settings → Secrets and variables → Actions → New repository secret**.
    - **Name:** `GH_ACTIONS_PUSH_TOKEN` (must match exactly — workflows reference this name).
    - **Value:** paste the token → **Add secret**.

Keep this PAT in Actions only. Remove any Dependabot copy and rotate the PAT if
it was shared. The default-branch auto-merge publisher reads the Actions secret
only after verifying the update (TDR-037).

After the next workflow run, checkout uses this token, so **git operations run as the PAT owner’s account** (committer/app identity depends on git config in the workflow; your README workflows set `user.name` / `user.email` for `github-actions[bot]` for display only — the **authentication** is still the PAT).

**Optional machine user:** Create a second GitHub account, add it as a **collaborator** with **Write** (or **Maintain**) on the repo, generate the PAT while logged in as that user, and use that token for `GH_ACTIONS_PUSH_TOKEN`. Then Step 2 adds **that** user to bypass, keeping automation separate from your personal account. For Dependabot auto-merges, the PAT owner must belong to `@space-format/prince-of-space-maintainers` (which has repository admin access) because `main` requires code-owner review.

#### Step 2 — Let that identity bypass the rules that block direct pushes

Rules apply to **who is pushing**, not which secret name you used. The account that owns the PAT must be allowed to push to `main` under your rules.

**Note:** this step is only for direct pushes/merges. Submitting an approving review (as `dependabot-auto-merge.yml` does) is not a protected action under branch rules, so the PAT owner does **not** need to be on the bypass list. Step 1's **Pull requests: Read and write** permission is necessary, but not sufficient alone: its owner must belong to `@space-format/prince-of-space-maintainers` because `main` requires code-owner review.

**If you use Repository rules** ( **Settings → Rules → Rulesets** , or org-level rulesets that include this repo):

The repository's `main` ruleset is tracked in `.github/rulesets/main.json`; edit it there and apply
it with the script described in `.github/rulesets/README.md`. UI-only edits are overwritten by the
next apply.

1. Open the **ruleset** that targets **`main`** (or `refs/heads/main` / default branch).
2. Find **Bypass list** (wording may be **Bypass actors** or **Add bypass** depending on UI version).
3. **Add bypass** and choose an actor type GitHub offers — commonly:
    - **Repository role** → e.g. **Admin** (only if the PAT user is admin — avoid if you use your normal user and do not want automation tied to admin), or
    - **Team** (if the PAT user is only in a team you add to bypass), or
    - Most directly for a **personal PAT:** add the **user account** that owns the PAT if the UI lets you pick **People** / **Repository collaborator** (exact labels vary).
4. Set **Bypass mode** to **Always** (not only “on pull request”) if you need **direct commits** to `main`.
5. Record the actor in `.github/rulesets/main.json`'s `bypass_actors` and apply the checked-in
   configuration with the script above.

**If you still cannot find the PAT’s user in the list:** Some UIs only offer **roles, teams, and GitHub Apps**. Then either (a) invite that user with a role that appears in **Repository role** bypass (e.g. make the machine user **Admin** on this repo only — weigh risk), (b) put that user in a **team** and add **Team** to bypass, or (c) avoid bypass entirely and change the workflow to **push to a branch** and **merge via PR** (with optional auto-merge).

**Classic branch protection** (older **Settings → Branches → Branch protection rule**): use **Restrict who can push** / allowlisted users or teams, or relax **Require a pull request before merging** for automation — prefer **rulesets** + bypass on new setups.

#### After both steps

Re-run a workflow that pushes (e.g. **Sync README coordinates** or push a no-op `gradle.properties` change). If it still fails, open the failed job log and search for **`GH013`** or **`remote: error`** — the message lists which rule blocked the push.

### `:core` test entry points

| Gradle task | What runs |
|---------------|-----------|
| `./gradlew :core:test` | Default unit/integration suite (JUnit tags exclude `eval`). |
| `./gradlew :core:evalTest` | Tagged **`eval`** harness (needs corpus env — see task description). Uses configuration-cache-friendly environment wiring. |
| `./gradlew :core:showroomGoldenTest` | Tagged **`showroom-golden`** — asserts each scenario's expected files, `examples/scenarios/**/output/`. |
| `./gradlew :core:widthMeasurementBenchmark -PwidthBenchmarkArgs="<arguments>"` | Local A/B harness for wide-node width measurement: timings, output digests and before/after comparisons. Its arguments are listed in `WidthMeasurementBenchmark`. |

Plain `./gradlew assemble` at the repo root builds JVM artifacts only. To also build the comparison page and the Zensical site, run `./gradlew assembleWithDocs` or `./gradlew generateDocs` (CI publishes the docs with `generateDocs`). These need Python 3.11 or newer for the site, plus Node with npm for the comparison page.

## Docs checks

Use one command for local docs verification:

```bash
./gradlew docsSite
```

This task installs `docs/requirements.txt` into the Gradle Python environment and runs `zensical build --strict -f mkdocs.yml`, which writes the site to `_site`. It needs Python 3.11 or newer.

To build the interactive comparator (and run the four external formatters via Spotless) into `build/compare.html`, run:

```bash
./gradlew generateCompareHtml
```

This needs Python 3 and Node with npm (CI uses Node 22), and the first run downloads the formatters.

Neither `build/compare.html` nor external formatter outputs are committed to git; the CI `Comparison page` job uploads the page as an artifact on pull requests and the Pages workflow publishes it.

## Project picture

`docs/images/prince-of-space.png` is the project's picture, shown on the docs home page. It is the space-format organization's picture, 460 x 460 pixels. `readme-card.png` and `social-preview.png` beside it are made from it with [ImageMagick](https://imagemagick.org/); after changing the picture, make them again.

`readme-card.png` is what the README shows: the picture with the project's own "PRINCE of SPACE" lettering beneath it on the same ground, 460 x 660 pixels. The lettering is `prince-of-space-title.png`, set in Superclarendon Black Italic, a font that comes with macOS; it is not the film poster's lettering. Make the card again after changing either:

```bash
cd docs/images
magick -size 460x660 xc:'#25292D' prince-of-space.png -gravity north -composite prince-of-space-title.png -gravity south -composite \( +clone -fill black -colorize 100 -fill white -draw "roundrectangle 0,0 459,659 57,57" \) -alpha off -compose CopyOpacity -composite -depth 8 -strip -define png:exclude-chunks=date,time readme-card.png
```

`social-preview.png` is made for the repository's social preview, which a maintainer sets under **Settings → General → Social preview**:

```bash
cd docs/images
magick -size 1280x640 xc:'#25292D' prince-of-space.png -gravity south -composite -depth 8 -strip -define png:exclude-chunks=date,time social-preview.png
```

- **Source:** the picture was designed by project maintainer [@bric3](https://github.com/bric3) for the [space-format](https://github.com/space-format) organization; the lettering was set for this project.
- **Terms:** none are recorded for the picture itself. Ask the maintainers before using it outside this project.

## Dependency declarations

- Do not use dynamic versions (`latest.release`, `+`, ranges).
- Declare dependency coordinates and versions in `gradle/libs.versions.toml`.
- Keep each `libs.versions.toml` section alphabetically ordered by key.

## Code

- Prefer **small public API** changes — every public type is a compatibility promise.
- **JSpecify** nullability on public API; **NullAway** runs as **ERROR** on `compileJava` for `io.princeofspace` (main sources only; disabled on `compileTestJava`).
- Any formatting behavior change should add/update a representative scenario under `examples/scenarios/`
  and regenerate its expected files (see [showroom scenarios](showroom-scenarios.md)). This keeps human-readable showcase coverage aligned with
  regression tests.

## Rules and documentation alignment

When you change what the formatter **outputs** (not just refactors or performance), keep **tests, normative docs, and user-facing docs** aligned so the project has a single source of truth.

| What you change | What to update |
|------------------|----------------|
| **Normative output contract** (what “correct” formatting is) | `docs/canonical-formatting-rules.md` — this file wins if other prose disagrees. Update **Rule 1–10** (or their sub-bullets) in the same PR as the code when behavior is intentional. |
| **User-facing explanation or examples** (config knobs, “why it looks this way”) | `docs/formatting-rules.md` so users and the showroom story stay in sync with the engine. |
| **Policy or a new/removed public knob, or a significant “why we did this”** | Append a record in `docs/technical-decision-register.md` (TDR). New public `FormatterConfig` options require a TDR per the canonical doc’s change control. You can [leave the record to a maintainer](#decision-records). |
| **Regression and showcase** | Unit/integration tests; refresh showroom goldens when a scenario under `examples/scenarios/` or the normative rules warrant it. |

**Agents and maintainers:** implementation code in `io.princeofspace.internal` may reference canonical rules in comments (for example `R3: …` for Rule 3 in `docs/canonical-formatting-rules.md`) to tie behavior to the contract. If you add such references, they must stay accurate when the rules change.

**Precedence:** `docs/canonical-formatting-rules.md` is the normative contract. `docs/formatting-rules.md` is the friendly guide; it must not contradict the canonical file.

### Decision records

The [decision register](technical-decision-register.md) holds this project's architecture decision records (ADRs),
called TDRs here. A change needs a new one if it sets a policy, adds or removes an option, or makes a choice that
someone may question later. A fix that follows an existing rule needs none.

You can leave the record to a maintainer: say so in the pull request, and give your reasons for the decision there. To
write it yourself, follow the last one in the register, or give an AI tool this prompt:

```text
Read docs/technical-decision-register.md, the "Decision records" section of
docs/contributing.md, and the changes on this branch. If the changes need a record,
add one at the end of the register, in the same form as the last one and with the next
free number. Take the reasons from the issue, the pull request and me. If they do not
say why, ask me. Do not make up a reason. If no record is needed, change nothing and
tell me why.
```
