package io.princeofspace;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * How a scenario's outputs are written and linked, the faults the scenario test must fail on, and the view the comparison
 * page composes (issue #167: each scenario is stored once and every Java level's view is built from the folders).
 */
class ShowroomCompositionTest {

    private static final String DECLARING = "001-class-declaration";

    private static final String WRAPPED = """
            package com.example.showcase;

            class Scenario {
                // Scenario 17: Nested interface
                public interface Visitor<R> {
                    R visit(FormatterShowcase showcase);
                }
            }
            """;

    private static final String DECLARATION = """
            package com.example.showcase;

            // Scenario 1: Class declaration with long implements list
            public class FormatterShowcase implements Cloneable, AutoCloseable {
            }
            """;

    private static final String HEADING = """
            package com.example.showcase;

            // Scenario 67: Import-section commentary anchors
            import java.util.List;

            class Scenario {
            }
            """;

    private static List<ExpectedOutputs.Variant> variants(int... levels) {
        List<ExpectedOutputs.Variant> variants = new ArrayList<>();
        for (int level : levels) {
            for (String config : ShowroomScenario.CONFIGS) {
                variants.add(new ExpectedOutputs.Variant(level, config));
            }
        }
        return variants;
    }

    private static final String OUTPUT = "output";
    private static final String FIRST = "balanced-closingparen-false.java";
    private static final String WIDE = "wide-closingparen-false.java";
    private static final String COMPACT = "compact\n";

    private static Map<ExpectedOutputs.Variant, String> outputsThatExpandOnlyAtJava8() {
        Map<ExpectedOutputs.Variant, String> outputs = new LinkedHashMap<>();
        for (ExpectedOutputs.Variant variant : variants(8, 9, 10)) {
            boolean closingParen = variant.config().endsWith("true");
            outputs.put(variant, variant.level() == 8 && closingParen ? "expanded\n" : COMPACT);
        }
        return outputs;
    }

    @Test
    void writesOneFilePerDistinctOutputAndLinksTheRest(@TempDir Path scenario) throws IOException {
        Map<ExpectedOutputs.Variant, String> outputs = outputsThatExpandOnlyAtJava8();
        ExpectedOutputs.write(scenario, 8, outputs);

        assertThat(ExpectedOutputs.stored(scenario))
                .filteredOn(file -> !Files.isSymbolicLink(file))
                .map(file -> scenario.resolve(OUTPUT).relativize(file).toString())
                .containsExactly(FIRST, "balanced-closingparen-true.java");
        assertThat(Files.readSymbolicLink(scenario.resolve("output/java9/wide-closingparen-true.java")))
                .isEqualTo(Path.of("../balanced-closingparen-false.java"));
        assertThat(ExpectedOutputs.stored(scenario)).hasSize(9);
        assertThat(ExpectedOutputs.problems(scenario, 8, List.of(8, 9, 10))).isEmpty();
        outputs.forEach((variant, text) -> assertThat(
                        ExpectedOutputs.read(scenario, ExpectedOutputs.file(scenario, 8, variant)))
                .as("%s", variant)
                .isEqualTo(text));
    }

    @Test
    void turnsALinkIntoAFileWithoutWritingIntoItsTarget(@TempDir Path scenario) throws IOException {
        Map<ExpectedOutputs.Variant, String> outputs = outputsThatExpandOnlyAtJava8();
        ExpectedOutputs.write(scenario, 8, outputs);
        Path changed = scenario.resolve(OUTPUT).resolve(WIDE);
        assertThat(changed).isSymbolicLink();
        outputs.replaceAll((variant, text) ->
                variant.config().equals("wide-closingparen-false") ? "changed\n" : text);

        ExpectedOutputs.write(scenario, 8, outputs);

        assertThat(Files.isSymbolicLink(changed)).isFalse();
        assertThat(changed).hasContent("changed");
        assertThat(scenario.resolve(OUTPUT).resolve(FIRST)).hasContent("compact");
        assertThat(ExpectedOutputs.problems(scenario, 8, List.of(8, 9, 10))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"output/java9", "output/wide-closingparen-false.java/kept"})
    void keepsTheOldFilesWhenItCannotPlaceTheNewOnes(String inTheWay, @TempDir Path scenario) throws IOException {
        Path old = Files.createDirectory(scenario.resolve(OUTPUT)).resolve(FIRST);
        Files.writeString(old, "old\n");
        Files.createDirectories(Objects.requireNonNull(scenario.resolve(inTheWay).getParent()));
        Files.writeString(scenario.resolve(inTheWay), "in the way");

        assertThatThrownBy(() -> ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8()))
                .hasMessageContaining("in the way");
        assertThat(old).hasContent("old");
        try (Stream<Path> entries = Files.list(scenario)) {
            assertThat(entries).noneMatch(entry -> scenario.relativize(entry).toString().startsWith("."));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {OUTPUT, "output/java9"})
    void neverFollowsALinkedDirectory(String linked, @TempDir Path root) throws IOException {
        Path scenario = Files.createDirectory(root.resolve("scenario"));
        Path elsewhere = Files.createDirectory(root.resolve("elsewhere"));
        Path foreign = Files.writeString(elsewhere.resolve(FIRST), "foreign\n");
        Path link = scenario.resolve(linked);
        Files.createDirectories(Objects.requireNonNull(link.getParent()));
        Files.createSymbolicLink(link, elsewhere);
        ExpectedOutputs.Variant variant = new ExpectedOutputs.Variant(9, "balanced-closingparen-false");

        assertThatThrownBy(() -> ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8()))
                .hasMessageContaining("symbolic link");
        assertThatThrownBy(() -> ExpectedOutputs.file(scenario, 8, variant)).hasMessageContaining("symbolic link");
        assertThat(foreign).hasContent("foreign");
    }

    @Test
    void failsOnABrokenLaterLevelLinkInsteadOfUsingTheLevelBelow(@TempDir Path scenario) throws IOException {
        ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8());
        Path broken = scenario.resolve("output/java9/balanced-closingparen-true.java");
        Files.delete(broken);
        Files.createSymbolicLink(broken, Path.of("gone.java"));
        ExpectedOutputs.Variant variant = new ExpectedOutputs.Variant(9, "balanced-closingparen-true");

        assertThatThrownBy(() -> ExpectedOutputs.read(scenario, ExpectedOutputs.file(scenario, 8, variant)))
                .hasMessageContaining("balanced-closingparen-true.java");
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void leavesNoOutputMissingWhenALaterFileCannotBeReplaced(@TempDir Path scenario) throws IOException {
        Map<ExpectedOutputs.Variant, String> outputs = outputsThatExpandOnlyAtJava8();
        ExpectedOutputs.write(scenario, 8, outputs);
        outputs.replaceAll((variant, text) -> "changed " + text);
        Path locked = scenario.resolve("output/java9");
        var permissions = Files.getPosixFilePermissions(locked);
        try {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("r-xr-xr-x"));
            assumeFalse(Files.isWritable(locked));
            assertThatThrownBy(() -> ExpectedOutputs.write(scenario, 8, outputs)).isInstanceOf(IOException.class);
        } finally {
            Files.setPosixFilePermissions(locked, permissions);
        }

        assertThat(ShowroomScenario.CONFIGS)
                .allSatisfy(config -> assertThat(scenario.resolve(OUTPUT).resolve(config + ".java")).exists());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "../../elsewhere.java",
                "../balanced-closingparen-false.java",
                "wide-closingparen-false.java",
                "input.java",
                "alias/../balanced-closingparen-false.java"
            })
    void readsNothingThroughALinkThatLeavesTheOutputs(String target, @TempDir Path root) throws IOException {
        Path scenario = Files.createDirectory(root.resolve("scenario"));
        ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8());
        Files.writeString(root.resolve("elsewhere.java"), COMPACT);
        Files.writeString(scenario.resolve(FIRST), COMPACT);
        Path outputs = scenario.resolve(OUTPUT);
        Files.writeString(outputs.resolve("input.java"), COMPACT);
        // Through this directory link, "alias/.." is a directory outside the scenario.
        Path elsewhere = Files.createDirectories(root.resolve("other/nested"));
        Files.createSymbolicLink(outputs.resolve("alias"), elsewhere);
        Files.writeString(root.resolve("other").resolve(FIRST), "foreign\n");
        Path link = outputs.resolve("wide-closingparen-true.java");
        Files.delete(link);
        Files.createSymbolicLink(link, Path.of(target));

        assertThatThrownBy(() -> ExpectedOutputs.read(scenario, link)).hasMessageContaining("must link straight");
    }

    @Test
    void namesFilesThatAreNotLaidOutAsRegenerationMakesThem(@TempDir Path scenario) throws IOException {
        ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8());
        Path outputs = scenario.resolve(OUTPUT);
        Path copy = outputs.resolve("narrow-closingparen-false.java");
        Files.delete(copy);
        Files.writeString(copy, COMPACT);
        Path indirect = outputs.resolve(WIDE);
        Files.delete(indirect);
        Files.createSymbolicLink(indirect, Path.of("narrow-closingparen-false.java"));
        Files.writeString(outputs.resolve("java9/stray.java"), COMPACT);

        assertThat(ExpectedOutputs.problems(scenario, 8, List.of(8, 9, 10)))
                .containsExactlyInAnyOrder(
                        "should link to output/balanced-closingparen-false.java: output/narrow-closingparen-false.java",
                        "should link to output/balanced-closingparen-false.java: output/wide-closingparen-false.java",
                        "unexpected file: output/java9/stray.java");
    }

    @Test
    void namesMissingRepeatedUnreadAndUnexpectedFiles(@TempDir Path scenario) throws IOException {
        ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8());
        Path outputs = scenario.resolve(OUTPUT);
        Files.delete(outputs.resolve(WIDE));
        Files.createDirectory(outputs.resolve("java10"));
        Files.writeString(outputs.resolve("java10/balanced-closingparen-false.java"), COMPACT);
        Files.createDirectory(outputs.resolve("java7"));
        Files.writeString(outputs.resolve("java7/balanced-closingparen-false.java"), COMPACT);
        Files.writeString(outputs.resolve("stray.txt"), COMPACT);
        Files.writeString(scenario.resolve(FIRST), COMPACT);

        assertThat(ExpectedOutputs.problems(scenario, 8, List.of(8, 9, 10)))
                .containsExactlyInAnyOrder(
                        "missing: output/wide-closingparen-false.java",
                        "repeats the level below: output/java10/balanced-closingparen-false.java",
                        "read by no level: output/java7/balanced-closingparen-false.java",
                        "unexpected file: output/stray.txt",
                        "unexpected file: balanced-closingparen-false.java");
    }

    @Test
    void saysHowToFixALinkCheckedOutAsText(@TempDir Path scenario) throws IOException {
        Path link = Files.createDirectory(scenario.resolve(OUTPUT)).resolve("wide-closingparen-true.java");
        Files.writeString(link, FIRST);

        assertThatThrownBy(() -> ExpectedOutputs.read(scenario, link)).hasMessageContaining("core.symlinks");
    }

    private static Path version(Path directory, int level) {
        return directory.resolve("java" + level);
    }

    private static void store(Path scenarios, int level, String name, String source) throws IOException {
        Path scenario = Files.createDirectories(
                scenarios.resolve("java" + level).resolve(name));
        Files.writeString(scenario.resolve("input.java"), source);
        Map<ExpectedOutputs.Variant, String> outputs = new LinkedHashMap<>();
        variants(level).forEach(variant -> outputs.put(variant, source));
        ExpectedOutputs.write(scenario, level, outputs);
    }

    @Test
    void showsAScenarioFromThePagesFirstJavaVersionThatHasItsSyntax(@TempDir Path root) throws IOException {
        Path scenarios = root.resolve("scenarios");
        store(scenarios, 8, DECLARING, DECLARATION);
        store(scenarios, 10, "017-nested-interface", WRAPPED);
        Path views = root.resolve("views");

        ComposeShowroomViews.compose(scenarios, views);

        try (Stream<Path> versions = Files.list(views)) {
            assertThat(versions.map(version -> views.relativize(version).toString()))
                    .containsExactlyInAnyOrder("java8", "java17", "java21", "java25");
        }
        assertThat(views.resolve("java8/FormatterShowcase.java")).content().doesNotContain("Scenario 17");
        assertThat(views.resolve("java17/FormatterShowcase.java")).content().contains("Scenario 17");
        assertThat(views.resolve("java17").resolve(FIRST)).content().contains("Scenario 17");
    }

    @Test
    void refusesAScenarioThatNoVersionOfThePageShows(@TempDir Path root) throws IOException {
        Path scenarios = root.resolve("scenarios");
        store(scenarios, 8, DECLARING, DECLARATION);
        store(scenarios, 26, "017-nested-interface", WRAPPED);

        assertThatThrownBy(() -> ComposeShowroomViews.compose(scenarios, root.resolve("views")))
                .hasMessageContaining("java26/017-nested-interface");
    }

    @Test
    void cutsEveryViewBackIntoEachScenariosOwnLines(@TempDir Path root) throws IOException {
        Path views = root.resolve("views");
        ComposeShowroomViews.compose(ShowroomScenario.root(), views);
        // Stands in for another formatter's outputs, which only the external-compare build can make.
        Path external = root.resolve("external");
        Path formatter = Files.createDirectories(external.resolve("other"));
        for (int level : ComposeShowroomViews.PAGE_VERSIONS) {
            Files.copy(version(views, level).resolve(FIRST), formatter.resolve("java" + level + ".java"));
        }
        Path target = root.resolve("blocks");

        SplitShowroomViews.split(ShowroomScenario.root(), views, external, target);

        List<ShowroomScenario> all = ShowroomScenario.all(ShowroomScenario.root());
        for (int level : ComposeShowroomViews.PAGE_VERSIONS) {
            Path directory = version(target, level);
            List<String> rows = Files.readAllLines(directory.resolve("scenarios.tsv"));
            assertThat(rows)
                    .hasSize(ComposeShowroomViews.view(all, level).size())
                    .startsWith(
                            "067-import-section-comments\t67\t8\tImport-section commentary anchors"
                                    + " (stable diff markers before import list)",
                            "001-class-declaration\t1\t8\tClass declaration with long implements list")
                    .contains("999-placeholder-methods\t999\t8\tPlaceholder methods");
            for (String config : ShowroomScenario.CONFIGS) {
                String file = config + ".java";
                String whole = ShowroomScenario.read(version(views, level).resolve(file));
                String head = ShowroomScenario.read(directory.resolve("067-import-section-comments/" + file));
                String declaration = ShowroomScenario.read(directory.resolve(DECLARING + "/" + file));
                assertThat(whole).startsWith(head);
                assertThat(head.lines().reduce((first, last) -> last).orElseThrow()).startsWith("import ");
                assertThat(whole.substring(head.length()).strip()).startsWith(declaration);
                for (String row : rows.subList(1, rows.size())) {
                    String name = row.substring(0, row.indexOf('\t'));
                    ShowroomScenario scenario = all.stream()
                            .filter(candidate -> candidate.name().equals(name))
                            .findFirst()
                            .orElseThrow();
                    String own = scenario.expected(level, config);
                    // The class declaration is a whole file after its package; the others are members of a wrapper.
                    int from = name.equals(DECLARING) ? own.indexOf(';') : own.indexOf("{\n");
                    String lines = own.substring(from + 1, own.lastIndexOf('}')).strip();
                    String block = ShowroomScenario.read(directory.resolve(name).resolve(file));
                    // The last block of a file also has the brace that closes the class.
                    if (row.equals(rows.get(rows.size() - 1))) {
                        block = block.substring(0, block.lastIndexOf('}'));
                    }
                    assertThat(block.strip()).as("%s at Java %s, %s", scenario, level, config).isEqualTo(lines);
                }
            }
            assertThat(directory.resolve(DECLARING + "/other.java"))
                    .hasSameTextualContentAs(directory.resolve(DECLARING).resolve(FIRST));
        }
    }

    @Test
    void refusesAMemberlessScenarioWhoseLinesItCannotCutOut() {
        SplitShowroomViews.Share memberless =
                new SplitShowroomViews.Share(new ShowroomScenario(8, "067-comments", Path.of("")), 0, false);
        String imports = "import java.util.List;\n\nclass Showcase {}\n";

        assertThatThrownBy(() -> SplitShowroomViews.blocks(imports, List.of(memberless, memberless), Path.of("two")))
                .hasMessageContaining("067-comments");
        assertThatThrownBy(() -> SplitShowroomViews.blocks("class Showcase {}\n", List.of(memberless), Path.of("none")))
                .hasMessageContaining("067-comments");
    }

    @Test
    void composesOneClassWithTheImportsAboveItAndNoWrapperLines() {
        assertThat(ComposeShowroomViews.join(List.of(HEADING, DECLARATION, WRAPPED), false)).isEqualTo("""
                package com.example.showcase;

                // Scenario 67: Import-section commentary anchors
                import java.util.List;

                // Scenario 1: Class declaration with long implements list
                public class FormatterShowcase implements Cloneable, AutoCloseable {
                    // Scenario 17: Nested interface
                    public interface Visitor<R> {
                        R visit(FormatterShowcase showcase);
                    }
                }
                """);
    }

    @Test
    void keepsImportsOfSeveralScenariosTogetherBelowEveryComment() {
        String before = """
                package com.example.showcase;

                import java.util.concurrent.Executors;

                class Scenario {
                }
                """;
        String after = """
                package com.example.showcase;

                import java.util.concurrent.StructuredTaskScope;

                class Scenario {
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(before, HEADING, after, DECLARATION), false))
                .startsWith("""
                        package com.example.showcase;

                        // Scenario 67: Import-section commentary anchors
                        import java.util.concurrent.Executors;
                        import java.util.List;
                        import java.util.concurrent.StructuredTaskScope;

                        // Scenario 1:""");
    }

    @Test
    void dropsTheWrapperThatMakesAConstructorValidJava() {
        String constructor = """
                package com.example.showcase;

                class FormatterShowcase {
                    // Scenario 36: Constructor chaining with long argument list
                    public FormatterShowcase(String legacyFieldOnly) {
                        this(legacyFieldOnly, true);
                    }
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(DECLARATION, constructor), false)).isEqualTo("""
                package com.example.showcase;

                // Scenario 1: Class declaration with long implements list
                public class FormatterShowcase implements Cloneable, AutoCloseable {
                    // Scenario 36: Constructor chaining with long argument list
                    public FormatterShowcase(String legacyFieldOnly) {
                        this(legacyFieldOnly, true);
                    }
                }
                """);
    }

    // A comment that ends a file is a case of its own (issue #248), so the page has to show it at the end of its file.
    @Test
    void endsTheFileWithACommentBelowTheLastWrapper() {
        String scenario = WRAPPED + "/// The last line of the file\n";

        assertThat(ComposeShowroomViews.join(List.of(DECLARATION, scenario), false))
                .endsWith("""
                            R visit(FormatterShowcase showcase);
                        }
                    }
                    /// The last line of the file
                    """);
        assertThatThrownBy(() -> ComposeShowroomViews.join(List.of(DECLARATION, scenario, WRAPPED), false))
                .hasMessageContaining("Only the last scenario");
    }

    @Test
    void movesACommentThatFollowsAnImportAboveEveryImport() {
        String heading = """
                package com.example.showcase;

                import java.util.concurrent.Executors;
                // The pool that runs one virtual thread per task
                import java.util.concurrent.ExecutorService;

                class Scenario {
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(HEADING, heading, DECLARATION), false))
                .startsWith("""
                        package com.example.showcase;

                        // Scenario 67: Import-section commentary anchors
                        // The pool that runs one virtual thread per task
                        import java.util.List;
                        import java.util.concurrent.Executors;
                        import java.util.concurrent.ExecutorService;

                        // Scenario 1:""");
    }

    @Test
    void takesTheOuterClassAsTheWrapper_notALineInATextBlock() {
        String scenario = """
                package com.example.showcase;

                class FormatterShowcase {
                    // Scenario 36: Constructor chaining with long argument list
                    public FormatterShowcase() {
                        this(\"""
                class Scenario {
                \""");
                    }
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(DECLARATION, scenario), false)).isEqualTo("""
                package com.example.showcase;

                // Scenario 1: Class declaration with long implements list
                public class FormatterShowcase implements Cloneable, AutoCloseable {
                    // Scenario 36: Constructor chaining with long argument list
                    public FormatterShowcase() {
                        this(\"""
                class Scenario {
                \""");
                    }
                }
                """);
    }

    @Test
    void movesAWholeBlockCommentThatOpensAfterAnImport() {
        String heading = """
                package com.example.showcase;

                import java.util.concurrent.Executors; /* The pool that runs
                one virtual thread per task */

                class Scenario {
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(heading, DECLARATION), false))
                .startsWith("""
                        package com.example.showcase;

                        /* The pool that runs
                        one virtual thread per task */
                        import java.util.concurrent.Executors;

                        // Scenario 1:""");
    }

    @Test
    void keepsABlankLineInsideABlockCommentThatItMoves() {
        String heading = """
                package com.example.showcase;

                import java.util.concurrent.Executors; /* The pool that runs

                one virtual thread per task */

                class Scenario {
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(heading, DECLARATION), false))
                .startsWith("""
                        package com.example.showcase;

                        /* The pool that runs

                        one virtual thread per task */
                        import java.util.concurrent.Executors;
                        """);
    }

    /* The composer copies an escaped keyword as written (Rule 10). */
    @Test
    void composesAScenarioWithAnEscapedKeywordAsWritten() {
        String scenario = """
                package com.example.showcase;

                class Scenario {
                    int answer() {
                        ret\\u0075rn 42;
                    }
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(DECLARATION, scenario), false))
                .contains("        ret\\u0075rn 42;\n");
    }

    @Test
    void composesAScenarioThatYields() {
        String scenario = """
                package com.example.showcase;

                class Scenario {
                    int weight(int day) {
                        return switch (day) {
                            default -> {
                                yield 100;
                            }
                        };
                    }
                }
                """;

        assertThat(ComposeShowroomViews.join(List.of(DECLARATION, scenario), false))
                .contains("                yield 100;\n");
    }
}
