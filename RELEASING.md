# Releasing Prince of Space

The info below is the full reference detail.
To run a release jump straight here: [release process](#dry-run-verify-version-inference-without-publishing)

This document describes the full release process. The release workflow
(`.github/workflows/release.yml`) automates most steps — this file exists so that
a human or agent can understand, verify, and if necessary recover from any step.

## Maven coordinate migration

The move to the organization-owned Maven namespace changes the Maven `groupId`
once. Artifacts are never published to both groups; the old group only receives
POM-only [relocations](#old-group-redirects).

1. Before transferring the repository, publish the final patch under
   `io.github.agustafson.princeofspace`.
2. Transfer the repository to the organization, then merge the single-group
   migration change. It updates the Gradle `group`, publication metadata, and
   release workflow to `io.github.space-format.prince-of-space`. Keep Java
   packages under `io.princeofspace.*` unchanged.
3. Verify the new namespace in Sonatype Central, then publish the first release
   under the new group only. Do not publish until the migration change is merged
   and the namespace is verified.
4. After the new artifacts are available on Maven Central, publish one POM-only
   release under the old group with relocation entries pointing to the new group,
   as described under [Old-group redirects](#old-group-redirects). Existing
   published versions are not rewritten.

Obtain the required maintainer approval separately for each transfer and release.

## Old-group redirects

Released Spotless versions resolve the built-in Prince of Space step only from
`io.github.agustafson.princeofspace`. A relocation covers one exact version, so
each new release needs its own, until three months after Spotless has released
[the coordinate fix](https://github.com/diffplug/spotless/pull/3253) in both its
Gradle and Maven plugins. The `2.4.2` relocations are already published. After the
end date, publish no more and remove the relocation workflow and its build code;
relocations already on Maven Central stay.

After a release, wait until its new-group artifacts are on Maven Central, then
start a dry run:

1. Open **Actions → Relocation POM release** and click **Run workflow**.
2. Select `main` and enter the released version, for example `2.4.3`.
3. Leave **Dry run** checked, then click **Run workflow** to dispatch it.

The dry run confirms all four new-group POMs and JARs are available and the corresponding
old-group paths are absent, then stages and validates the four relocation POMs. It does
not sign or publish them. Its publish job names the `release` environment for both run types,
so a dry run also waits for a reviewer's approval; the checked input still keeps signing and
publication steps disabled.

Only one redirect run goes at a time, and a run waiting for approval holds up the next one,
so cancel a run that nobody is going to approve.

A real run publishes, so it waits for its own approval: repeat the dispatch on `main` with
the same version, clear **Dry run**, click **Run workflow**, and have a reviewer approve the
[`release` environment](#5-create-the-release-github-actions-environment). The publish job then signs and bundles only the
old-group POMs, submits them to Sonatype Central, and does not create a tag, GitHub
Release, binaries, or a snapshot-version commit. `SONATYPE_CENTRAL_TOKEN` must belong
to an account authorized for the old Maven group; keep that right until the end date.

A real run logs its Central deployment ID after upload. If it then fails or times out,
check that deployment's state at <https://central.sonatype.com/publishing/deployments>
before dispatching again, because the workflow cannot see a deployment that has not
reached Maven Central:

- `PENDING`, `VALIDATING` or `PUBLISHING`: wait and check again.
- `VALIDATED`: publish it, if the approval to publish still covers it, or drop it.
- `FAILED`: drop it, fix the cause, then dispatch again.
- `PUBLISHED`: do not dispatch again.

If the upload step itself fails, no ID may be logged: look on that page for a new
`old-group-redirects-<version>` deployment before running again. GitHub's **Re-run**
button uploads again, just like a new dispatch.

A local, no-signing dry run is:

```bash
./gradlew stageRelocationPoms verifyRelocationPoms -PrelocationVersion=2.4.3
```

After a real relocation release, verify that old-coordinate consumers resolve the
matching new-group artifacts. Maven prints a relocation warning; Gradle does not.

## Prerequisites (one-time setup)

### 1. Register a Sonatype Central Portal account

Go to <https://central.sonatype.com> and sign in with an account authorized to publish
the group used for the release. Before migration, the group is
`io.github.agustafson.princeofspace`; after the single-group migration change, it is
`io.github.space-format.prince-of-space`. Verify the new namespace before its first
publication, and do not assume one account token can publish both groups.

After verification, generate a **User Token** (account → Generate User Token). Store
the token — it is the value for `SONATYPE_CENTRAL_TOKEN`.

### 3. Generate a GPG signing key

```bash
gpg --full-generate-key   # RSA, 4096 bits, no expiry recommended for CI
gpg --list-secret-keys --keyid-format LONG
# Note the KEY_ID (e.g. 3AA5C34371567BD2)

# Publish the *public* key so Maven Central validation can resolve it (required).
# If this step is skipped, Central reports that signatures are invalid and the key
# fingerprint cannot be found on a public keyserver.
#
# Prefer HKPS (HTTPS, port 443). Plain `hkp://…` often hangs when port 11371 is blocked
# or the keyserver is slow; see troubleshooting below if send-keys stalls.
gpg --keyserver hkps://keys.openpgp.org:443 --send-keys KEY_ID
gpg --armor --export-secret-keys KEY_ID > private.key
```

Store the contents of `private.key` as the `GPG_PRIVATE_KEY` secret, and the passphrase
you chose as `GPG_PASSPHRASE`. Delete `private.key` from disk after uploading.

To confirm the public key is visible before a release:

```bash
gpg --keyserver hkps://keys.openpgp.org:443 --receive-keys KEY_ID   # should import OK
```

**If `--send-keys` hangs:** add a timeout (`--keyserver-options timeout=20`), or use the
**web upload** at [keys.openpgp.org/upload](https://keys.openpgp.org/upload) (often
simplest): `gpg --armor --export KEY_ID`, paste, submit — no keyserver or `dirmngr`
involved.

**If `gpgconf --kill dirmngr` also hangs:** `gpgconf` is waiting on the same stuck
daemon — use `ps aux | grep dirmngr` / `grep gpg-agent`, then `kill -9` those PIDs (or
`killall -9 dirmngr gpg-agent` on macOS). Socket files under `~/.gnupg/S.*` can be
removed only **after** the processes are dead; GnuPG will recreate them on next use.
Then retry HKPS `send-keys`, or prefer web upload and skip keyservers entirely.

If `keys.openpgp.org` requires it, confirm the email address on the key through their UI.
Keyserver propagation can take minutes to hours; retry validation in the Central Portal
after publishing.

### 4. Add the secrets

The three publishing values are secrets of the `release` environment
([step 5](#5-create-the-release-github-actions-environment)), so create it first. Do not add
them as repository secrets: GitHub passes those to a workflow on any pushed branch.

In GitHub: **Settings → Environments → release → Add environment secret**

| Secret name            | Value                                          |
|------------------------|------------------------------------------------|
| `SONATYPE_CENTRAL_TOKEN` | Bearer token from central.sonatype.com       |
| `GPG_PRIVATE_KEY`      | Armored GPG private key (`--armor --export-secret-keys`) |
| `GPG_PASSPHRASE`       | Passphrase for the GPG key                    |

The push token is a repository secret:
**Settings → Secrets and variables → Actions → New repository secret**

| Secret name            | Value                                          |
|------------------------|------------------------------------------------|
| `GH_ACTIONS_PUSH_TOKEN` (recommended) | Fine-grained PAT with **Contents: Read and write** on this repo. Used for the tag, pushing the post-release chore commit that bumps `gradle.properties` / README / `CHANGELOG.md`, and for `gh release`. If unset, the default `GITHUB_TOKEN` is used and **branch protection may block the push** — add the PAT or allow Actions to bypass protection. |

Paste the token **without a trailing newline** (some editors add one). A stray newline can make `gh` fail against the GraphQL API with `invalid header field value for "Authorization"`; the release workflow strips CR/LF defensively.

### 5. Create the `release` GitHub Actions environment

In **Settings → Environments**, create an environment named `release` with:

- **Required reviewers:** `agustafson` and `bric3`. One approval is enough. Leave
  **Prevent self-review** off, so that a reviewer can approve their own run.
- **Allow administrators to bypass configured protection rules:** off.
- **Deployment branches and tags:** **Selected branches and tags**, with the branch `main` only.

Every run of the **Release** and **Relocation POM release** workflows, dry runs included,
then waits until a reviewer opens it and approves it under **Review deployments**. Check the
commit the page names before approving. GitHub fails a run left unapproved for 30 days.
A dry run waiting for approval may hold up a later run of the same version, so cancel a run
that nobody is going to approve.
Repository administrators can still change these rules.

### How the release workflows keep build tools away from the key

Both workflows split into a job that builds and a job that signs:

- **Build** names no environment and gets no release credentials. Gradle, npm, the Nyx
  container and every third-party action run here, before anyone approves. It hands the
  finished, unsigned files on as a workflow artifact with their SHA-256 checksums.
- **Sign and publish** names the `release` environment and waits for approval. It fetches
  the files with the runner's own `gh`, checks the checksums and the exact list of files,
  signs each Maven file with `gpg` (detached, armored) and uploads with `curl`. The
  **Release** workflow then makes the tag and GitHub Release; **Relocation POM release**
  makes neither.

Never add a `uses:` step, Gradle, npm or a container to a job that names the `release`
environment. Put such work in a job without release credentials, as the **Release**
workflow's last job does for the changelog and README commit.

The signing job does not prove that a build tool left the files alone; it keeps the tool
from reading the key.

---

## Release checklist

Before triggering the workflow, verify:

- [ ] `main` branch CI is green (`./gradlew build` passes locally or via Actions)
- [ ] The most recent **External eval** workflow run on `main` is green (smoke job).
      A full-matrix eval re-runs as part of the release workflow itself (see below);
      a green smoke run on `main` is a quick pre-flight signal.
- [ ] Commits/PR titles since the last release follow Conventional Commits so Nyx can generate accurate changelog entries
- [ ] All commits since the last tag follow [Conventional Commits](https://www.conventionalcommits.org/)
      so Nyx can derive the correct next version:
    - `feat:` → minor bump (`0.1.x` → `0.2.0`)
    - `fix:` → patch bump (`0.1.0` → `0.1.1`)
    - `feat!:` or `BREAKING CHANGE:` in footer → major bump

---

## External eval gate (mandatory)

The release workflow runs the **full eval matrix** (3 line lengths × 3 wrap styles
per **Spring Framework** and **Guava**) as **parallel jobs** (one corpus × line length
× wrap style per runner). The build job declares `needs: external-eval` and the publish job
needs the build, so a failure in any matrix leg blocks the entire release — including dry runs.

The eval hard-asserts:

- **Zero parse errors** across every formatted file in every config.
- **Zero idempotency failures** — `format(format(x)) == format(x)` everywhere, including
  convergence within the engine's default 12-pass budget (tune with `prince.maxConvergencePasses` if needed).

Over-long line warnings remain informational and do **not** fail the gate.

If the gate fails:

1. Open the failed run in GitHub Actions and download the
   **`release-eval-report-<corpus>-<line_length>-<wrap_style>-<sha>`** artifact for the
   Markdown report (same format as `docs/eval-results/<date>-<corpus>.md` in CI).
2. Reproduce locally with the failing corpus and the same **line length** and **wrap style**
   as the failed job (writes `docs/eval-results/$(date +%F)-<slug>.md`):
   ```bash
   git clone --depth=1 https://github.com/spring-projects/spring-framework /tmp/eval/spring-framework
   git clone --depth=1 https://github.com/google/guava /tmp/eval/guava
   PRINCE_EVAL_LINE_LENGTH=120 PRINCE_EVAL_WRAP_STYLE=WIDE \
   PRINCE_EVAL_ROOTS=/tmp/eval/spring-framework PRINCE_EVAL_REPORT_SLUG=spring-framework \
     PRINCE_EVAL_REPORT_DIR="$(pwd)/docs/eval-results" \
     ./gradlew :core:evalTest
   ```
3. Fix the formatter (or knowingly accept and document the breakage), commit, then
   re-trigger the release workflow.

This gate exists because a regression that breaks a real-world codebase is far more
expensive than a delayed release. **Do not bypass it.** If you must ship without a
green eval (e.g. the corpora are temporarily unavailable), open a tracking issue,
disable the gate via PR with explicit review, and re-enable it in the same release.

---

## Triggering a release

Release version inference runs **Nyx** in CI: it reads the latest `v*` tag and commit
messages since that tag (same bump rules as the table below). To preview locally, run Nyx
from Docker:

```bash
docker run --rm -v "$(pwd):/repo" -w /repo mooltiverse/nyx:3.2.0 --summary infer --configuration-file=.nyx.yml
```

Ensure tags are fetched first (`git fetch --tags`). Or trigger a workflow **dry run** and
read the log.

You can **override** the version with the workflow input **`release_version`** (e.g. `0.2.0`)
when you need to ship without conventional commits or to correct a mistake.

### Dry run (verify version inference without publishing)

1. Go to **Actions → Release → Run workflow**
2. Check **"Dry run"**
3. Click **Run workflow**
4. After the external eval jobs and the build job pass, a reviewer approves the
   [`release` environment](#5-create-the-release-github-actions-environment) under **Review deployments**

The workflow will infer the version, run the same **tests and builds** as a full release
(including the CLI shadow JAR, IntelliJ plugin distribution, and VS Code `.vsix`), extract
the **release notes** from `CHANGELOG.md` for the inferred version, and print them in the
build job log (collapsible **“Release notes …”** group). The **Sign and publish** job then
signs with the real key and lists the release assets, Maven files and signatures. It will
**not** upload to Sonatype, publish to Maven Central, push a git tag, create a GitHub Release,
or push the post-release snapshot commit. Check the logs for the version, notes, file lists
and any packaging failures before running a full release.

### Full release

1. Go to **Actions → Release → Run workflow**
2. Leave **"Dry run"** unchecked
3. Click **Run workflow**
4. After the external eval jobs and the build job pass, a reviewer approves the
   [`release` environment](#5-create-the-release-github-actions-environment) under **Review deployments**

The workflow will:

1. Infer the next version from git tags + conventional commits (see below)
2. Run the full test suite
3. Build all artifacts (`core`, `spotless`, `core-bundled`, `cli`), unsigned, into the local staging directory
4. Build downloadable assets: CLI shadow JAR, IntelliJ plugin ZIP, VS Code `.vsix` (VS Code `package.json` version is set in CI to match the release). The `.vsix` includes the CLI JAR built by this run, so its users do not download the JAR; the standalone JAR stays a release asset for command-line use and for overriding the included one. **This runs before any Sonatype upload** so a failed IDE or VS Code build does not leave Maven Central already published without matching release assets.
5. After approval, GPG-sign the Maven files, bundle them and upload to Sonatype Central Portal
6. Poll until the bundle is **VALIDATED** (checksums, signatures, POM requirements)
7. Publish the deployment (artifacts available on Maven Central within ~15 minutes)
8. Push a `vX.Y.Z` git tag, create a GitHub Release using Nyx-generated release notes, and attach those three files
9. In a job without release credentials, commit Nyx-generated `CHANGELOG.md` updates, bump `gradle.properties` `version=` to the next patch `-SNAPSHOT`, set **`readmeMavenCoordinatesGroup=`** to the configured project group and **`readmeMavenCoordinatesVersion=`** to the version just shipped to Central, run `syncReadmeVersions`, and push (best-effort; warns on branch protection)

**Then publish the old-group redirects.** Until the [redirect end date](#old-group-redirects),
wait for the new artifacts to appear on Maven Central and run the separate
**Relocation POM release** workflow for the version. That run waits for its own approval of the
`release` environment.

Publishing the IntelliJ plugin to the **JetBrains Marketplace** and the VS Code extension to the **Visual Studio Marketplace** / Open VSX is still **manual** unless you add separate publishing steps and credentials.

---

## Version inference rules (Nyx)

**Source of truth is git**, not `gradle.properties` or Maven Central. Nyx inspects `vX.Y.Z`
tags and commit messages after the latest matching tag. If there are no matching bump-worthy
commits, the inferred version can equal the latest tag and the workflow fails.

The release workflow checks out with **`fetch-depth: 0`** and **`fetch-tags: true`** so tags
and history are present. If **no `v*` tags** exist yet, Nyx uses **`0.1.0`**
(`initialVersion` in `.nyx.yml`).

The `version=` line in `gradle.properties` is a **local / non-release default** (usually
`*.*.*-SNAPSHOT` on the next patch line). The release workflow overrides it with
`ORG_GRADLE_PROJECT_version` while building a release, then **commits** a bump to the next
patch SNAPSHOT (e.g. after shipping `v0.1.0`, main gets `version=0.1.1-SNAPSHOT`). That is
**one `chore:` commit per release** — predictable churn. It does **not** drive CI
inference; **Nyx + tags + conventional commits** do.

The **`readmeMavenCoordinatesGroup=`** and **`readmeMavenCoordinatesVersion=`** lines track the
**group and version of the last Maven Central release**. `syncReadmeVersions` uses both to keep
`README.md` Quick Start copy-pastable. During the migration, the group remains the old group until
the first new-GAV release; the release workflow then sets it from the configured project group.

The two built-in Spotless examples in `README.md` (`princeOfSpace("…")` and `<princeOfSpace>`)
follow **`readmeSpotlessBuiltInVersion=`** instead. The release workflow does not change it: those
Spotless steps resolve only the old group `io.github.agustafson.princeofspace`, so raise it by hand
only to a version whose [old-group redirects](#old-group-redirects) are on Maven Central, or once
released Spotless Gradle and Maven plugins both resolve the new group.

If `git push` for that commit fails (e.g. branch protection), allow the GitHub Actions app
to push to `main` or adjust protection rules.

| Commit pattern | Version bump |
|----------------|--------------|
| `feat:` | minor (`0.1.0` → `0.2.0`) |
| `fix:`, `chore:`, `docs:`, `style:`, `refactor:`, `test:`, `ci:`, `perf:`, `build:` | patch (`0.1.0` → `0.1.1`) |
| `type!:` / `type(scope)!:` or `BREAKING CHANGE:` footer | major (`0.1.0` → `1.0.0`) |

The **highest** bump among commits since the last tag wins. If the inferred version equals
the latest `v*` tag, the workflow aborts with an error (nothing new to ship).

**More patch releases in practice** usually means **fewer `feat:` commits** mixed into the
same pre-tag range (or shipping `feat` work in its own release). **Showroom / golden** commit
conventions (when to use `fix` vs `feat` vs breaking) are documented in **`docs/contributing.md`**
(TDR-018)—including **new numbered showroom scenario → usually `feat`**, **substantive
`canonical-formatting-rules.md` change → usually `feat!`**, and small canonical tweaks with
a bugfix → `fix` or `feat`. Mis-labeling work blurs the changelog and understates the SemVer bump you intend.

---

## What is published to Maven Central

The release workflow publishes four artifacts under exactly one group, configured
by the project for the current migration stage. Before the migration change, that
is `io.github.agustafson.princeofspace`; after it, that is
`io.github.space-format.prince-of-space`. Do not configure a release to publish both
groups. Java packages remain under `io.princeofspace.*`:

| Artifact ID | Description |
|-------------|-------------|
| `prince-of-space-core` | Core library (normal POM; JavaParser + SLF4J as transitive deps) |
| `prince-of-space-spotless` | Spotless `FormatterStep` integration |
| `prince-of-space-bundled` | Shaded fat JAR with no transitive deps |
| `prince-of-space-cli` | Shaded fat JAR with a CLI entrypoint (`java -jar ... --stdin`); same jar is also attached to GitHub Releases |

Each artifact ships with a `-sources.jar`, `-javadoc.jar`, `.pom`, and `.asc` signature,
satisfying Maven Central requirements.

The IntelliJ plugin is published separately to the JetBrains Marketplace
(`./gradlew :intellij-plugin:publishPlugin`).

---

## Recovery

### Inference fails or equals the last tag (`0.1.0` again, or “nothing new to release”)

1. **Confirm the release tag exists on GitHub:** e.g. `v0.1.0` on the commit you meant to
   ship. If the workflow failed **before** “Tag release”, you may have published to
   Central without creating the tag — create it once:
   `git tag v0.1.0 <commit-sha> && git push origin v0.1.0`
2. **Ensure CI sees tags:** the release workflow uses `actions/checkout` with
   `fetch-tags: true` and full history.
3. **Ensure there are commits after that tag** with **conventional messages** (`fix:`, `feat:`,
   etc.). Reproduce locally with Nyx (Docker command above) after `git fetch --tags`.
   If you must ship without those commits, set workflow input **`release_version`**.

`gradle.properties` is **not** used for inference in CI. Optional: after each release, commit
a higher **`-SNAPSHOT`** in `gradle.properties` if you want the default local version to
reflect the “next patch line”.

### Central Portal validation failed

Check the deployment status at <https://central.sonatype.com/publishing/deployments>.
Common causes: missing signatures, malformed POM, missing sources/javadoc. Fix the
root cause, then re-run the workflow.

### A release stopped after publishing started

Just before it publishes to Maven Central, the Release workflow records its commit as
`refs/release-commits/vX.Y.Z`. From then on only a run of that commit can finish that version.

Use **Re-run failed jobs** on the run that stopped (GitHub allows this for 30 days): it signs
and uploads the files its build job already handed over. Central reports every coordinate as
`already exists`, so the run skips publishing and goes on to the tag and GitHub Release.

A run of any other commit stops:

- before signing, if the tag or the record names another commit;
- at Central validation, if Central already has the version but neither names its commit (for
  example, it was published by hand in the Portal).

In the second case, find the **Release** run on `main` that built the published files. If it can
still be re-run, create the tag `vX.Y.Z` on its commit and use **Re-run failed jobs** on that run.
The tag must be lightweight (the workflow refuses an annotated or signed tag), so create it with:

```bash
gh api repos/space-format/prince-of-space/git/refs -f ref=refs/tags/vX.Y.Z -f sha=<full commit SHA>
```

A new run cannot replace it: it builds the current `main`, refuses the latest tag's version, and
a run from a tag cannot use the `release` environment. Without such a run, automatic recovery is
not available; finish the tag and GitHub Release by hand, or release the next version.

A failed or timed-out publish request does not show that nothing was published: Central publishes
in the background. Keep the record while the outcome is uncertain, including while the deployment
is `PUBLISHING`. To release a newer commit as the same version, delete the record only when both
are true:

- in the Portal, that deployment can no longer publish (it is `FAILED`, or you dropped it while it
  was `VALIDATED`) and the version is not published;
- no run of that version is running, queued or waiting for approval.

```bash
gh api -X DELETE repos/space-format/prince-of-space/git/refs/release-commits/vX.Y.Z
```

The release workflow is retry-safe for post-publish steps: it skips tag creation/push if
`vX.Y.Z` already exists, updates an existing GitHub Release by re-uploading assets
(`--clobber`), and skips the `gradle.properties` bump commit when already at the next
snapshot.

If branch protection blocks direct pushes to `main`, the workflow logs a warning and
continues (release remains successful). In that case, apply the `gradle.properties`
`-SNAPSHOT` bump through a normal PR.

### Workflow succeeded but artifacts not on Maven Central after 30 minutes

Log in to <https://central.sonatype.com/publishing/deployments>, find the deployment,
and manually click "Publish" if it is stuck in `VALIDATED` state.

### Need to retract a release

Maven Central releases cannot be deleted, but they can be deprecated. Contact Sonatype
support. Prefer publishing a corrected patch release (`X.Y.(Z+1)`) over retraction.
