---
description: Install the Prince of Space Java formatter and run it with Gradle, Maven, Spotless, IntelliJ, VS Code or the command line.
---

# Get started

Prince of Space tidies up the layout of your Java code: indentation, line breaks and wrapping of long lines. This page shows how to install it and run it for the first time.

Pick the one that matches how you work. You only need one.

| You want to | Use |
|-------------|-----|
| Format as part of a Gradle build | [Spotless with Gradle](#spotless-with-gradle) |
| Format as part of a Maven build | [Spotless with Maven](#spotless-with-maven) |
| Format while you edit | [IntelliJ IDEA](#intellij-idea) or [VS Code](#vs-code) |
| Format on save in Neovim, Vim, Helix, Emacs or Sublime Text | [Editor Setup](editor-setup.md) |
| Format files from a terminal | [Command line](#command-line) |
| Call the formatter from your own Java code | [Library](#library) |

You need Java 17 or newer to run the formatter.

The formatter reads your code as Java 17. If you use newer Java syntax, set your version, for example 21: `javaLanguageLevel(21)` in Spotless with Gradle, `<javaLanguageLevel>21</javaLanguageLevel>` inside `<princeOfSpace>` in Spotless with Maven, `--java-version 21` on the command line, `princeOfSpace.javaVersion` in VS Code settings, or `.javaLanguageLevel(JavaLanguageLevel.of(21))` on `FormatterConfig.builder()` in the library. The IntelliJ plugin uses your project's Java level unless you change that.

## Spotless with Gradle

[Spotless](https://github.com/diffplug/spotless) is a build plugin that runs formatters. Add this to `build.gradle.kts`. If the file already has a `plugins` or `repositories` block, add the lines to it.

--8<-- "README.md:spotless-gradle"

Run `./gradlew spotlessApply` to format your code. `./gradlew spotlessCheck` reports files that need formatting without changing them.

## Spotless with Maven

[Spotless](https://github.com/diffplug/spotless) is a build plugin that runs formatters. Add it inside `<build><plugins>` in `pom.xml`.

--8<-- "README.md:spotless-maven"

Run `mvn spotless:apply` to format your code. `mvn spotless:check` reports files that need formatting without changing them.

## IntelliJ IDEA

--8<-- "README.md:intellij"

## VS Code

--8<-- "README.md:vscode"

## Command line

--8<-- "README.md:cli"

To check files without changing them, add `--check`. Run the JAR with `--help` to see every option.

## Library

Add the dependency with Gradle:

--8<-- "README.md:library-gradle"

Or with Maven, using the same Java code:

--8<-- "README.md:library-maven"

## Next

- [Formatting Rules](formatting-rules.md): the seven settings, with examples.
- [Output Showcase](output-showcase.md): the same code under different settings.
- [Older Releases](older-releases.md): if your Spotless version is older than the ones above.
