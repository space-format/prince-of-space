package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R10: a comment written after a closing brace, or a {@code do} loop's {@code while (...);}, stays on that line,
 * also when the statement was written with its last part on one line.
 */
class StatementSuffixCommentTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .javaLanguageLevel(JavaLanguageLevel.of(21))
            .build();

    private record Shape(String name, String input, String expected) {
        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Shape> statementEndings() {
        return Stream.of(
                new Shape("catch", """
                        try {
                            a();
                        } catch (E e) { c(); } // note
                        """, """
                        try {
                            a();
                        } catch (E e) {
                            c();
                        } // note
                        """),
                new Shape("finally", """
                        try {
                            a();
                        } finally { c(); } // note
                        """, """
                        try {
                            a();
                        } finally {
                            c();
                        } // note
                        """),
                new Shape("else", """
                        if (x) {
                            a();
                        } else { c(); } // note
                        """, """
                        if (x) {
                            a();
                        } else {
                            c();
                        } // note
                        """),
                new Shape("else if", """
                        if (x) {
                            a();
                        } else if (y) { c(); } // note
                        """, """
                        if (x) {
                            a();
                        } else if (y) {
                            c();
                        } // note
                        """),
                new Shape("do-while", """
                        do {
                            a();
                        } while (x); // note
                        """, """
                        do {
                            a();
                        } while (x); // note
                        """),
                new Shape("empty catch", """
                        try {
                            a();
                        } catch (E e) {} // note
                        """, """
                        try {
                            a();
                        } catch (E e) {
                        } // note
                        """),
                new Shape("block comment before the line comment", """
                        try {
                            a();
                        } catch (E e) { c(); } /* first */ // note
                        """, """
                        try {
                            a();
                        } catch (E e) {
                            c();
                        } /* first */ // note
                        """),
                new Shape("nested closers", """
                        if (x) {
                            try {
                                a();
                            } catch (E e) { c(); } } // note
                        """, """
                        if (x) {
                            try {
                                a();
                            } catch (E e) {
                                c();
                            }
                        } // note
                        """),
                new Shape("wrapped loop header", """
                        while (x
                                && y) { a(); } // note
                        """, """
                        while (x && y) {
                            a();
                        } // note
                        """),
                new Shape("wrapped for header", """
                        for (int i = 0;
                                i < n; i++) { a(); } // note
                        """, """
                        for (int i = 0; i < n; i++) {
                            a();
                        } // note
                        """),
                new Shape("wrapped for-each header", """
                        for (A a :
                                as) { a(); } // note
                        """, """
                        for (A a : as) {
                            a();
                        } // note
                        """),
                new Shape("synchronized", """
                        synchronized (x)
                        { a(); } // note
                        """, """
                        synchronized (x) {
                            a();
                        } // note
                        """),
                new Shape("plain block", """
                        {
                            a(); } // note
                        """, """
                        {
                            a();
                        } // note
                        """),
                new Shape("local class", """
                        class L {
                            int f() { return 1; } } // note
                        """, """
                        class L {
                            int f() {
                                return 1;
                            }
                        } // note
                        """),
                new Shape("switch", """
                        switch (x) {
                            case 1: a(); break; } // note
                        """, """
                        switch (x) {
                            case 1:
                                a();
                                break;
                        } // note
                        """));
    }

    @ParameterizedTest
    @MethodSource("statementEndings")
    void commentStaysBesideTheStatement_beforeTheNextOne(Shape shape) {
        assertFormatting(
                inMethod(shape.input() + "next();\n"),
                inMethod(shape.expected() + "next();\n"));
    }

    @ParameterizedTest
    @MethodSource("statementEndings")
    void commentStaysBesideTheStatement_atTheEndOfItsBlock(Shape shape) {
        assertFormatting(inMethod(shape.input()), inMethod(shape.expected()));
    }

    @Test
    void commentStaysBesideTheStatement_inAnUnbracedLoopBody() {
        assertFormatting(
                inMethod("""
                        for (A a : as)
                            if (x) {
                                a();
                            } else { c(); } // note
                        next();
                        """),
                inMethod("""
                        for (A a : as) {
                            if (x) {
                                a();
                            } else {
                                c();
                            } // note
                        }
                        next();
                        """));
    }

    @Test
    void commentBesideAOneLineUnbracedBody_staysBesideItsBrace() {
        assertFormatting(
                inMethod("""
                        for (A a : as)
                            if (x) { a(); } // note
                        next();
                        """),
                inMethod("""
                        for (A a : as) {
                            if (x) {
                                a();
                            } // note
                        }
                        next();
                        """));
    }

    @Test
    void commentBesideAOneLineLabeledStatement_staysWithThatStatement() {
        assertConvergedFormatting(
                inMethod("""
                        outer:
                        while (x) { a(); } // note
                        next();
                        """),
                inMethod("""
                        outer: while (x) {
                            a();
                        } // note
                        next();
                        """));
    }

    @Test
    void commentAfterTheEnclosingMethodOnTheClosingLine_staysAfterTheMethod() {
        Formatter formatter = new Formatter(CONFIG);
        String formatted = formatter.format("""
                class T {
                    void m() {
                        do {
                            a();
                        } while (x); } // note
                }
                """);
        assertThat(formatted).containsOnlyOnce("// note").contains("\n    } // note\n");
        assertThat(formatter.format(formatted)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @MethodSource("statementEndings")
    void commentStaysBesideTheStatement_atTheEndOfANonFinalCase(Shape shape) {
        assertFormatting(
                inMethod("switch (k) {\n    case 1:\n" + shape.input().indent(8) + "    default:\n        next();\n}\n"),
                inMethod("switch (k) {\n    case 1:\n" + shape.expected().indent(8) + "    default:\n        next();\n}\n"));
    }

    @Test
    void commentStaysBesideTheStatement_atTheEndOfANonFinalSwitchExpressionCase() {
        assertFormatting(
                inMethod("""
                        int i = switch (k) {
                            case 1:
                                if (x) {
                                    yield 1;
                                } else { yield 2; } // note
                            default:
                                yield 3;
                        };
                        """),
                inMethod("""
                        int i = switch (k) {
                            case 1:
                                if (x) {
                                    yield 1;
                                } else {
                                    yield 2;
                                } // note
                            default:
                                yield 3;
                        };
                        """));
    }

    @Test
    void commentStaysBesideTheStatement_atTheEndOfTheFinalCase() {
        assertFormatting(
                inMethod("""
                        switch (k) {
                            default:
                                if (x) {
                                    a();
                                } else { c(); } // note
                        }
                        """),
                inMethod("""
                        switch (k) {
                            default:
                                if (x) {
                                    a();
                                } else {
                                    c();
                                } // note
                        }
                        """));
    }

    @Test
    void commentBesideAOneLineUnbracedBody_atTheEndOfANonFinalCase_staysWithThatBody() {
        assertFormatting(
                inMethod("""
                        switch (k) {
                            case 1:
                                if (x)
                                    break; // one
                            case 2:
                                for (A a : as)
                                    if (x) { a(); } // two
                            case 3:
                                if (x)
                                    do { a(); } while (y); // three
                            default:
                                next();
                        }
                        """),
                inMethod("""
                        switch (k) {
                            case 1:
                                if (x) {
                                    // one
                                    break;
                                }
                            case 2:
                                for (A a : as) {
                                    if (x) {
                                        a();
                                    } // two
                                }
                            case 3:
                                if (x) {
                                    do {
                                        a();
                                    } while (y); // three
                                }
                            default:
                                next();
                        }
                        """));
    }

    @Test
    void repeatedCommentText_atTheEndOfANonFinalCase_keepsBothComments() {
        assertFormatting(
                inMethod("""
                        switch (k) {
                            case 1:
                                if (x) {
                                    // note
                                    a();
                                } else { c(); } // note
                            default:
                                next();
                        }
                        """),
                inMethod("""
                        switch (k) {
                            case 1:
                                if (x) {
                                    // note
                                    a();
                                } else {
                                    c();
                                } // note
                            default:
                                next();
                        }
                        """));
    }

    @Test
    void javadocStyleCommentBeforeTheLineComment_keepsItsPlaceAtTheEndOfANonFinalCase() {
        assertFormatting(
                inMethod("""
                        switch (k) {
                            case 1:
                                if (x) {
                                    a();
                                } else { c(); } /** first */ // note
                            default:
                                next();
                        }
                        """),
                inMethod("""
                        switch (k) {
                            case 1:
                                if (x) {
                                    a();
                                } else {
                                    c();
                                } /** first */ // note
                            default:
                                next();
                        }
                        """));
    }

    @Test
    void commentsOnTheirOwnLinesAfterACase_goToTheNextLabel() {
        assertFormatting(
                inMethod("""
                        switch (k) {
                            case 1:
                                try {
                                    a();
                                } catch (E e) { c(); } // note
                                // about two
                            case 2:
                                b();
                        }
                        """),
                inMethod("""
                        switch (k) {
                            case 1:
                                try {
                                    a();
                                } catch (E e) {
                                    c();
                                } // note
                            // about two
                            case 2:
                                b();
                        }
                        """));
    }

    @Test
    void commentBesideAOneLineStatement_atTheEndOfANonFinalCase_staysWithThatStatement() {
        assertFormatting(
                inMethod("""
                        switch (k) {
                            case 1: break; // about one
                            case 2:
                                a();
                                break; // about the break
                            case 3:
                                if (x) { a(); } // about the call
                            default:
                                b();
                        }
                        """),
                inMethod("""
                        switch (k) {
                            // about one
                            case 1:
                                break;
                            case 2:
                                a();
                                // about the break
                                break;
                            case 3:
                                if (x) {
                                    a();
                                } // about the call
                            default:
                                b();
                        }
                        """));
    }

    @Test
    void commentStaysBesideTheBrace_ofMembersTypesAndArrowRules() {
        assertFormatting(
                """
                class T {
                    static { a(); } // static
                    T() {
                    } // constructor
                    void m(int k) {
                        switch (k) {
                            case 1 -> { a(); } /* one */ // rule
                            default -> {
                            } //// rule
                        } // switch
                    } // m
                    enum E {
                        A {
                            void f() {}
                        } // A
                    } // E
                    @interface N {} // N
                    interface I {
                    } /// I
                } // T
                """,
                """
                class T {
                    static {
                        a();
                    } // static

                    T() {
                    } // constructor

                    void m(int k) {
                        switch (k) {
                            case 1 -> {
                                a();
                            } /* one */ // rule
                            default -> {
                            } //// rule
                        } // switch
                    } // m

                    enum E {
                        A {
                            void f() {}
                        } // A
                    } // E

                    @interface N {
                    } // N

                    interface I {
                    } /// I
                } // T
                """);
    }

    @Test
    void commentStaysBesideTheBrace_beforeTheKeywordThatContinuesTheStatement() {
        assertFormatting(
                inMethod("""
                        try {
                            a();
                        } // try
                        catch (E e) {
                            b();
                        } // catch
                        finally {
                            c();
                        } // finally
                        do {
                            a();
                        } // body
                        while (x);
                        """),
                inMethod("""
                        try {
                            a();
                        } // try
                        catch (E e) {
                            b();
                        } // catch
                        finally {
                            c();
                        } // finally
                        do {
                            a();
                        } // body
                        while (x);
                        """));
    }

    @Test
    void commentsOnTheirOwnLines_stayBeforeCatchFinallyAndWhile() {
        String source = inMethod("""
                try {
                    a();
                }
                // about the catch
                catch (E e) {
                    b();
                }
                /* about the finally */
                finally {
                    c();
                }
                do {
                    a();
                }
                // about the condition
                while (x);
                """);
        assertFormatting(source, source);
    }

    @Test
    void commentAfterTheBraceOfALastArgument_staysBesideIt() {
        assertFormatting(
                inMethod("""
                        run(x -> {
                            a();
                        } // lambda
                        );
                        """),
                inMethod("""
                        run(x -> {
                            a();
                        } // lambda
                        );
                        """));
    }

    @Test
    void commentStaysBesideAnEmptyBodyThatPrintsOnOneLine() {
        String source = inMethod("""
                Runnable r = new Runnable() {
                    public void run() {} // run
                };
                Runnable empty = () -> {} // lambda
                ;
                """);
        String formatted = new Formatter(CONFIG).format(source);
        assertThat(formatted).contains("public void run() {} // run\n", "() -> {} // lambda\n")
                .containsOnlyOnce("// run").containsOnlyOnce("// lambda");
        assertThat(new Formatter(CONFIG).format(formatted)).isEqualTo(formatted);
    }

    @Test
    void commentAfterTheLastBraceOfACompactSourceFile_printsOnce() {
        assertSingleCopy(25, false, """
                void main() {
                } // end
                """, """
                void main() {} // end
                """);
    }

    @Test
    void commentAfterAModuleBrace_staysBesideIt() {
        assertSingleCopy(21, false, """
                module example { requires a; } // end
                """, """
                module example {
                    requires a;
                } // end
                """);
    }

    @Test
    void commentsInTheKeywordGap_keepTheirLines() {
        assertFormatting(inMethod("""
                try {
                    a();
                } /* note */
                catch (E e) {
                }
                /// own
                finally {
                }
                """), inMethod("""
                try {
                    a();
                } /* note */
                catch (E e) {
                }
                /// own
                finally {
                }
                """));
    }

    @Test
    void commentStaysBesideItsOwnBrace_whenTheOuterBodyGainsBraces() {
        assertFormatting(inMethod("""
                do do { a(); } while (inner); // inner
                while (outer);
                if (x) do { a(); } while (y); // loop
                else b();
                if (x) for (;;) {} // for
                else b();
                """), inMethod("""
                do {
                    do {
                        a();
                    } while (inner); // inner
                } while (outer);
                if (x) {
                    do {
                        a();
                    } while (y); // loop
                } else {
                    b();
                }
                if (x) {
                    for (; ; ) {
                    } // for
                } else {
                    b();
                }
                """));
    }

    @Test
    void commentStaysBesideTheBrace_beforeAStandaloneSemicolon() {
        assertFormatting(inMethod("""
                if (x) { a(); } // if
                ;
                do { a(); } while (x); // do
                ;
                """), inMethod("""
                if (x) {
                    a();
                } // if
                ;
                do {
                    a();
                } while (x); // do
                ;
                """));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void commentStaysOnTheLineOfAnEnumConstantsBraceAndSeparators(boolean trailingCommas) {
        String comma = trailingCommas ? "," : "";
        assertSingleCopy(21, trailingCommas, """
                enum E {
                    A { void f() {} }, // a
                    B { void f() {} } /* first */ // b
                }
                enum F {
                    A { void f() {} }, // last
                    ;
                    int x;
                }
                enum G {
                    A { void f() {} } // brace
                    ; // semicolon
                    int x;
                }
                """, """
                enum E {
                    A {
                        void f() {}
                    }, // a
                    B {
                        void f() {}
                    }<comma> /* first */ // b
                }

                enum F {
                    A {
                        void f() {}
                    }<comma>; // last
                    int x;
                }

                enum G {
                    A {
                        void f() {}
                    }<comma> // brace
                    ; // semicolon
                    int x;
                }
                """.replace("<comma>", comma));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/* note */", "/* first\n second */"})
    void commentBesideABraceThatDoesNotEndItsLine_isNotMovedBeforeTheKeyword(String comment) {
        String source = inMethod("try {\n    a();\n} " + comment + " finally {\n    b();\n}\n");
        String formatted = new Formatter(CONFIG).format(source);
        // The usual placement puts the comment after the keyword, inside the statement it precedes.
        assertThat(formatted).contains("} finally /* ").containsOnlyOnce(comment.lines().findFirst().orElseThrow());
        assertThat(new Formatter(CONFIG).format(formatted)).isEqualTo(formatted);
    }

    @Test
    void commentsOnEnumLinesWithoutABraceSuffix_keepTheirUsualPlace() {
        assertSingleCopy(21, true, """
                enum E {
                    A, ; // plain
                }
                enum F {
                    A { void f() {} } /* before comma */,
                    B
                }
                """, """
                enum E {
                    // plain
                    A,
                }

                enum F {
                    A {
                        void f() {}
                    },
                    /* before comma */
                    B,
                }
                """);
    }

    @ParameterizedTest
    @ValueSource(strings = {"catch (E e)", "finally", "while (x);"})
    void commentsInAGapThatDoesNotStandApartFromItsKeyword_areAllKeptInOrder(String keyword) {
        for (String gap : new String[] {
            "} /* one\n continued */\n// two\n", "}\n/* one */ /* two */ "
        }) {
            String formatted = formatGap(gap, keyword);
            assertThat(formatted).containsOnlyOnce("one").containsOnlyOnce("two");
            assertThat(formatted.indexOf("one")).isLessThan(formatted.indexOf("two"));
        }
    }

    @Test
    void commentSharingItsLineWithFinally_isNotMovedBeforeIt() {
        String source = inMethod("try {\n    a();\n}\n/* note */ finally {\n    b();\n}\n");
        String formatted = new Formatter(CONFIG).format(source);
        assertThat(formatted).contains("} finally /* note */").containsOnlyOnce("note");
        assertThat(new Formatter(CONFIG).format(formatted)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"catch (E e)", "finally", "while (x);"})
    void commentBesideABrace_staysThereWhenALaterCommentSharesTheKeywordsLine(String keyword) {
        String formatted = formatGap("} // alpha\n// beta\n/* gamma */ ", keyword);
        assertThat(formatted).contains("} // alpha\n")
                .containsOnlyOnce("alpha").containsOnlyOnce("beta").containsOnlyOnce("gamma");
        assertThat(formatted.indexOf("beta")).isLessThan(formatted.indexOf("gamma"));
        assertThat(formatted).containsPattern("\n *// beta\n");
        assertThat(formatted.indexOf("beta")).isLessThan(formatted.indexOf(keyword.split(" ")[0]));
    }

    /** Formats {@code gap} between a brace and {@code keyword}, and asserts that a second format changes nothing. */
    private static String formatGap(String gap, String keyword) {
        boolean loop = keyword.startsWith("while");
        String source = inMethod((loop ? "do {\n    a();\n" : "try {\n    a();\n")
                + gap + keyword + (loop ? "\n" : " {\n}\n"));
        String formatted = new Formatter(CONFIG).format(source);
        assertThat(new Formatter(CONFIG).format(formatted)).isEqualTo(formatted);
        return formatted;
    }

    @ParameterizedTest
    @ValueSource(strings = {"continue;", "break;", "assert y;"})
    void commentBesideAnUnbracedDoBody_staysWithThatStatement(String body) {
        String formatted = new Formatter(CONFIG).format(inMethod("do " + body + " // body\n// own\nwhile (x);\n"));
        assertThat(formatted).doesNotContain("} // body").containsOnlyOnce("// body").containsPattern("\n *// own\n");
        assertThat(formatted.indexOf("// body")).isLessThan(formatted.indexOf('}'));
        assertThat(new Formatter(CONFIG).format(formatted)).isEqualTo(formatted);
    }

    @Test
    void commentAfterASwitchExpressionThatAComparisonContinues_doesNotSwallowIt() {
        assertConvergedFormatting(
                inMethod("return switch (k) {\n    default -> 1;\n} // note\n< 2;\n"),
                inMethod("return switch (k) {\n    default -> 1;\n} // note\n        < 2;\n"));
    }

    static Stream<Shape> commentsAtTheEndOfASwitchBody() {
        return Stream.of(
                new Shape("multi-line block in an empty switch", """
                        switch (k) { /* a
                           b */ } // end
                        """, """
                        switch (k) {
                            /* a
                           b */
                        } // end
                        """),
                new Shape("Javadoc in an empty switch", """
                        switch (k) {
                            /** in */
                        } // end
                        """, """
                        switch (k) {
                            /**
                             * in
                             */
                        } // end
                        """),
                new Shape("line comment in an empty switch", """
                        switch (k) {
                            // in
                        } // end
                        """, """
                        switch (k) {
                            // in
                        } // end
                        """),
                new Shape("own line with nothing beside the brace", """
                        switch (k) {
                            // in
                        }
                        """, """
                        switch (k) {
                            // in
                        }
                        """),
                new Shape("block comment inside and beside", """
                        switch (k) { /* in */ } // end
                        """, """
                        switch (k) {
                            /* in */
                        } // end
                        """),
                new Shape("two block comments", """
                        switch (k) { /* in */ } /* end */
                        """, """
                        switch (k) {
                            /* in */
                        } /* end */
                        """),
                new Shape("Javadoc after the last arrow rule", """
                        switch (k) {
                            case 1 -> m(0);
                            /** later */
                        } // end
                        """, """
                        switch (k) {
                            case 1 -> m(0);
                                /**
                                 * later
                                 */
                        } // end
                        """),
                new Shape("Javadoc after the last rule of a switch expression", """
                        int x = switch (k) {
                            default -> 1;
                            /** later */
                        } // end
                        ;
                        """, """
                        int x = switch (k) {
                            default -> 1;
                                /**
                                 * later
                                 */
                        } // end
                                ;
                        """),
                new Shape("mixed comments after the last arrow rule", """
                        switch (k) {
                            case 1 -> m(0);
                            /** a */
                            // b
                        }
                        """, """
                        switch (k) {
                            case 1 -> m(0);
                                /**
                                 * a
                                 */
                                // b
                        }
                        """),
                new Shape("mixed comments after the last rule of a switch expression", """
                        int x = switch (k) {
                            default -> 1;
                            /// c
                            /* d */
                        };
                        """, """
                        int x = switch (k) {
                            default -> 1;
                                /// c
                                /* d */
                        };
                        """));
    }

    @ParameterizedTest
    @MethodSource("commentsAtTheEndOfASwitchBody")
    void commentAtTheEndOfASwitchBody_staysInsideIt(Shape shape) {
        assertConvergedFormatting(inMethod(shape.input()), inMethod(shape.expected()));
    }

    @Test
    void commentsAfterAnEnumCommaOnItsOwnLine_keepTheirOrder() {
        assertSingleCopy(21, false, """
                enum E {
                    A {
                        int v;
                    } // about A
                    , // after comma
                    ; // after semicolon

                    void q() {}
                }
                """, """
                enum E {
                    A {
                        int v;
                    }; // about A
                    // after comma
                    // after semicolon
                    void q() {}
                }
                """);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/* note */", "/** note */"})
    void commentTheEnumBraceDoesNotKeep_staysBeforeTheSemicolonComment(String comment) {
        String source = "enum E {\n    A { int v; } " + comment + ",\n    ; // y\n    void q() {}\n}\n";
        String formatted = new Formatter(CONFIG).format(source);
        assertThat(formatted).containsOnlyOnce("note").containsOnlyOnce("// y");
        assertThat(formatted.indexOf("note")).isLessThan(formatted.indexOf("// y"));
        assertThat(new Formatter(CONFIG).format(formatted)).isEqualTo(formatted);
    }

    private static void assertSingleCopy(int level, boolean trailingCommas, String input, String expected) {
        FormatterConfig config = FormatterConfig.builder()
                .javaLanguageLevel(JavaLanguageLevel.of(level))
                .trailingCommas(trailingCommas)
                .build();
        assertThat(new Formatter(config, true).format(input)).isEqualTo(expected);
        assertThat(new Formatter(config).format(expected)).isEqualTo(expected);
    }

    private static String inMethod(String statements) {
        return "class T {\n    void m() {\n" + statements.indent(8) + "    }\n}\n";
    }

    private static void assertFormatting(String input, String expected) {
        assertThat(new Formatter(CONFIG, true).format(input)).isEqualTo(expected);
        assertConvergedFormatting(input, expected);
    }

    private static void assertConvergedFormatting(String input, String expected) {
        Formatter formatter = new Formatter(CONFIG);
        assertThat(formatter.format(input)).isEqualTo(expected);
        assertThat(formatter.format(expected)).isEqualTo(expected);
    }
}
