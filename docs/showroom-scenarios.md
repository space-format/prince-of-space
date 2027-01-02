---
description: How the Prince of Space example inputs and expected outputs are laid out and regenerated.
---

# Showroom scenarios and Java levels

## Layout

The showroom is one folder per scenario:

```
examples/scenarios/java<level>/<number>-<name>/
  input.java        the unformatted source
  notes.md          optional: what the scenario guards against
  output/           generated: the formatter's output
    <config>.java   one file for each of the six configurations
    java<M>/        only where the output changes at a later Java level: the <config>.java files that differ
```

`<level>` is the first Java release that has what the scenario shows. That is nearly always the release that added its
newest syntax, such as 10 for `var` or 16 for a record. A scenario is stored once, there, and applies to that level and
every higher one. The comparison page offers Java 8, 17, 21 and 25, and each shows every scenario stored at or below it,
so a `java16/` scenario first appears under Java 17.

Four scenarios under `java21/` have older syntax and belong there all the same. Scenarios 28, 29 and 30 are about Java 21
library features: virtual threads, structured concurrency and sequenced collections. At a lower level the page would show
them for a Java version that does not have them. `999b-placeholder-methods-java-21` holds the methods that 28 and 29
call. A library method that is not what a scenario is about does not raise its level.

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

Only the page's last scenario can have a comment below the class, which then ends the joined file. That scenario is
`java23/999c-markdown-comment-at-the-end-of-a-file`.

A scenario that shows a constructor wraps it in `class FormatterShowcase {` instead, so that the constructor is valid
Java.

One scenario, `java8/001-class-declaration`, is not wrapped: it declares the class that every other scenario's members
are joined into, so no second input may declare a type outside `class Scenario` or `class FormatterShowcase`.

## Adding or changing a scenario

1. Create the folder under the first Java release that has the syntax, or the library feature, that the scenario shows,
   and write `input.java`, or edit an existing one.
2. Run `REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens` to write its `output/` folder.
3. Read the diff and commit the whole folder, links included.

The same command refreshes every scenario's `output/` folder after a change to formatter output.

## Expected files

Each configuration has one plain Java file in `output/`, named for its `wrapStyle` and `closingParenOnNewLine`:
`<wide|balanced|narrow>-closingparen-<true|false>.java`.

Files with the same output are **symbolic links**. The first file in this order holds the text and the others link to
it: `balanced-closingparen-false`, `balanced-closingparen-true`, `narrow-closingparen-false`,
`narrow-closingparen-true`, `wide-closingparen-false`, `wide-closingparen-true`, in `output/` itself and then in each
later level's folder. A change to a shared output therefore shows once. When outputs that were shared start to differ,
the diff shows a link becoming a file, and the reverse.

Where a later Java level formats differently, `output/java<M>/<config>.java` holds the output from level `M` up. `M` is
any supported Java level, not only one of the comparison page's. A level reads the highest such file at or below it,
and otherwise the file in `output/` itself. For example, a few scenarios stored under `java8/` have an `output/java9/`
folder, because an empty body is written `{}` from Java 9. Most scenarios have no such folder.

Do not edit or link these files by hand: the regeneration command writes them.

Git must be able to create symbolic links. macOS and Linux need no setup. On Windows, turn on Developer Mode and clone
with `git clone -c core.symlinks=true <url>`. In a clone made without that, each link is a one-line file naming its
target, and the tests say so; run `git config core.symlinks true` and then `git checkout -- examples/scenarios`.

`FormatterScenarioTest` (tag `showroom-golden`, part of `./gradlew :core:test`) formats every scenario at every
supported Java level from its lowest under all six configurations. It fails when an output differs from its file,
formatting twice gives another result, a file is missing, an `output/java<M>/` file is read by no level or repeats the
level below, a file is not the link or regular file the command would write, or the folder holds a file it should not.
It also formats each joined input of the comparison page and compares the result with the joined expected outputs.

## Comparison page

For each Java version the page offers, `./gradlew generateCompareHtml` joins the inputs of the scenarios at or below it
into one file and their expected outputs into one file per configuration (`build/showroom-views/`). It then formats the
joined inputs with the four other formatters. It cuts every joined file back into one block per scenario folder, by
counting the class members each input has (`build/showroom-blocks/`), and writes `build/compare.html`.

The page shows every scenario of the chosen Java version in two panes, each under a heading row with its number, title,
lowest Java version where that is above 8 and, on the right, how many lines differ. A scenario that is only imports and comments, such as 67,
comes first because that is where the joined file holds them. Only one scenario can be like that, because the build cannot
tell the lines of a second one apart and fails; add further examples of that kind to its `input.java`. The page can show
only the scenarios that differ, or jump to one. To offer another Java version, add it to
`PAGE_VERSIONS` in `ComposeShowroomViews`; the build fails if a scenario is newer than every version there.
None of this is committed. The CI `Comparison page` job uploads the page on pull requests, and the Pages workflow
publishes it.

## Commit types

A **new numbered scenario** usually goes with **`feat:`**; **`fix:`** for a narrow bug with no new scenario;
**`feat!:`** for a substantive contract change to `docs/canonical-formatting-rules.md`. See **Showroom, examples, and
golden files** in `docs/contributing.md` (TDR-018).
