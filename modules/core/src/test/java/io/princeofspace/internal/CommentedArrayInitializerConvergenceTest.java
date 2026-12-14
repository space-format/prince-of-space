package io.princeofspace.internal;

import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression coverage for 3-pass convergence on array initializers with interior comments
 * (showroom scenario 86 shape).
 *
 * <p>JavaParser attributes a row's trailing line comment to every value on that row, and the
 * count of attributed comments changes once values are re-parsed one per line. The width estimate
 * behind the break-after-{@code =} heuristic therefore flipped between passes: pass 1 moved the
 * opening brace onto its own continuation line and pass 2 moved it back, costing every such file a
 * third pass. Interior comments force the tall layout regardless of width, so the fixed point is
 * the hugging {@code separators = &#123;} layout the showroom goldens show, and pass 1 must produce
 * it directly.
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

    /** Same width band as the commented array but without comments: the stable break-after-{@code =} case. */
    private static final String COMMENT_FREE_WIDE_ARRAY = """
            class Demo {
                void scenario() {
                    JavaLanguageLevel[] levels = {JavaLanguageLevel.of(8), JavaLanguageLevel.of(17), JavaLanguageLevel.of(21), JavaLanguageLevel.of(25)};
                }
            }
            """;

    private static String formatStrict(String source) {
        FormatResult result = new FormattingEngine(DEFAULTS).format(source);
        assertThat(result).isInstanceOf(FormatResult.Success.class);
        return ((FormatResult.Success) result).formattedSource();
    }

    @Test
    void commentedArrayInitializer_convergesWithinTwoPasses() {
        // maxConvergencePasses = 1 allows exactly two passes; a 3-pass regression returns NonConvergent.
        FormatResult result = new FormattingEngine(DEFAULTS, 1).format(COMMENTED_ARRAY);
        assertThat(result).isInstanceOf(FormatResult.Success.class);
    }

    @Test
    void commentedArrayInitializer_twoPassOutputIsTheStrictFixedPoint() {
        String fixedPoint = formatStrict(COMMENTED_ARRAY);

        FormatResult budgeted = new FormattingEngine(DEFAULTS, 1).format(COMMENTED_ARRAY);
        assertThat(budgeted).isInstanceOf(FormatResult.Success.class);
        assertThat(((FormatResult.Success) budgeted).formattedSource()).isEqualTo(fixedPoint);

        // Stable output: the fixed point hugs the brace and re-formatting leaves it unchanged.
        assertThat(fixedPoint).contains("separators = {");
        assertThat(formatStrict(fixedPoint)).isEqualTo(fixedPoint);
    }

    @Test
    void commentFreeWideArrayInitializer_keepsStableBreakAfterEquals() {
        // Guard: comment-free initializers too wide to stay inline keep the pre-existing
        // break-after-= layout, which is already a stable two-pass fixed point.
        String fixedPoint = formatStrict(COMMENT_FREE_WIDE_ARRAY);
        assertThat(fixedPoint).contains("levels =\n");
        assertThat(formatStrict(fixedPoint)).isEqualTo(fixedPoint);

        FormatResult budgeted = new FormattingEngine(DEFAULTS, 1).format(COMMENT_FREE_WIDE_ARRAY);
        assertThat(budgeted).isInstanceOf(FormatResult.Success.class);
        assertThat(((FormatResult.Success) budgeted).formattedSource()).isEqualTo(fixedPoint);
    }
}
