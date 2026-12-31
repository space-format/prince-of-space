# Showroom scenarios and Java levels

## Layout

The showroom is one folder per scenario:

```
examples/scenarios/java<level>/<number>-<name>/
  input.java      the unformatted source
  expected.txt    the formatter's output, generated
  notes.md        optional: what the scenario guards against
```

`<level>` is the first of the comparison page's Java versions, 8, 17, 21 or 25, that shows the scenario. A scenario is
stored once, there, and applies to that level and every higher one, so `java8/` scenarios are part of every Java
version and `java25/` scenarios only of Java 25 and later. Scenarios moved from the old per-level files stay at the
version that first had them, which for some is higher than their syntax needs.

The folder name is the scenario's identity and must be unique across all levels. The number is a sort prefix that sets
where the scenario appears on the comparison page; several scenarios may share one.

## Writing `input.java`

Each input is a complete Java file:

```java
package com.example.showcase;

class Scenario {
    // Scenario 90: what this shows
    void example() {
    }
}
```

`class Scenario` only makes the file complete: the comparison page drops it and joins the members of every scenario
into one class. Imports and comments above it are moved to the head of that class's file, all the comments first and
then all the imports. Keep the `// Scenario` comment, which labels the block on the page.

A scenario that shows a constructor wraps it in `class FormatterShowcase {` instead, so that the constructor is valid
Java.

One scenario, `java8/001-class-declaration`, is not wrapped: it declares the class that every other scenario's members
are joined into, so no second input may declare a type outside `class Scenario` or `class FormatterShowcase`.

## Adding or changing a scenario

1. Create the folder under the lowest of the page's Java versions that it compiles at and write `input.java`, or edit
   an existing one.
2. Run `REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens` to write `expected.txt`.
3. Read the diff of `expected.txt` and commit both files.

The same command refreshes the expected files after a change to formatter output.

## Expected files

`expected.txt` holds one section per distinct output. Its header names the Java levels and configurations that produce
the text below it, up to the next header:

```
// === java 8+ | *-closingparen-false ===
...
// === java 8 | *-closingparen-true ===
...
// === java 9+ | *-closingparen-true ===
...
```

- Levels are one level (`8`), a range (`9-16`), a level and everything above it (`9+`) or a comma-separated list.
- Configurations are the six combinations of `wrapStyle` and `closingParenOnNewLine`, named
  `<wide|balanced|narrow>-closingparen-<true|false>`; `*` stands for any part of a name.
- Two clauses in one header are separated by ` ; `.

`FormatterScenarioTest` (tag `showroom-golden`, part of `./gradlew :core:test`) formats every scenario at every
supported Java level from its lowest under all six configurations. It fails when an output differs from its section,
formatting twice gives another result, a level and configuration is covered by no section or by several, a section
covers none, or the expected file is missing. It also formats each composed per-level file of the comparison page and
compares it with the composed expected outputs.

## Comparison page

`./gradlew generateCompareHtml` joins the scenarios into one source file per Java level that has a folder
(`build/showroom-views/`), formats the joined inputs with the four other formatters, and writes `build/compare.html`.
None of this is committed. The CI `Comparison page` job uploads the page on pull requests, and the Pages workflow
publishes it.

## Commit types

A **new numbered scenario** usually goes with **`feat:`**; **`fix:`** for a narrow bug with no new scenario;
**`feat!:`** for a substantive contract change to `docs/canonical-formatting-rules.md`. See **Showroom, examples, and
golden files** in `docs/contributing.md` (TDR-018).
