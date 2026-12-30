package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R10: a line comment beside the end of a multi-line statement prints after that statement, even when the
 * statement's last part starts on the same line as the comment.
 * At the end of a colon-style case that another label follows, the comment stays beside the statement.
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
                        }
                        // note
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
                        }
                        // note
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
                        }
                        // note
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
                        }
                        // note
                        """),
                new Shape("do-while", """
                        do {
                            a();
                        } while (x); // note
                        """, """
                        do {
                            a();
                        } while (x);
                        // note
                        """),
                new Shape("empty catch", """
                        try {
                            a();
                        } catch (E e) {} // note
                        """, """
                        try {
                            a();
                        } catch (E e) {
                        }
                        // note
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
                        }
                        /* first */
                        // note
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
                        }
                        // note
                        """),
                new Shape("wrapped loop header", """
                        while (x
                                && y) { a(); } // note
                        """, """
                        while (x && y) {
                            a();
                        }
                        // note
                        """),
                new Shape("wrapped for header", """
                        for (int i = 0;
                                i < n; i++) { a(); } // note
                        """, """
                        for (int i = 0; i < n; i++) {
                            a();
                        }
                        // note
                        """),
                new Shape("wrapped for-each header", """
                        for (A a :
                                as) { a(); } // note
                        """, """
                        for (A a : as) {
                            a();
                        }
                        // note
                        """),
                new Shape("synchronized", """
                        synchronized (x)
                        { a(); } // note
                        """, """
                        synchronized (x) {
                            a();
                        }
                        // note
                        """),
                new Shape("plain block", """
                        {
                            a(); } // note
                        """, """
                        {
                            a();
                        }
                        // note
                        """),
                new Shape("local class", """
                        class L {
                            int f() { return 1; } } // note
                        """, """
                        class L {
                            int f() {
                                return 1;
                            }
                        }
                        // note
                        """),
                new Shape("switch", """
                        switch (x) {
                            case 1: a(); break; } // note
                        """, """
                        switch (x) {
                            case 1:
                                a();
                                break;
                        }
                        // note
                        """));
    }

    @ParameterizedTest
    @MethodSource("statementEndings")
    void commentFollowsTheStatement_beforeTheNextOne(Shape shape) {
        assertFormatting(
                inMethod(shape.input() + "next();\n"),
                inMethod(shape.expected() + "next();\n"));
    }

    @ParameterizedTest
    @MethodSource("statementEndings")
    void commentFollowsTheStatement_atTheEndOfItsBlock(Shape shape) {
        assertFormatting(inMethod(shape.input()), inMethod(shape.expected()));
    }

    @Test
    void commentFollowsTheStatement_inAnUnbracedLoopBody() {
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
                            }
                        }
                        // note
                        next();
                        """));
    }

    @Test
    void commentBesideAOneLineUnbracedBody_staysWithThatBody() {
        assertFormatting(
                inMethod("""
                        for (A a : as)
                            if (x) { a(); } // note
                        next();
                        """),
                inMethod("""
                        for (A a : as) {
                            // note
                            if (x) {
                                a();
                            }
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
                        // note
                        outer: while (x) {
                            a();
                        }
                        next();
                        """));
    }

    @Test
    void commentAfterALaterStatementOnTheClosingLine_followsThatStatementOnce() {
        assertFormatting(
                inMethod("""
                        try {
                            a();
                        } catch (E e) { c(); } if (y) { b(); } // note
                        next();
                        """),
                inMethod("""
                        try {
                            a();
                        } catch (E e) {
                            c();
                        }
                        if (y) {
                            b();
                        }
                        // note
                        next();
                        """));
    }

    @Test
    void commentAfterTheEnclosingMethodOnTheClosingLine_isNotMovedIntoThatMethod() {
        Formatter formatter = new Formatter(CONFIG);
        String formatted = formatter.format("""
                class T {
                    void m() {
                        do {
                            a();
                        } while (x); } // note
                }
                """);
        assertThat(formatted).containsOnlyOnce("// note").doesNotContain("// note\n    }");
        assertThat(formatter.format(formatted)).isEqualTo(formatted);
    }

    @Test
    void commentAfterThousandsOfTokensOnTheClosingLine_isFormatted() {
        Formatter formatter = new Formatter(CONFIG);
        String formatted = formatter.format(inMethod(
                "try {\n    a();\n} catch (E e) { c(); } { int[] v = {" + "1,".repeat(5_000) + "1}; } // note\n"));
        assertThat(formatted).containsOnlyOnce("// note").contains("} catch (E e) {").endsWith("        // note\n    }\n}\n");
        assertThat(formatter.format(formatted)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @MethodSource("statementEndings")
    void commentStaysBesideTheStatement_atTheEndOfANonFinalCase(Shape shape) {
        String expected = shape.expected().replace("\n/* first */", " /* first */").replace("\n// note", " // note");
        assertFormatting(
                inMethod("switch (k) {\n    case 1:\n" + shape.input().indent(8) + "    default:\n        next();\n}\n"),
                inMethod("switch (k) {\n    case 1:\n" + expected.indent(8) + "    default:\n        next();\n}\n"));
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
    void commentFollowsTheStatement_atTheEndOfTheFinalCase() {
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
                                }
                                // note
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
                                    // two
                                    if (x) {
                                        a();
                                    }
                                }
                            case 3:
                                if (x) {
                                    // three
                                    do {
                                        a();
                                    } while (y);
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
                            default:
                                b();
                        }
                        """));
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
