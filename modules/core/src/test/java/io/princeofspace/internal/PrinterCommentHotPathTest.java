package io.princeofspace.internal;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression coverage for the four printer hot paths optimized for issue #188:
 * {@code prepareSemicolonSuffix}, {@code takeExpressionBoundaryComments},
 * {@code chainHasLineOrBlockComments} and {@code hasLineOrBlockCommentPrintedBeforeNode}.
 *
 * <p>Every exact-output case pins formatter behavior captured on the unoptimized base and
 * checks idempotency, so a scan-avoiding fast path that drops, moves or re-orders a
 * comment fails here.
 */
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
class PrinterCommentHotPathTest {

    private final Formatter formatter = new Formatter(FormatterConfig.defaults());

    private void assertFormatsTo(String source, String expected) {
        String once = formatter.format(source);
        assertThat(once).isEqualTo(expected);
        assertThat(formatter.format(once)).isEqualTo(once);
    }

    // --- prepareSemicolonSuffix: trailing suffix present and absent ---

    @Test
    void semicolonSuffix_trailingLineCommentPrintsAsLeading() {
        assertFormatsTo(
                """
                class T {
                    void m(int a) {
                        a += 2; // keep
                    }
                }
                """,
                """
                class T {
                    void m(int a) {
                        // keep
                        a += 2;
                    }
                }
                """);
    }

    @Test
    void semicolonSuffix_keepsTrailingBlockCommentAfterSemicolon() {
        assertFormatsTo(
                """
                class T {
                    void m(int a) {
                        a += 2; /* keep */
                    }
                }
                """,
                """
                class T {
                    void m(int a) {
                        a += 2; /* keep */
                    }
                }
                """);
    }

    @Test
    void semicolonSuffix_plainStatementsUnchanged() {
        assertFormatsTo(
                """
                class T {
                    void m(int a) {
                        a += 2;
                        a += 3;
                    }
                }
                """,
                """
                class T {
                    void m(int a) {
                        a += 2;
                        a += 3;
                    }
                }
                """);
    }

    @Test
    void semicolonSuffix_returnAndThrowTrailingCommentsBecomeLeading() {
        assertFormatsTo(
                """
                class T {
                    int m(int a) throws Exception {
                        if (a < 0) throw new IllegalStateException(); // bad
                        return a; // why
                    }
                }
                """,
                """
                class T {
                    int m(int a) throws Exception {
                        if (a < 0) {
                            // bad
                            throw new IllegalStateException();
                        }
                        // why
                        return a;
                    }
                }
                """);
    }

    @Test
    void semicolonSuffix_keepsArrowSwitchTrailingCommentAfterSemicolon() {
        assertFormatsTo(
                """
                class T {
                    void m(int a) {
                        switch (a) {
                            case 1 -> System.out.println(a); // one
                            default -> System.out.println(0);
                        }
                    }
                }
                """,
                """
                class T {
                    void m(int a) {
                        switch (a) {
                            case 1 -> System.out.println(a); // one
                            default -> System.out.println(0);
                        }
                    }
                }
                """);
    }

    @Test
    void semicolonSuffix_statementWithInnerCommentAndNoTrailing() {
        // hasCommentInside is true while trailing is empty: the suffix short circuit must
        // not disturb printing of comments inside the statement.
        assertFormatsTo(
                """
                class T {
                    void m() {
                        call(a, /* mid */ b);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(a, /* mid */ b);
                    }
                }
                """);
    }

    @Test
    void semicolonSuffix_superTrailingLineCommentPrintsAsLeading() {
        assertFormatsTo(
                """
                class T extends S {
                    T() {
                        super(); // up
                    }
                }
                """,
                """
                class T extends S {
                    T() {
                        // up
                        super();
                    }
                }
                """);
    }

    // --- takeExpressionBoundaryComments: argument boundaries ---

    @Test
    void boundary_keepsCommentBetweenArguments() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        call(a, /* mid */ b);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(a, /* mid */ b);
                    }
                }
                """);
    }

    @Test
    void boundary_keepsCommentBeforeFirstArgument() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        call(/* lead */ a, b);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(/* lead */ a, b);
                    }
                }
                """);
    }

    @Test
    void boundary_plainArgumentsUnchanged() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        call(a, b, c);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(a, b, c);
                    }
                }
                """);
    }

    @Test
    void boundary_keepsCommentInsideLambdaArgument() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        call(items, x -> {
                            /* inside */
                            return x.trim();
                        }, y -> y);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(items, x -> {
                            /* inside */
                            return x.trim();
                        }, y -> y);
                    }
                }
                """);
    }

    @Test
    void boundary_keepsInitializerPrefixComment() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        int x = /* c */ 1;
                    }
                }
                """,
                """
                class T {
                    void m() {
                        int x = /* c */ 1;
                    }
                }
                """);
    }

    // --- chainHasLineOrBlockComments: chain wrapping decisions ---

    @Test
    void chain_shortPlainChainStaysInline() {
        assertFormatsTo(
                """
                class T {
                    String m(Items items) {
                        return items.stream().map(f).collect(c);
                    }
                }
                """,
                """
                class T {
                    String m(Items items) {
                        return items.stream().map(f).collect(c);
                    }
                }
                """);
    }

    @Test
    void chain_dotCommentForcesWrappedLayout() {
        assertFormatsTo(
                """
                class T {
                    void m(Items items) {
                        items.stream() /* c */.map(f);
                    }
                }
                """,
                """
                class T {
                    void m(Items items) {
                        items
                            .stream()
                            /* c */
                            .map(f);
                    }
                }
                """);
    }

    @Test
    void chain_receiverTrailingLineCommentForcesWrappedLayout() {
        // Fallback ownership: the comment trails the receiver and is captured into a
        // detached data key; the chain must still report comments and keep the comment.
        assertFormatsTo(
                """
                class T {
                    void m() {
                        items.stream() // trail
                                .map(f);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        items
                            .stream()
                            // trail
                            .map(f);
                    }
                }
                """);
    }

    @Test
    void chain_selectorCommentStaysInline() {
        assertFormatsTo(
                """
                class T {
                    void m(Items items) {
                        items.stream().map(/* sel */ f);
                    }
                }
                """,
                """
                class T {
                    void m(Items items) {
                        items.stream().map(/* sel */ f);
                    }
                }
                """);
    }

    @Test
    void chain_callWithoutBaseKeepsLeadingCommentInline() {
        // No chain base expression: the chain wrapper is skipped entirely.
        assertFormatsTo(
                """
                class T {
                    void m() {
                        /* base */ build().start().finish();
                    }
                }
                """,
                """
                class T {
                    void m() {
                        /* base */ build().start().finish();
                    }
                }
                """);
    }

    @Test
    void chain_baseLeadingCommentIsKeptAndIdempotent() {
        String source = """
                class T {
                    void m(Builder b) {
                        /* base */ b.start().finish();
                    }
                }
                """;
        String out = formatter.format(source);
        assertThat(out).contains("/* base */");
        assertThat(out).contains(".start()");
        assertThat(out).contains(".finish()");
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    @Test
    void chain_longPlainChainFormatsAndIsIdempotent() {
        int links = 120;
        StringBuilder src = new StringBuilder("class T {\n    Object m(B b) {\n        return b.s0()");
        for (int i = 1; i <= links; i++) {
            src.append("\n                .s").append(i).append("()");
        }
        src.append(";\n    }\n}\n");
        String out = formatter.format(src.toString());
        for (int i = 1; i <= links; i++) {
            assertThat(out).contains(".s" + i + "()");
        }
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    @Test
    void chain_longCommentedChainKeepsEveryComment() {
        int links = 40;
        StringBuilder src = new StringBuilder("class T {\n    Object m(B b) {\n        return b.s0()");
        for (int i = 1; i <= links; i++) {
            src.append("\n                /* k").append(i).append(" */ .s").append(i).append("()");
        }
        src.append(";\n    }\n}\n");
        String out = formatter.format(src.toString());
        for (int i = 1; i <= links; i++) {
            assertThat(out).contains("/* k" + i + " */");
            assertThat(out).contains(".s" + i + "()");
        }
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    // --- hasLineOrBlockCommentPrintedBeforeNode: blank-line decisions ---

    @Test
    void blankLine_beforePlainStatementIsPreserved() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        int a = 1;

                        int b = 2;
                    }
                }
                """,
                """
                class T {
                    void m() {
                        int a = 1;

                        int b = 2;
                    }
                }
                """);
    }

    @Test
    void blankLine_beforeStatementWithInlineCommentIsPreserved() {
        // The inline comment is captured away from the statement subtree before printing,
        // so the blank-line check sees no comment printed before the statement body.
        assertFormatsTo(
                """
                class T {
                    void m() {
                        int a = 1;

                        int b = /* c */ 2;
                    }
                }
                """,
                """
                class T {
                    void m() {
                        int a = 1;

                        int b = /* c */ 2;
                    }
                }
                """);
    }

    @Test
    void blankLine_beforeLeadingCommentStatementIsSuppressed() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        int a = 1;

                        // note
                        int b = 2;
                    }
                }
                """,
                """
                class T {
                    void m() {
                        int a = 1;
                        // note
                        int b = 2;
                    }
                }
                """);
    }

    @Test
    void blankLine_insideLambdaBodyFollowsSameRules() {
        assertFormatsTo(
                """
                class T {
                    void m(List<String> items) {
                        items.forEach(x -> {
                            int a = 1;

                            int b = /* c */ 2;
                        });
                    }
                }
                """,
                """
                class T {
                    void m(List<String> items) {
                        items.forEach(x -> {
                            int a = 1;

                            int b = /* c */ 2;
                        });
                    }
                }
                """);
        assertFormatsTo(
                """
                class T {
                    void m(List<String> items) {
                        items.forEach(x -> {
                            int a = 1;

                            int b = 2;
                        });
                    }
                }
                """,
                """
                class T {
                    void m(List<String> items) {
                        items.forEach(x -> {
                            int a = 1;

                            int b = 2;
                        });
                    }
                }
                """);
    }

    @Test
    void blankLine_nestedLambdaWithLeadingCommentIsSuppressed() {
        assertFormatsTo(
                """
                class T {
                    void m(List<String> items) {
                        items.forEach(x -> {
                            System.out.println(x);

                            // nested leading
                            System.out.println(x);
                        });
                    }
                }
                """,
                """
                class T {
                    void m(List<String> items) {
                        items.forEach(x -> {
                            System.out.println(x);
                            // nested leading
                            System.out.println(x);
                        });
                    }
                }
                """);
    }
}
