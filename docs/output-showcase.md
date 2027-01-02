---
description: See the same Java code formatted with different Prince of Space settings.
---

# Output Showcase

This page shows the same Java source formatted with different configuration options.
The examples come from the showroom scenarios in [`examples/scenarios/`](https://github.com/space-format/prince-of-space/tree/main/examples/scenarios), one folder per scenario with its source and the output for each configuration.

---

## Wrap style

`wrapStyle` is the most consequential option. It controls how elements are distributed across lines once wrapping is triggered.

### Constructor with many parameters (Scenario 3)

**Input**

```java
public FormatterShowcase(String legacyField, List<String> items,
        Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField,
        boolean validateOnConstruction, String defaultLocale, ExecutorService executorService) {
    ...
}
```

**`balanced`** (default) — fits on one line or one element per line; no messy middle:

```java
public FormatterShowcase(
        String legacyField,
        List<String> items,
        Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField,
        boolean validateOnConstruction,
        String defaultLocale,
        ExecutorService executorService
) {
```

**`wide`** — pack as much as fits on each line before breaking:

```java
public FormatterShowcase(String legacyField, List<String> items,
        Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField, boolean validateOnConstruction,
        String defaultLocale, ExecutorService executorService
) {
```

**`narrow`** — one element per line as soon as any wrapping is needed (same as `balanced` here because the parameter list does not fit on one line):

```java
public FormatterShowcase(
        String legacyField,
        List<String> items,
        Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField,
        boolean validateOnConstruction,
        String defaultLocale,
        ExecutorService executorService
) {
```

### Generic method with arguments (Scenario 4)

**Input**

```java
public static <T extends Comparable<T>> List<T> filterAndSort(List<T> input, Predicate<T> predicate, java.util.Comparator<T> comparator, boolean removeDuplicates, int maxResults) {
```

**`balanced`** / **`narrow`**:

```java
public static <T extends Comparable<T>> List<T> filterAndSort(
        List<T> input,
        Predicate<T> predicate,
        java.util.Comparator<T> comparator,
        boolean removeDuplicates,
        int maxResults
) {
```

**`wide`** — packs the first two arguments on the opening line:

```java
public static <T extends Comparable<T>> List<T> filterAndSort(List<T> input, Predicate<T> predicate,
        java.util.Comparator<T> comparator, boolean removeDuplicates, int maxResults
) {
```

### Binary operators (Scenario 9)

**Input**

```java
return legacyField != null && !legacyField.isEmpty() && items != null && !items.isEmpty() && items.stream().allMatch(item -> item != null && !item.isEmpty()) && complexGenericField != null && complexGenericField.size() > 0;
```

**`balanced`** / **`narrow`** — each operand on its own line:

```java
return legacyField != null
        && !legacyField.isEmpty()
        && items != null
        && !items.isEmpty()
        && items.stream().allMatch(item -> item != null && !item.isEmpty())
        && complexGenericField != null
        && complexGenericField.size() > 0;
```

**`wide`** — packs operands until the line is full:

```java
return legacyField != null && !legacyField.isEmpty() && items != null && !items.isEmpty()
        && items.stream().allMatch(item -> item != null && !item.isEmpty()) && complexGenericField != null
        && complexGenericField.size() > 0;
```

---

## Continuation indent

Continuation indent for delimited list continuations is always `2 * indentSize` (8 spaces with the default `indentSize=4`). This follows the Oracle/IntelliJ convention and guarantees that wrapped parameters are visually distinct from the method body:

```java
public FormatterShowcase(
        String legacyField,              // 8 spaces (continuation)
        List<String> items,
        ExecutorService executorService
) {
    this.legacyField = legacyField;      // 4 spaces (body indent) — clearly separate
```

**Method-chain exception.** Wrapped method-chain segments use a single `indentSize` step (4 spaces with the default), not `2 * indentSize`. Each segment is already visually distinguished by its leading `.`, so the deeper continuation indent isn't needed and would only push deeply-nested chains far to the right:

```java
return items
    .stream()                            // 4 spaces past the receiver's column
    .filter(item -> !item.isBlank())
    .map(String::trim)
    .collect(Collectors.toList());
```

See `docs/formatting-rules.md` "Method Chaining" and TDR-015 for the rationale.

---

## Closing parenthesis placement

`closingParenOnNewLine` controls whether `)` gets its own line when a parameter or argument list wraps.

**`closingParenOnNewLine: true`** (default):

```java
public FormatterShowcase(
        String legacyField,
        List<String> items,
        ExecutorService executorService
) {
    // ← closing paren on its own line
```

**`closingParenOnNewLine: false`**:

```java
public FormatterShowcase(
        String legacyField,
        List<String> items,
        ExecutorService executorService) {
    this.legacyField = legacyField;
```

---

## Interactive comparison

Open the **[published comparator](https://space-format.github.io/prince-of-space/compare.html)** (or run `./gradlew generateCompareHtml` and open `build/compare.html`) in a browser for a live diff viewer: pick a Java version, choose two configurations or formatters from the dropdowns, and every scenario is shown side by side under its own heading, with changed lines highlighted and counted. You can show only the scenarios that differ or jump to one. Scroll is synchronized between the two panes.

## Viewing every output

Each scenario folder under `examples/scenarios/java<level>/` holds `input.java` and an `output/` folder with one `<config>.java` file for each combination of `wrapStyle` and `closingParenOnNewLine`. Identical outputs are symbolic links to the first of them, and `output/java<M>/` holds the files that differ at a later Java level, where there are any. On GitHub's website a linked output shows only the name of the file it links to: open that file, or the comparator above, for the text. `indentStyle`, `indentSize`, `lineLength`, and `trailingCommas` are held at their defaults. To read every scenario in one configuration together, use the comparator above. [Showroom scenarios](showroom-scenarios.md) describes the folder.

To regenerate after changing formatting behaviour:

```bash
REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens
./gradlew generateCompareHtml
```

The second command runs the external formatters into `modules/external-compare/build/external-outputs/` and builds `build/compare.html` (not committed to git).
