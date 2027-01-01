package io.princeofspace;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The faults the scenario test must fail on, and the view the comparison page composes (issue #167: each scenario is
 * stored once and every Java level's view is built from the folders).
 */
class ShowroomCompositionTest {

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
        // A second write must replace the links, not write through them.
        ExpectedOutputs.write(scenario, 8, outputs);

        assertThat(ExpectedOutputs.stored(scenario))
                .filteredOn(file -> !Files.isSymbolicLink(file))
                .map(file -> scenario.relativize(file).toString())
                .containsExactly("balanced-closingparen-false.java", "balanced-closingparen-true.java");
        assertThat(Files.readSymbolicLink(scenario.resolve("java9/wide-closingparen-true.java")))
                .isEqualTo(Path.of("../balanced-closingparen-false.java"));
        assertThat(ExpectedOutputs.stored(scenario)).hasSize(9);
        assertThat(ExpectedOutputs.problems(scenario, 8, List.of(8, 9, 10))).isEmpty();
        outputs.forEach((variant, text) -> assertThat(
                        ExpectedOutputs.read(ExpectedOutputs.file(scenario, 8, variant)))
                .as("%s", variant)
                .isEqualTo(text));
    }

    @Test
    void namesMissingRepeatedUnreadAndUnexpectedFiles(@TempDir Path scenario) throws IOException {
        ExpectedOutputs.write(scenario, 8, outputsThatExpandOnlyAtJava8());
        Files.delete(scenario.resolve("wide-closingparen-false.java"));
        Files.createDirectory(scenario.resolve("java10"));
        Files.writeString(scenario.resolve("java10/balanced-closingparen-false.java"), COMPACT);
        Files.createDirectory(scenario.resolve("java7"));
        Files.writeString(scenario.resolve("java7/balanced-closingparen-false.java"), COMPACT);
        Files.writeString(scenario.resolve("expected.txt"), COMPACT);

        assertThat(ExpectedOutputs.problems(scenario, 8, List.of(8, 9, 10)))
                .containsExactlyInAnyOrder(
                        "missing: wide-closingparen-false.java",
                        "repeats the level below: java10/balanced-closingparen-false.java",
                        "read by no level: java7/balanced-closingparen-false.java",
                        "unexpected file: expected.txt");
    }

    @Test
    void saysHowToFixALinkCheckedOutAsText(@TempDir Path scenario) throws IOException {
        Path link = scenario.resolve("wide-closingparen-true.java");
        Files.writeString(link, "balanced-closingparen-false.java");

        assertThatThrownBy(() -> ExpectedOutputs.read(link)).hasMessageContaining("core.symlinks");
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
