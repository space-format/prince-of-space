# Showroom scenarios and Java levels

## Layout

The showroom is one folder per scenario:

```
examples/scenarios/java<level>/<number>-<name>/
  input.java      the unformatted source
  <config>.java   the formatter's output for each of the six configurations, generated
  java<M>/        only where the output changes at a later level: the <config>.java files that differ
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
2. Run `REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens` to write the expected files.
3. Read the diff and commit the whole folder, links included.

The same command refreshes the expected files after a change to formatter output.

## Expected files

Each configuration has one plain Java file, named for its `wrapStyle` and `closingParenOnNewLine`:
`<wide|balanced|narrow>-closingparen-<true|false>.java`.

Files with the same output are **symbolic links**. The first file in this order holds the text and the others link to
it: `balanced-closingparen-false`, `balanced-closingparen-true`, `narrow-closingparen-false`,
`narrow-closingparen-true`, `wide-closingparen-false`, `wide-closingparen-true`, at the scenario's own level and then
at each later one. A change to a shared output therefore shows once. When outputs that were shared start to differ,
the diff shows a link becoming a file, and the reverse.

Where a later Java level formats differently, `java<M>/<config>.java` holds the output from level `M` up. A level reads
the highest such file at or below it, and otherwise the file in the scenario folder. For example, some scenarios stored
under `java8/` have a `java9/` folder.

Do not edit or link these files by hand: the regeneration command writes them.

Git must be able to create symbolic links. On Windows, turn on Developer Mode and `git config core.symlinks true`
before checking out; otherwise each link is a one-line file naming its target, and the tests say so.

`FormatterScenarioTest` (tag `showroom-golden`, part of `./gradlew :core:test`) formats every scenario at every
supported Java level from its lowest under all six configurations. It fails when an output differs from its file,
formatting twice gives another result, a file is missing, a `java<M>/` file is read by no level or repeats the level
below, a file is not the link or regular file the command would write, or the folder holds a file it should not. It also formats each composed per-level file of the comparison page and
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
