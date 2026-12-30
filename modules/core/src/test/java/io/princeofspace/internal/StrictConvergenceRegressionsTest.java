package io.princeofspace.internal;

import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Regression coverage for strict convergence and comment-adjacent blank lines. */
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

    /** The comment leads its statement and retains the source blank line before it. */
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

    private static final String BLANK_BEFORE_LAMBDA_TRAILING_COMMENT = """
            class C {
                void m() {
                    Runnable r = () -> {
                        String input = formatter.format(source);

                        String output = formatter.format(input); // sanity
                    };
                }
            }
            """;

    private static final String EXPECTED_BLANK_BEFORE_LAMBDA_TRAILING_COMMENT = """
            class C {
                void m() {
                    Runnable r =
                            () -> {
                        String input = formatter.format(source);

                        // sanity
                        String output = formatter.format(input);
                    };
                }
            }
            """;

    private static final String COMMENT_OWNERSHIP_METHOD = """
            class C {
                void m(boolean x) {
                    if (x) {
                        a();
                    } // end if

                    b();

                    a(); /* x
                    y */
                    b();

                    if (x) { a(); } // note

                    b();

                    a();

                    /* own line */
                    b();
                }
            }
            """;

    private static final String EXPECTED_COMMENT_OWNERSHIP_METHOD = """
            class C {
                void m(boolean x) {
                    if (x) {
                        a();
                    }
                    // end if

                    b();

                    a();
                    /* x
                    y */
                    b();

                    // note
                    if (x) {
                        a();
                    }

                    b();

                    a();

                    /* own line */
                    b();
                }
            }
            """;

    private static final String COMMENT_OWNERSHIP_LAMBDA = """
            class C {
                void m(boolean x) {
                    Runnable r = () -> {
                        if (x) {
                            a();
                        } // end if

                        b();

                        a(); /* x
                        y */
                        b();

                        if (x) { a(); } // note

                        b();

                        a();

                        /* own line */
                        b();
                    };
                }
            }
            """;

    private static final String EXPECTED_COMMENT_OWNERSHIP_LAMBDA = """
            class C {
                void m(boolean x) {
                    Runnable r =
                            () -> {
                        if (x) {
                            a();
                        }
                        // end if

                        b();

                        a();
                        /* x
                        y */
                        b();

                        // note
                        if (x) {
                            a();
                        }

                        b();

                        a();

                        /* own line */
                        b();
                    };
                }
            }
            """;

    private static final String NESTED_SUFFIX_METHOD = """
            class C {
                void m(boolean x) {
                    try {
                        a();
                    } catch (E e) { c(); } // ignored

                    b();

                    if (x) {
                        a();
                    } else { c(); } // other

                    b();

                    do {
                        a();
                    } while (x); // again

                    b();
                }
            }
            """;

    private static final String EXPECTED_NESTED_SUFFIX_METHOD = """
            class C {
                void m(boolean x) {
                    try {
                        a();
                    }// ignored
                     catch (E e) {
                        c();
                    }

                    b();

                    if (x) {
                        a();
                    }
                    // other
                    else {
                        c();
                    }

                    b();

                    do {
                        a();
                    } while (// again
                    x);

                    b();
                }
            }
            """;

    private static final String NESTED_SUFFIX_LAMBDA = """
            class C {
                void m(boolean x) {
                    Runnable r = () -> {
                        try {
                            a();
                        } catch (E e) { c(); } // ignored

                        b();

                        if (x) {
                            a();
                        } else { c(); } // other

                        b();

                        do {
                            a();
                        } while (x); // again

                        b();

                        a();

                        /* own line */
                        b();
                    };
                }
            }
            """;

    private static final String EXPECTED_NESTED_SUFFIX_LAMBDA = """
            class C {
                void m(boolean x) {
                    Runnable r =
                            () -> {
                        try {
                            a();
                        }// ignored
                         catch (E e) {
                            c();
                        }

                        b();

                        if (x) {
                            a();
                        }
                        // other
                        else {
                            c();
                        }

                        b();

                        do {
                            a();
                        } while (// again
                        x);

                        b();

                        a();

                        /* own line */
                        b();
                    };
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
    void blankLineBeforeLambdaStatementWithTrailingLineComment_convergesWithinTwoPasses() {
        String twoPass = formatWithinTwoPasses(INLINE_CLOSERS_80, BLANK_BEFORE_LAMBDA_TRAILING_COMMENT);
        assertThat(twoPass).isEqualTo(EXPECTED_BLANK_BEFORE_LAMBDA_TRAILING_COMMENT);
        assertThat(formatStrict(INLINE_CLOSERS_80, EXPECTED_BLANK_BEFORE_LAMBDA_TRAILING_COMMENT))
                .isEqualTo(EXPECTED_BLANK_BEFORE_LAMBDA_TRAILING_COMMENT);
    }

    @Test
    void commentOwnership_inMethod_convergesWithinTwoPasses() {
        String twoPass = formatWithinTwoPasses(INLINE_CLOSERS_80, COMMENT_OWNERSHIP_METHOD);
        assertThat(twoPass).isEqualTo(EXPECTED_COMMENT_OWNERSHIP_METHOD);
        assertThat(formatStrict(INLINE_CLOSERS_80, EXPECTED_COMMENT_OWNERSHIP_METHOD))
                .isEqualTo(EXPECTED_COMMENT_OWNERSHIP_METHOD);
    }

    @Test
    void commentOwnership_inLambda_convergesWithinTwoPasses() {
        String twoPass = formatWithinTwoPasses(INLINE_CLOSERS_80, COMMENT_OWNERSHIP_LAMBDA);
        assertThat(twoPass).isEqualTo(EXPECTED_COMMENT_OWNERSHIP_LAMBDA);
        assertThat(formatStrict(INLINE_CLOSERS_80, EXPECTED_COMMENT_OWNERSHIP_LAMBDA))
                .isEqualTo(EXPECTED_COMMENT_OWNERSHIP_LAMBDA);
    }

    @Test
    void nestedSuffixComments_inMethod_keepBlankLines() {
        String output = formatStrict(INLINE_CLOSERS_80, NESTED_SUFFIX_METHOD);
        assertThat(output).isEqualTo(EXPECTED_NESTED_SUFFIX_METHOD);
        assertThat(formatStrict(INLINE_CLOSERS_80, EXPECTED_NESTED_SUFFIX_METHOD))
                .isEqualTo(EXPECTED_NESTED_SUFFIX_METHOD);
    }

    @Test
    void nestedSuffixComments_inLambda_keepBlankLines() {
        String output = formatStrict(INLINE_CLOSERS_80, NESTED_SUFFIX_LAMBDA);
        assertThat(output).isEqualTo(EXPECTED_NESTED_SUFFIX_LAMBDA);
        assertThat(formatStrict(INLINE_CLOSERS_80, EXPECTED_NESTED_SUFFIX_LAMBDA))
                .isEqualTo(EXPECTED_NESTED_SUFFIX_LAMBDA);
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
