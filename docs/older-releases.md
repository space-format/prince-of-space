---
description: Set up Prince of Space with older Spotless plugins, older Maven coordinates or the old VS Code extension.
---

# Older Releases & Legacy Setup

This page covers setup for older Spotless plugins (Gradle before 8.9.0, Maven before 3.9.0), programmatic `FormatterConfig` composition, Maven coordinates for versions before 2.4.2, and upgrading from the previous VS Code extension ID. Most users should follow the [README Quick Start](https://github.com/space-format/prince-of-space#quick-start): the library and the built-in `princeOfSpace()` Spotless step.

## Maven coordinates before 2.4.2

Versions 2.4.2 and later are published under the Maven group `io.github.space-format.prince-of-space`. Versions 2.0.0 through 2.4.1 exist only under the previous group, `io.github.agustafson.princeofspace`, and 1.5.0 and earlier only under `io.github.agustafson`. They are not republished under the new one.

- To stay on 2.4.1 or earlier, use that version's group with the artifact names shown on this page and in the README. In 0.1.0, the core and Spotless artifacts are named `core` and `spotless`.
- To move to 2.4.2 or later, change the group as well as the version. From 2.4.2 on, the previous group holds only redirects: one for 2.4.2, and one for each later release until [redirects end](https://github.com/space-format/prince-of-space#spotless-maven). The built-in `princeOfSpace()` Spotless step takes only a version and, in Spotless releases without the coordinate fix, downloads from the previous group, so it reaches those versions through the redirects.

## Manual `PrinceOfSpaceStep` (pre-8.9.0 Spotless, or programmatic `FormatterConfig`)

If you're pinned to a Spotless Gradle plugin version older than 8.9.0, or want to build a `FormatterConfig` object directly instead of going through the DSL, use this project's own Spotless module:

```kotlin
import io.princeofspace.model.FormatterConfig
import io.princeofspace.spotless.PrinceOfSpaceStep

spotless {
    java {
        target("src/**/*.java")
        addStep(PrinceOfSpaceStep.create(FormatterConfig.defaults()))
    }
}
```

Put the Spotless module on the classpath where your build imports `PrinceOfSpaceStep` — for example `buildSrc` / `implementation`, or `buildscript { dependencies { classpath(...) } }` depending on your Gradle layout. Use `io.github.space-format.prince-of-space:prince-of-space-spotless:2.4.2` (pin to the version on Maven Central).

## `nativeCmd` workaround (pre-3.9.0 Spotless)

If you're pinned to a `spotless-maven-plugin` version older than 3.9.0, use Spotless's [`nativeCmd`](https://github.com/diffplug/spotless/tree/main/plugin-maven#nativecmd) generic step to shell out to the `prince-of-space-cli` shaded jar's `--stdin` mode (reads one file's content on stdin, writes the formatted result to stdout — exactly what `nativeCmd` expects). Use `maven-dependency-plugin:copy` to fetch the jar from Central first:

```xml
<build>
  <plugins>
    <plugin>
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-dependency-plugin</artifactId>
      <executions>
        <execution>
          <id>copy-prince-of-space-cli</id>
          <phase>generate-sources</phase>
          <goals><goal>copy</goal></goals>
          <configuration>
            <artifactItems>
              <artifactItem>
                <groupId>io.github.space-format.prince-of-space</groupId>
                <artifactId>prince-of-space-cli</artifactId>
                <version>2.4.2</version>
                <destFileName>prince-of-space-cli.jar</destFileName>
              </artifactItem>
            </artifactItems>
            <outputDirectory>${project.build.directory}/prince-of-space</outputDirectory>
          </configuration>
        </execution>
      </executions>
    </plugin>
    <plugin>
      <groupId>com.diffplug.spotless</groupId>
      <artifactId>spotless-maven-plugin</artifactId>
      <version>2.43.0</version>
      <configuration>
        <java>
          <nativeCmd>
            <name>prince-of-space</name>
            <!-- nativeCmd resolves pathToExe as a literal filesystem path, not via $PATH —
                 ${java.home}/bin/java is the portable way to reference "the JVM running Maven". -->
            <pathToExe>${java.home}/bin/java</pathToExe>
            <arguments>
              <argument>-jar</argument>
              <argument>${project.build.directory}/prince-of-space/prince-of-space-cli.jar</argument>
              <argument>--stdin</argument>
            </arguments>
          </nativeCmd>
        </java>
      </configuration>
    </plugin>
  </plugins>
</build>
```

Run `mvn generate-sources spotless:apply` (or wire `spotless:check`/`spotless:apply` into your normal build phases). Pass any CLI flags (e.g. `--java-version 21`) as additional `<argument>` elements.

## VS Code extension upgrade (old VSIX ID)

New VSIX packages use the ID `space-format.prince-of-space`. If you installed the previous `agustafson.prince-of-space` VSIX, uninstall it before installing the new one and update `editor.defaultFormatter` if it names the old ID. See the [VSIX upgrade instructions](https://github.com/space-format/prince-of-space/blob/main/modules/vscode-extension/README.md#installing-and-upgrading-a-released-vsix).
