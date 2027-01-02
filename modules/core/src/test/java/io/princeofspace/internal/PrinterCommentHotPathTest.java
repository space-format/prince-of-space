package io.princeofspace.internal;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.testing.DetachedCommentRecorder;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression coverage for the four printer hot paths optimized for issue #188:
 * {@code prepareSemicolonSuffix}, {@code takeExpressionBoundaryComments},
 * {@code chainHasLineOrBlockComments} and {@code firstPrintedAfter}; and for the detaching of
 * printed orphan comments (issue #240).
 *
 * <p>Exact-output cases pin comment placement and blank lines and check idempotency, so a
 * scan-avoiding shortcut that drops, moves or reorders a comment fails here.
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
                        call(a, // mid
                                b);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(a, // mid
                                b);
                    }
                }
                """);
    }

    @Test
    void boundary_keepsLineCommentBeforeComma() {
        // The comment sits before the comma, so only a gap that starts at the previous
        // argument's end, not at the comma, can see it.
        assertFormatsTo(
                """
                class T {
                    void m() {
                        call(a // before comma
                                , b);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(a // before comma
                        , b);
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
                        call( // lead
                                a, b);
                    }
                }
                """,
                """
                class T {
                    void m() {
                        call(
                                // lead
                                a,
                                b);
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
    void boundary_unavailableSourceIndexStillTakesAndDetachesComment() {
        // Parsed without a compilation unit, so the source comment index is unavailable
        // and every fast path must stay conservative.
        MethodCallExpr call = (MethodCallExpr) StaticJavaParser.parseExpression("call(1, /* label */ 2)");
        Comment comment = call.getAllContainedComments().get(0);
        assertThat(comment.getRange()).isPresent();

        assertThat(CommentUtils.takeExpressionBoundaryComments(call.getArgument(1))).containsExactly(comment);
        assertThat(call.getAllContainedComments()).isEmpty();
    }

    @Test
    void boundary_argumentWithoutRangeReturnsEmpty() {
        MethodCallExpr call = new MethodCallExpr("call");
        call.addArgument(new NameExpr("a"));
        Expression argument = call.getArgument(0);
        assertThat(argument.getBegin()).isEmpty();

        assertThat(CommentUtils.takeExpressionBoundaryComments(argument)).isEmpty();
    }

    @Test
    void boundary_previousTokenWithoutRangeFallsBackToArgumentScan() {
        // The previous argument keeps its AST range but its token endpoint is unavailable,
        // so the comma shortcut must fall through to the argument-list scan instead of
        // reporting an empty gap.
        MethodCallExpr call = (MethodCallExpr) StaticJavaParser.parseExpression("call(1, /* label */ 2)");
        Comment comment = call.getAllContainedComments().get(0);
        call.getArgument(0).getTokenRange().orElseThrow().getBegin().setRange(null);

        assertThat(CommentUtils.takeExpressionBoundaryComments(call.getArgument(1))).containsExactly(comment);
        assertThat(call.getAllContainedComments()).isEmpty();
    }

    @Test
    void boundary_scopedReceiverAfterEnclosingCommaIsNotAnArgument() {
        // A scoped receiver after an enclosing comma is not this call's argument: the comma
        // sits outside the owner's token span, so no gap may be derived from it and the
        // enclosing comma's comment must stay with the outer argument.
        MethodCallExpr outer = (MethodCallExpr) StaticJavaParser.parseExpression("call(a, /* z */ x.y())");
        MethodCallExpr inner = (MethodCallExpr) outer.getArgument(1);
        Expression scope = inner.getScope().orElseThrow();
        scope.setComment(new BlockComment(" own "));

        assertThat(CommentUtils.takeExpressionBoundaryComments(scope)).isEmpty();
        assertThat(inner.getComment().orElseThrow().getContent()).contains("z");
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
    void chain_argumentBlockCommentStaysInline() {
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
    void chain_unscopedCallBaseKeepsLeadingCommentInline() {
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
    void chain_longPlainChainReachesPredicateAndStaysInlineAtWideWidth() {
        // At a width that fits the whole chain, mustWrapChain cannot short-circuit and
        // chainHasLineOrBlockComments itself decides the inline layout.
        Formatter wide = new Formatter(FormatterConfig.builder().lineLength(4000).build());
        int links = 60;
        StringBuilder src = new StringBuilder("class T {\n    Object m(B b) {\n        return b");
        StringBuilder expected = new StringBuilder("class T {\n    Object m(B b) {\n        return b");
        for (int i = 1; i <= links; i++) {
            src.append("\n                .s").append(i).append("()");
            expected.append(".s").append(i).append("()");
        }
        src.append(";\n    }\n}\n");
        expected.append(";\n    }\n}\n");
        String out = wide.format(src.toString());
        assertThat(out).isEqualTo(expected.toString());
        assertThat(wide.format(out)).isEqualTo(out);
    }

    @Test
    void chain_longCommentedChainReachesPredicateAtWideWidth() {
        // The comments are captured away from the chain subtree before printing, so the
        // predicate runs at this width and still decides inline; every comment survives.
        Formatter wide = new Formatter(FormatterConfig.builder().lineLength(4000).build());
        int links = 20;
        StringBuilder src = new StringBuilder("class T {\n    Object m(B b) {\n        return b");
        StringBuilder expected = new StringBuilder("class T {\n    Object m(B b) {\n        return b");
        for (int i = 1; i <= links; i++) {
            src.append("\n                .s").append(i).append("(/* k").append(i).append(" */ x)");
            expected.append(".s").append(i).append("(/* k").append(i).append(" */ x)");
        }
        src.append(";\n    }\n}\n");
        expected.append(";\n    }\n}\n");
        String out = wide.format(src.toString());
        assertThat(out).isEqualTo(expected.toString());
        assertThat(wide.format(out)).isEqualTo(out);
    }

    @Test
    void chain_longPlainChainWrapsAtDefaultWidth() {
        int links = 120;
        StringBuilder src = new StringBuilder("class T {\n    Object m(B b) {\n        return b.s0()");
        for (int i = 1; i <= links; i++) {
            src.append("\n                .s").append(i).append("()");
        }
        src.append(";\n    }\n}\n");
        String out = formatter.format(src.toString());
        // Wrapped layout: the base sits alone on the return line and every selector,
        // starting with .s0(), gets its own 12-space-indented line.
        assertThat(out).contains("        return b\n");
        assertThat(out).doesNotContain("return b.s0()");
        for (int i = 0; i <= links; i++) {
            assertThat(out).contains("\n            .s" + i + "()");
        }
        assertThat(out).contains(".s" + links + "();\n");
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    @Test
    void chain_parenLeadingCommentAttachedInsideKeepsWrappedBaseLayout() {
        // The multiline comment sits before the enclosing '(' but is attached inside the
        // argument chain: a source-position window around the chain misses it, so the
        // predicate must consult the attached tree and keep the base wrapped layout.
        assertFormatsTo(
                """
                class T {
                    Object m() {
                        return new Box /* note
                 */ (b.a().b());
                    }
                }
                """,
                """
                class T {
                    Object m() {
                        return new Box(b
                            .a()
                            /* note
                 */
                            .b());
                    }
                }
                """);
    }

    // --- firstPrintedAfter: blank-line decisions ---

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
    void blankLine_beforeLeadingCommentStatementIsPreserved() {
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
    void blankLine_beforeMultilineLeadingCommentIsPreserved() {
        assertFormatsTo(
                """
                class T {
                    void m() {
                        int a = 1;

                        /* note
                 */
                        int b = 2;
                    }
                }
                """,
                """
                class T {
                    void m() {
                        int a = 1;

                        /* note
                 */
                        int b = 2;
                    }
                }
                """);
    }

    @Test
    void blankLine_beforeDescendantFirstLineCommentIsPreserved() {
        // The comment starts on the statement's first line, so it lies after the source gap
        // even though it prints on a later line.
        assertFormatsTo(
                """
                class T {
                    void m() {
                        int a = 1;

                        Object o = new Foo() { /* c */ void f() {} };
                    }
                }
                """,
                """
                class T {
                    void m() {
                        int a = 1;

                        Object o = new Foo() {
                            /* c */
                            void f() {}
                        };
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
    void blankLine_nestedLambdaWithLeadingCommentIsPreserved() {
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

    // --- printed orphan comments ---

    @Test
    void printedCommentsAboveEnumFieldAreDetachedOnceEach() {
        // Detaching them one by one rebuilds the list of the others each time, which took seconds for
        // 2,000 comments. The rebuild detaches a later comment again and again, so the count shows it.
        CompilationUnit unit = StaticJavaParser.parse(
                """
                enum E {
                    ;
                    // one
                    // two
                    // three

                    static int x;
                }
                """);
        DetachedCommentRecorder recorder = new DetachedCommentRecorder();
        unit.registerForSubtree(recorder);

        new PrettyPrinter(FormatterConfig.defaults()).print(unit);

        assertThat(recorder.detached()).containsExactly("one", "two", "three");
    }
}
