# Prince of Space

> **Project move:** Prince of Space has moved to [space-format/prince-of-space](https://github.com/space-format/prince-of-space). The [documentation](https://space-format.github.io/prince-of-space/) has moved too. Maven coordinates changed to the `io.github.space-format.prince-of-space` group in 2.4.2; versions 2.0.0 through 2.4.1 remain available under `io.github.agustafson.princeofspace`, and 1.5.0 and earlier under `io.github.agustafson` (see [docs/older-releases.md](docs/older-releases.md)).

<img src="docs/images/readme-card.png" alt="The Prince of Space, a masked hero in a white helmet with a star, a scarf and a cape, above the words PRINCE of SPACE" align="right" width="140">

[![Maven Central](https://img.shields.io/maven-central/v/io.github.space-format.prince-of-space/prince-of-space-core.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.space-format.prince-of-space/prince-of-space-core)
[![CI](https://github.com/space-format/prince-of-space/actions/workflows/ci.yml/badge.svg)](https://github.com/space-format/prince-of-space/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

A simple, configurable Java code formatter which produces well-arranged code. ([`io.github.space-format.prince-of-space`](https://central.sonatype.com/namespace/io.github.space-format.prince-of-space)).

> *Named after the hilariously bad 1959 Japanese sci-fi film featured in [Mystery Science Theater 3000](https://www.imdb.com/title/tt0094517/) — specifically [Season 8, Episode 16](https://mst3k.fandom.com/wiki/MST3K_816_-_Prince_of_Space).

> "I have no powers, but I can skip reasonably well".

## Why another formatter?

Java is almost unique among mainstream languages in having no agreed-upon default formatter. JavaScript has [Prettier](https://prettier.io/). Kotlin has [ktlint](https://pinterest.github.io/ktlint/). Go ships `gofmt` in the standard toolchain. Java has… bike-shedding arguments.

The existing options don't fill the gap well. See here for a good summary: https://jqno.nl/post/2024/08/24/why-are-there-no-decent-code-formatters-for-java/. Google-java-format is completely unconfigurable, and its love of double-indenting produces code which can be difficult to read. The Eclipse and IntelliJ built-in formatters offer hundreds of knobs, which sounds like flexibility but in practice means every team configures them differently and the "formatter" becomes another source of style debates rather than the end of them.

Prince of Space takes its philosophy from Prettier and ktlint: strong, readable defaults with just enough configuration to resolve the handful of things teams genuinely disagree about. Minimal options with sensible defaults.

## Features

- **7 configuration options** covering indentation, line length, wrapping, and trailing commas
- **Single-threshold line length** — one `lineLength` target keeps wrapping predictable and the configuration surface small
- **Idempotent (fixed-point output)** — once formatted, running the formatter again makes no further edits (`format(format(x)) == format(x)`). The default engine **converges** internally (repeat passes until stable within a budget) so one call usually suffices; see Rule 1 in [`docs/canonical-formatting-rules.md`](docs/canonical-formatting-rules.md).
- **Java 8 through 25+** — parses any Java language level; runs on JDK 17+
- **Multiple integrations** — library API, CLI, Spotless plugin, IntelliJ plugin, VS Code extension

## Configuration

Prince of Space is configured with seven options. See **[docs/formatting-rules.md](docs/formatting-rules.md)** for the full reference, worked examples, and the parts of formatting that are not configurable.

| Option | Default | Description |
|--------|---------|-------------|
| `wrapStyle` | `balanced` | `wide`, `balanced`, or `narrow` wrapping |
| `indentStyle` | `spaces` | `spaces` or `tabs` |
| `indentSize` | `4` | Units per indent level (spaces or tabs) |
| `lineLength` | `120` | Target line width; wrapping is triggered here |
| `closingParenOnNewLine` | `true` | Closing `)` on its own line when args wrap |
| `trailingCommas` | `false` | Trailing commas in multi-line enums/arrays |
| `javaLanguageLevel` | `17` | Java syntax level accepted by the parser |

Numeric and enum defaults match the public `FormatterConfig.DEFAULT_*` constants in source (single source of truth).

## Quick Start

### Library (Gradle)

<!-- --8<-- [start:library-gradle] -->
```kotlin
dependencies {
    implementation("io.github.space-format.prince-of-space:prince-of-space-core:2.4.2")
}
```

```java
import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;

Formatter formatter = new Formatter(FormatterConfig.defaults());
String formatted = formatter.format(sourceCode);
```
<!-- --8<-- [end:library-gradle] -->

### Library (Maven)

<!-- --8<-- [start:library-maven] -->
```xml
<dependency>
    <groupId>io.github.space-format.prince-of-space</groupId>
    <artifactId>prince-of-space-core</artifactId>
    <version>2.4.2</version>
</dependency>
```
<!-- --8<-- [end:library-maven] -->

### Spotless (Gradle)

<!-- --8<-- [start:spotless-gradle] -->
As of [Spotless Gradle plugin 8.9.0](https://github.com/diffplug/spotless/releases/tag/gradle%2F8.9.0), `princeOfSpace()` is a built-in Spotless step — no extra classpath wiring required:

The block below is for `build.gradle.kts`. In a Groovy `build.gradle`, replace the line `java` inside `plugins` with `id 'java'`.

```kotlin
plugins {
    java
    id("com.diffplug.spotless") version "8.9.0"
}

repositories {
    mavenCentral()
}

spotless {
    java {
        target("src/**/*.java")
        princeOfSpace("2.4.2")
            .indentSize(4)
            .lineLength(120)
        // Also available, chained the same way: .wrapStyle("BALANCED"), .closingParenOnNewLine(true),
        // .trailingCommas(false), .javaLanguageLevel(17)
    }
}
```

See the [Spotless Gradle plugin README](https://github.com/diffplug/spotless/tree/main/plugin-gradle#prince-of-space) for the full option list.
<!-- --8<-- [end:spotless-gradle] -->

### Spotless (Maven)

<!-- --8<-- [start:spotless-maven] -->
As of [Spotless Maven plugin 3.9.0](https://github.com/diffplug/spotless/releases/tag/maven%2F3.9.0), `<princeOfSpace>` is a built-in `spotless-maven-plugin` step:

```xml
<plugin>
  <groupId>com.diffplug.spotless</groupId>
  <artifactId>spotless-maven-plugin</artifactId>
  <version>3.9.0</version>
  <configuration>
    <java>
      <princeOfSpace>
        <version>2.4.2</version>
      </princeOfSpace>
    </java>
  </configuration>
</plugin>
```

See the [Spotless Maven plugin README](https://github.com/diffplug/spotless/tree/main/plugin-maven#prince-of-space) for the full option list.
<!-- --8<-- [end:spotless-maven] -->

The built-in Gradle and Maven steps of Spotless releases without [the fix](https://github.com/diffplug/spotless/pull/3253) resolve Prince of Space from `io.github.agustafson.princeofspace`. So that you can use new releases without upgrading Spotless, Prince of Space releases from 2.4.2 on also publish a Maven relocation (redirect) under that group until the redirects end. A redirect is published separately after each release, so it can arrive later than the release itself.

**Redirects end three months after Spotless releases the fix** in both its Gradle and Maven plugins. Prince of Space versions released after that get no redirect, so upgrade Spotless before then. Redirects already published keep working. Gradle follows a redirect without any warning, so your build will not tell you that it relies on one. See [Maven coordinates before 2.4.2](docs/older-releases.md#maven-coordinates-before-242).

> On an older Spotless plugin (Gradle before 8.9.0, Maven before 3.9.0) or the old VS Code extension ID? See [docs/older-releases.md](docs/older-releases.md).

## Other integrations

### CLI

<!-- --8<-- [start:cli] -->
You need Java 17 or newer. Download [prince-of-space-cli-2.4.2.jar](https://github.com/space-format/prince-of-space/releases/download/v2.4.2/prince-of-space-cli-2.4.2.jar), then format one file, or every `.java` file under a folder:

```bash
java -jar prince-of-space-cli-2.4.2.jar Example.java
java -jar prince-of-space-cli-2.4.2.jar -r src
```
<!-- --8<-- [end:cli] -->

To build the CLI from source instead:

```bash
./gradlew :cli:shadowJar
java -jar modules/cli/build/libs/prince-of-space-cli-*.jar --help
```

Pass extensionless files starting with `#!` or `///` as explicit file paths. Directory inputs select `.java` files.
The formatter preserves a `#!` header on the first line and formats the Java body.
Marked files must contain Java source; invalid Java or non-UTF-8 content produces an error without changing the file.

Common flags:

| Flag | Description |
|------|-------------|
| `--check` | Exit 1 if any file would change (no writes) |
| `--stdin` | Read from stdin, write to stdout |
| `--java-version N` | Java language level (8, 11, 17, 21, 25, etc.) |
| `-r` | Recurse into directories |
| `-v` | Verbose progress on stderr |
| `--language-server` | Stay running and format for an editor |

With `--language-server` the same JAR is a language server that only formats Java, so an editor can format on save without starting Java each time. See [docs/language-server.md](docs/language-server.md) for its settings and a Neovim example.

To format on save in Neovim, Vim, Helix, Emacs or Sublime Text with the released CLI, see [Format on save in your editor](https://space-format.github.io/prince-of-space/editor-setup/).

### IntelliJ Plugin

<!-- --8<-- [start:intellij] -->
The plugin is not on JetBrains Marketplace, so you install it from a file. It needs IntelliJ IDEA 2023.3 or newer.

1. Download [intellij-plugin-2.4.2.zip](https://github.com/space-format/prince-of-space/releases/download/v2.4.2/intellij-plugin-2.4.2.zip). Do not unzip it.
2. In IntelliJ IDEA, open **Settings > Plugins**, click the gear icon, choose **Install Plugin from Disk...** and pick the ZIP.
3. Restart the IDE if it asks you to.
4. Open a Java file and choose **Code > Reformat with Prince of Space...**

**Settings > Tools > Prince of Space** — configure all 7 options, and choose a fixed Java level or inherit from the module. The plugin also formats Java files when you save them. To stop that, untick **Run Prince of Space formatter when saving Java files** there; you make that choice in each project.
<!-- --8<-- [end:intellij] -->

To build the plugin from source instead:

```bash
./gradlew :intellij-plugin:runIde      # develop
./gradlew :intellij-plugin:buildPlugin  # package
```

### VS Code Extension

<!-- --8<-- [start:vscode] -->
The extension is not on the Visual Studio Marketplace, so you install it from a file. It needs VS Code 1.116 or newer and Java 17 or newer.

1. Download [prince-of-space-vscode-2.4.2.vsix](https://github.com/space-format/prince-of-space/releases/download/v2.4.2/prince-of-space-vscode-2.4.2.vsix) and [prince-of-space-cli-2.4.2.jar](https://github.com/space-format/prince-of-space/releases/download/v2.4.2/prince-of-space-cli-2.4.2.jar). The extension runs the JAR, so keep it somewhere permanent.
2. In VS Code, open the **Extensions** view, open its **...** menu, choose **Install from VSIX...** and pick the VSIX.
3. Open **Settings**, search for `princeOfSpace.cliJar` and enter the full path to the JAR.
4. Open a Java file and run **Prince of Space: Format Document** from the Command Palette.
<!-- --8<-- [end:vscode] -->

The `modules/vscode-extension/` directory contains a TypeScript extension that registers a Java formatting provider. It delegates to the CLI shadow JAR, resolving `modules/cli/build/libs/prince-of-space-cli-*.jar` from the workspace unless `princeOfSpace.cliJar` is set. See the [extension README](modules/vscode-extension/README.md) for setup and settings.

## API

The public API consists of four types:

| Type | Description |
|------|-------------|
| `Formatter` | Entry point — `format(String)` throws on failure, `formatResult(String)` returns a sealed result |
| `FormatterConfig` | Immutable record with builder for all 7 options + language level |
| `FormatResult` | Sealed interface: `Success` or `Failure` (`ParseFailure`, `EmptyCompilationUnit`) |
| `FormatterException` | Thrown by `Formatter.format()` on parse or pipeline failure |

Supporting value types: `IndentStyle`, `WrapStyle`, `JavaLanguageLevel`.

### Strict default vs fast single-pass (`Formatter` overload)

`new Formatter(FormatterConfig)` runs the engine until output **converges** (fixed point within `prince.maxConvergencePasses`), which is what makes **Rule 1** idempotency hold for normal use.

`new Formatter(FormatterConfig, boolean fastSinglePass)` with `fastSinglePass=true` performs **one** parse→print pass — useful for throughput benchmarks (`:formatter-benchmark`) comparing against other single-invocation JVM formatters. It is **not** a second public configuration knob alongside the seven formatting options: exposing “fast” in `FormatterConfig`, Spotless, or IDE plugins would tempt integrations to ship non-fixed-point output for speed. Prefer keeping fast mode for experiments and advanced callers who accept that tradeoff (see TDR-026 in [`docs/technical-decision-register.md`](docs/technical-decision-register.md)).

### Non-throwing API

```java
FormatResult result = formatter.formatResult(sourceCode);
if (result instanceof FormatResult.Success success) {
    System.out.println(success.formattedSource());
} else if (result instanceof FormatResult.ParseFailure failure) {
    System.err.println(failure.message());
}
```

## Artifacts (Maven Central)

Group ID: **`io.github.space-format.prince-of-space`**. Published versions appear on [Maven Central](https://central.sonatype.com/namespace/io.github.space-format.prince-of-space). Versions 2.0.0 through 2.4.1 are under the previous group, `io.github.agustafson.princeofspace`, and 1.5.0 and earlier under `io.github.agustafson`; see [docs/older-releases.md](docs/older-releases.md). Quick Start coordinates are synced from **`readmeMavenCoordinatesGroup`** and **`readmeMavenCoordinatesVersion`** in `gradle.properties` (the latest Central release; run `./gradlew syncReadmeVersions` after changing them). The two built-in Spotless examples follow **`readmeSpotlessBuiltInVersion`** instead, which releases do not change. Development builds use `group=` and `version=` in the same file and do not appear in README snippets.

| Artifact | Coordinate | When to use |
|----------|------------|-------------|
| `prince-of-space-core` | `io.github.space-format.prince-of-space:prince-of-space-core:2.4.2` | Default — small footprint; JavaParser + SLF4J as normal transitives |
| `prince-of-space-bundled` | `io.github.space-format.prince-of-space:prince-of-space-bundled:2.4.2` | Single fat JAR, dependencies relocated — no classpath clashes |
| `prince-of-space-spotless` | `io.github.space-format.prince-of-space:prince-of-space-spotless:2.4.2` | Spotless `FormatterStep` (`PrinceOfSpaceStep`) for **Gradle only** — for Spotless Gradle plugin versions older than 8.9.0, or programmatic `FormatterConfig` composition; see [docs/older-releases.md](docs/older-releases.md). Not usable from Maven POM configuration. |
| `prince-of-space-cli` | `io.github.space-format.prince-of-space:prince-of-space-cli:2.4.2` | Self-contained CLI jar (`java -jar ... --stdin`); used by the `nativeCmd` fallback for Spotless Maven plugin versions older than 3.9.0 (see [docs/older-releases.md](docs/older-releases.md)). Same artifact is also attached to [GitHub Releases](https://github.com/space-format/prince-of-space/releases) |

## Examples

The `examples/` directory is the best way to evaluate how options affect real output:

- **`examples/scenarios/java<level>/<number>-<name>/`** - one folder per scenario: constructors, method chains, lambdas, binary operators, generics, switch expressions, records, sealed types, text blocks, and more. A scenario is stored once, under the first Java release that has what it shows.
- In each folder, **`input.java`** is the unformatted source and **`output/<config>.java`** the formatted output for each combination of `wrapStyle` and `closingParenOnNewLine`. Identical outputs are symbolic links, and `output/java<M>/` holds the few that differ at a later Java level. See [docs/showroom-scenarios.md](docs/showroom-scenarios.md).

Open the **[published interactive comparator](https://space-format.github.io/prince-of-space/compare.html)** for a side-by-side diff: choose a Java level, then pick any two outputs on the left and right - Prince of Space configurations **or** Google Java Format AOSP, Eclipse JDT, Palantir Java Format AOSP or Prettier with prettier-plugin-java (run via [Spotless](https://github.com/diffplug/spotless)). To build the page locally, run `./gradlew generateCompareHtml` (needs Node with npm) and open `build/compare.html`. Neither the page nor the external formatter outputs are committed to git; the CI `Comparison page` job uploads the page on pull requests and the Pages workflow publishes it. For a narrated walkthrough focused on Prince of Space options, see **[docs/output-showcase.md](docs/output-showcase.md)**.

## Non-goals

- Organisation of Java imports (delegated to Spotless)
- First-party Maven/Gradle plugins — Spotless itself ships `princeOfSpace()` as a built-in step (Gradle plugin 8.9.0+, Maven plugin 3.9.0+; see "Spotless (Gradle)" / "Spotless (Maven)" above), so this project doesn't maintain a separate one
- Type resolution (not needed for formatting)

## Performance (Spring Framework)

On this corpus, **strict** (fixed-point) Prince of Space is slower than Eclipse JDT and somewhat slower than Google Java Format and Palantir; **fast** single-pass is in the same ballpark as those JVM formatters. The default engine prioritises idempotency (Rule 1) over raw throughput. In practice, Spotless typically formats only changed files, which keeps wall time small.

<!-- sync:perf:start -->

_Auto-generated from [`docs/perf-results/spring-framework.md`](docs/perf-results/spring-framework.md) — do not edit between markers; run `./gradlew refreshSpringBenchmarkReadme` or CI._

Throughput on the [Spring Framework](https://github.com/spring-projects/spring-framework) corpus (**fd5c962**, **9278** files, same path filters as the external eval harness). **Avg ms / file** is total JVM wall time for the run divided by file count. Each JVM formatter runs in one process with warmup; JVM: **21.0.13.1+2-LTS**

Prince of Space uses `FormatterConfig.defaults()` (line length **120**, wrap **BALANCED**, Java language level **17**). Google Java Format and Palantir Java Format use **AOSP** style to align with the comparison page's Spotless outputs. Eclipse JDT uses Spotless `eclipse()` defaults (`:external-compare`).

## Results

| Formatter | Avg ms / file | Failures |
|-----------|-----------------|----------|
| Prince of Space (strict, fixed-point) | 4.24 | 0 |
| Prince of Space (fast, single pass) | 1.78 | 0 |
| Google Java Format (AOSP) | 2.19 | 0 |
| Palantir Java Format (AOSP) | 1.67 | 0 |
| Eclipse JDT (Spotless default) | 1.42 | 0 |

Full detail and regeneration: `./gradlew :formatter-benchmark:run` with `PRINCE_BENCH_ROOT` pointing at a checkout. _Prettier throughput leg skipped in this run (`PRINCE_BENCH_SKIP_PRETTIER=true`)._ Eclipse JDT uses the same Spotless `eclipse()` stack as the comparison page ([`modules/external-compare`](modules/external-compare/build.gradle.kts)) (Equo P2 + Maven Central on first run).

_Report date: **2027-01-02**._

<!-- sync:perf:end -->

## Building from source

Requires JDK 21+. Published bytecode targets Java 17 via `--release 17`. The checkout must support symbolic links: on Windows, turn on Developer Mode and clone with `git clone -c core.symlinks=true`.

```bash
./gradlew build                # full build: compile, test, Spotless, Checkstyle, SpotBugs
./gradlew :core:test           # fast feedback loop for core changes
```

See [docs/contributing.md](docs/contributing.md) for commit conventions and PR requirements.

## Documentation

See **[docs/index.md](docs/index.md)** for a full index. Key documents:

| Document | Contents |
|----------|----------|
| [docs/architecture.md](docs/architecture.md) | Package layout, coding conventions, module structure |
| [docs/contributing.md](docs/contributing.md) | Commit conventions, build requirements, PR checks |
| [CHANGELOG.md](CHANGELOG.md) | Release history |
| [SECURITY.md](SECURITY.md) | Vulnerability reporting |
| [docs/formatting-rules.md](docs/formatting-rules.md) | All formatting rules and configuration options |
| [docs/evaluation.md](docs/evaluation.md) | Real-world eval harness and latest results (Guava + Spring) |
| [docs/benchmarks.md](docs/benchmarks.md) | Throughput harness (`:formatter-benchmark`) and smoke timings |
| [docs/perf-results/spring-framework.md](docs/perf-results/spring-framework.md) | Latest Spring Framework corpus comparison vs other formatters |
| [docs/technical-decision-register.md](docs/technical-decision-register.md) | Architectural decision log |

## License

[Apache License 2.0](LICENSE)
