package io.princeofspace;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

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

    @Test
    void namesPairsCoveredByNoSectionOrTwo_andSectionsThatCoverNothing() {
        ExpectedOutputs expected = ExpectedOutputs.parse("""
                // === java 8+ | *-closingparen-true ===
                a
                // === java 8+ | balanced-closingparen-true ===
                b
                // === java 7 | * ===
                c
                """);

        assertThat(expected.coverageProblems(variants(8)))
                .containsExactlyInAnyOrder(
                        "java 8 balanced-closingparen-false is covered by no section",
                        "java 8 balanced-closingparen-true is covered by 2 sections",
                        "java 8 narrow-closingparen-false is covered by no section",
                        "java 8 wide-closingparen-false is covered by no section",
                        "unused section: java 7 | *");
    }

    @Test
    void writesOneSectionPerDistinctOutput_andReadsItBack() {
        Map<ExpectedOutputs.Variant, String> outputs = new LinkedHashMap<>();
        for (ExpectedOutputs.Variant variant : variants(8, 9, 10)) {
            boolean closingParen = variant.config().endsWith("true");
            outputs.put(variant, variant.level() == 8 && closingParen ? "expanded\n" : "compact\n");
        }

        String content = ExpectedOutputs.render(outputs);

        assertThat(content).isEqualTo("""
                // === java 8+ | *-closingparen-false ; java 9+ | *-closingparen-true ===
                compact
                // === java 8 | *-closingparen-true ===
                expanded
                """);
        ExpectedOutputs read = ExpectedOutputs.parse(content);
        assertThat(read.coverageProblems(new ArrayList<>(outputs.keySet()))).isEmpty();
        outputs.forEach((variant, text) -> assertThat(read.textFor(variant)).as("%s", variant).isEqualTo(text));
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
