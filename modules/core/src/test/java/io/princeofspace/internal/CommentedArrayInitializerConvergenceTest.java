package io.princeofspace.internal;

import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression coverage for 3-pass convergence on array initializers with interior comments
 * (showroom scenario 86 shape, issue #189).
 *
 * <p>The width estimate behind the break-after-{@code =} heuristic must not flip between passes:
 * an oscillating row would move the opening brace onto its own continuation line in one pass and
 * back in the next, costing every such file a third pass. These tests keep oscillating rows on the
 * hugging {@code separators = &#123;} layout in two passes, while the width rule still breaks
 * genuinely wide rows - commented ones included - after {@code =}.
 */
class CommentedArrayInitializerConvergenceTest {

    private static final FormatterConfig DEFAULTS = FormatterConfig.defaults();

    /** Showcase scenario 86 shape: interior block and trailing line comments inside the initializer. */
    private static final String COMMENTED_ARRAY = """
            class Demo {
                String[] scenario() {
                    String[] separators = {
                        "alpha", "beta", /* first */ /* middle */ // second
                        "gamma", "delta" // third
                    };
                    return separators;
                }
            }
            """;

    /** Pass 1 must already produce this layout: brace hugs {@code =}, each comment keeps its owner. */
    private static final String EXPECTED_COMMENTED_ARRAY = """
            class Demo {
                String[] scenario() {
                    String[] separators = {
                            "alpha",
                            "beta", /* first */ /* middle */ // second
                            "gamma",
                            "delta" // third
                    };
                    return separators;
                }
            }
            """;

    /**
     * Commented initializer on a declaration whose {@code =} ends at column 119: hugging the brace
     * would push the line past the 120-column limit, so the width rule must keep breaking here
     * exactly as it did before #189.
     */
    private static final String COMMENTED_WIDE_BREAK = """
            class Demo {
                String[] scenario() {
                    String[] commentedInitializerOnADeclarationWhereEqualsEndsNearTheLineLimitSoBraceHugWouldOverflowItABCD123456 = {"alpha", "beta", // shared row tail comment
                        "gamma"};
                    return commentedInitializerOnADeclarationWhereEqualsEndsNearTheLineLimitSoBraceHugWouldOverflowItABCD123456;
                }
            }
            """;

    private static final String EXPECTED_COMMENTED_WIDE_BREAK = """
            class Demo {
                String[] scenario() {
                    String[] commentedInitializerOnADeclarationWhereEqualsEndsNearTheLineLimitSoBraceHugWouldOverflowItABCD123456 =
                            {
                            "alpha",
                            "beta", // shared row tail comment
                            "gamma"
                    };
                    return commentedInitializerOnADeclarationWhereEqualsEndsNearTheLineLimitSoBraceHugWouldOverflowItABCD123456;
                }
            }
            """;

    /** Same width band as the commented array but without comments: the stable break-after-{@code =} case. */
    private static final String COMMENT_FREE_WIDE_ARRAY = """
            class Demo {
                void scenario() {
                    JavaLanguageLevel[] levels = {JavaLanguageLevel.of(8), JavaLanguageLevel.of(17), JavaLanguageLevel.of(21), JavaLanguageLevel.of(25)};
                }
            }
            """;

    private static final String EXPECTED_COMMENT_FREE_WIDE_ARRAY = """
            class Demo {
                void scenario() {
                    JavaLanguageLevel[] levels =
                            {JavaLanguageLevel.of(8), JavaLanguageLevel.of(17), JavaLanguageLevel.of(21), JavaLanguageLevel.of(25)};
                }
            }
            """;

    private static String formatStrict(String source) {
        FormatResult result = new FormattingEngine(DEFAULTS).format(source);
        assertThat(result).isInstanceOf(FormatResult.Success.class);
        return ((FormatResult.Success) result).formattedSource();
    }

    private static String formatWithinTwoPasses(String source) {
        // maxConvergencePasses = 1 allows exactly two passes; a 3-pass regression returns NonConvergent.
        FormatResult result = new FormattingEngine(DEFAULTS, 1).format(source);
        assertThat(result).isInstanceOf(FormatResult.Success.class);
        return ((FormatResult.Success) result).formattedSource();
    }

    @Test
    void commentedArrayInitializer_convergesToTheHuggedLayoutWithinTwoPasses() {
        assertThat(formatWithinTwoPasses(COMMENTED_ARRAY)).isEqualTo(EXPECTED_COMMENTED_ARRAY);
        assertThat(formatStrict(EXPECTED_COMMENTED_ARRAY)).isEqualTo(EXPECTED_COMMENTED_ARRAY);
    }

    @Test
    void commentedWideDeclaration_keepsTheStableBreakAtTheWidthBoundary() {
        // Rejects an over-broad shortcut: the width decision must stabilize without discarding the
        // break for rows too wide to hug inside the limit.
        assertThat(formatWithinTwoPasses(COMMENTED_WIDE_BREAK)).isEqualTo(EXPECTED_COMMENTED_WIDE_BREAK);
        assertThat(formatStrict(EXPECTED_COMMENTED_WIDE_BREAK)).isEqualTo(EXPECTED_COMMENTED_WIDE_BREAK);
    }

    @Test
    void commentFreeWideArrayInitializer_keepsStableBreakAfterEquals() {
        assertThat(formatWithinTwoPasses(COMMENT_FREE_WIDE_ARRAY)).isEqualTo(EXPECTED_COMMENT_FREE_WIDE_ARRAY);
        assertThat(formatStrict(EXPECTED_COMMENT_FREE_WIDE_ARRAY)).isEqualTo(EXPECTED_COMMENT_FREE_WIDE_ARRAY);
    }
}
