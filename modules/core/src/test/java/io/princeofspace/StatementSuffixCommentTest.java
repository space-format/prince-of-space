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
    void commentAfterAnEnclosingMethod_isNotPrintedInsideTheMethodsLastStatement() {
        assertFormatting(
                """
                class T {
                    void m() {
                        do {
                            a();
                        } while (x); } // note
                }
                """,
                """
                class T {
                    void m() {
                        do {
                            a();
                        } while (x);
                        // note
                    }
                }
                """);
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
