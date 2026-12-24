package io.princeofspace.internal;

import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression coverage for the last two 3-pass shapes of issue #189: a ternary that starts a wrapped
 * continuation line and a blank line before a statement whose trailing line comment moves above it.
 */
class StrictConvergenceRegressionsTest {

    private static final FormatterConfig DEFAULTS = FormatterConfig.defaults();

    /** ClosingParenAlignmentTest shape: balanced wrap, closers inline, 80 columns. */
    private static final FormatterConfig INLINE_CLOSERS_80 =
            FormatterConfig.builder()
                    .wrapStyle(WrapStyle.BALANCED)
                    .closingParenOnNewLine(false)
                    .lineLength(80)
                    .indentSize(4)
                    .build();

    /** SurrogateCharLiteralReproducerTest shape: the ternary is the only argument of a wrapped call. */
    private static final String TERNARY_ARGUMENT = """
            class T {
                void m() {
                    assertThat(output).contains(input.contains("assert") ? "        assert ok : \\"xxxxxxxxxxxxx\\\\200\\";" : "    String s = \\"xxxxxxxxxxxxxxxxxx\\\\200\\";");
                }
            }
            """;

    /** Each ternary arm sits on its own continuation line and neither literal is chunked. */
    private static final String EXPECTED_TERNARY_ARGUMENT = """
            class T {
                void m() {
                    assertThat(output)
                        .contains(
                                input.contains("assert")
                                ? "        assert ok : \\"xxxxxxxxxxxxx\\\\200\\\";"
                                : "    String s = \\"xxxxxxxxxxxxxxxxxx\\\\200\\\";"
                        );
                }
            }
            """;

    /** A blank line separates the statement from the next one, which carries a trailing line comment. */
    private static final String BLANK_BEFORE_TRAILING_COMMENT = """
            class C {
                void m() {
                    String input = formatter.format(source);

                    String output = formatter.format(input);

                    assertThat(output).contains("methodB("); // sanity no accidental format collapse
                }
            }
            """;

    /** The comment leads its statement and no blank line separates it from the previous statement. */
    private static final String EXPECTED_BLANK_BEFORE_TRAILING_COMMENT = """
            class C {
                void m() {
                    String input = formatter.format(source);

                    String output = formatter.format(input);
                    // sanity no accidental format collapse
                    assertThat(output).contains("methodB(");
                }
            }
            """;

    /** Control: without a comment on it, the statement keeps its leading blank line. */
    private static final String BLANK_BEFORE_PLAIN_STATEMENT = """
            class C {
                void m() {
                    String output = formatter.format(input);

                    assertThat(output).contains("methodB(");
                }
            }
            """;

    /** Control: a trailing block comment stays after the statement, so the blank line stays too. */
    private static final String BLANK_BEFORE_BLOCK_COMMENT = """
            class C {
                void m() {
                    String output = formatter.format(input);

                    assertThat(output).contains("methodB("); /* sanity */
                }
            }
            """;

    private static String formatStrict(FormatterConfig config, String source) {
        FormatResult result = new FormattingEngine(config).format(source);
        assertThat(result).isInstanceOf(FormatResult.Success.class);
        return ((FormatResult.Success) result).formattedSource();
    }

    private static String formatWithinTwoPasses(FormatterConfig config, String source) {
        // maxConvergencePasses = 1 allows exactly two passes; a 3-pass regression returns NonConvergent.
        FormatResult result = new FormattingEngine(config, 1).format(source);
        assertThat(result).isInstanceOf(FormatResult.Success.class);
        return ((FormatResult.Success) result).formattedSource();
    }

    @Test
    void ternaryArgumentAtContinuationStart_convergesWithinTwoPasses() {
        String twoPass = formatWithinTwoPasses(DEFAULTS, TERNARY_ARGUMENT);
        assertThat(twoPass).isEqualTo(EXPECTED_TERNARY_ARGUMENT);
        assertThat(formatStrict(DEFAULTS, EXPECTED_TERNARY_ARGUMENT)).isEqualTo(EXPECTED_TERNARY_ARGUMENT);
    }

    @Test
    void blankLineBeforeStatementWithTrailingLineComment_convergesWithinTwoPasses() {
        String twoPass = formatWithinTwoPasses(INLINE_CLOSERS_80, BLANK_BEFORE_TRAILING_COMMENT);
        assertThat(twoPass).isEqualTo(EXPECTED_BLANK_BEFORE_TRAILING_COMMENT);
        assertThat(formatStrict(INLINE_CLOSERS_80, EXPECTED_BLANK_BEFORE_TRAILING_COMMENT))
                .isEqualTo(EXPECTED_BLANK_BEFORE_TRAILING_COMMENT);
    }

    @Test
    void blankLineBeforePlainStatement_isKept() {
        String twoPass = formatWithinTwoPasses(INLINE_CLOSERS_80, BLANK_BEFORE_PLAIN_STATEMENT);
        assertThat(twoPass).isEqualTo(BLANK_BEFORE_PLAIN_STATEMENT);
        assertThat(formatStrict(INLINE_CLOSERS_80, BLANK_BEFORE_PLAIN_STATEMENT))
                .isEqualTo(BLANK_BEFORE_PLAIN_STATEMENT);
    }

    @Test
    void blankLineBeforeStatementWithTrailingBlockComment_isKept() {
        String twoPass = formatWithinTwoPasses(INLINE_CLOSERS_80, BLANK_BEFORE_BLOCK_COMMENT);
        assertThat(twoPass).isEqualTo(BLANK_BEFORE_BLOCK_COMMENT);
        assertThat(formatStrict(INLINE_CLOSERS_80, BLANK_BEFORE_BLOCK_COMMENT))
                .isEqualTo(BLANK_BEFORE_BLOCK_COMMENT);
    }
}
