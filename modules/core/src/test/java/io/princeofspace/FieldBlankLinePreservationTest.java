package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Rule 9 and TDR-038: blank lines between fields and around their comments come from the source. */
class FieldBlankLinePreservationTest {

    private final Formatter formatter = new Formatter(FormatterConfig.defaults());

    @Test
    void keepsSourceBlankLineBetweenFieldGroups() {
        String input = """
                class T {
                    private static final String ADMIN = "admin";
                    private static final String USER = "user";

                    private static final int LIMIT = 10;

                    private final String name;
                    private int count;
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsFieldsWithoutSourceBlankLineCompact() {
        String input = """
                class T {
                    private int a;
                    // explains b
                    private int b;
                    // explains c
                    // on two lines
                    private int c;
                    /** Documents d. */
                    private int d;
                    @Deprecated
                    private int e;
                }
                """;
        String expected = """
                class T {
                    private int a;
                    // explains b
                    private int b;
                    // explains c
                    // on two lines
                    private int c;
                    /**
                     * Documents d.
                     */
                    private int d;
                    @Deprecated
                    private int e;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void keepsSourceBlankLineBeforeLeadingCommentsOfField() {
        String input = """
                class T {
                    private int a;

                    // explains b
                    private int b;

                    // explains c
                    // on two lines
                    private int c;

                    /** Documents d. */
                    private int d;

                    /* explains e */
                    private int e;

                    @Deprecated
                    private int f;
                }
                """;
        String expected = """
                class T {
                    private int a;

                    // explains b
                    private int b;

                    // explains c
                    // on two lines
                    private int c;

                    /**
                     * Documents d.
                     */
                    private int d;

                    /* explains e */
                    private int e;

                    @Deprecated
                    private int f;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void collapsesSeveralBlankLinesBetweenFieldsToOne() {
        String input = """
                class T {
                    private int a;



                    private int b;
                }
                """;
        String expected = """
                class T {
                    private int a;

                    private int b;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void keepsExactlyOneBlankLineAroundNonFieldMembers() {
        String input = """
                class T {
                    private int a;
                    T() { a = 1; }
                    private int b;
                    void m() {}
                    private int c;
                }
                """;
        String expected = """
                class T {
                    private int a;

                    T() {
                        a = 1;
                    }

                    private int b;

                    void m() {}

                    private int c;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void keepsSourceBlankLineBetweenFieldsInEveryTypeBody() {
        String input = """
                class T {
                    Object anonymous = new Object() {
                        int a;

                        int b;
                    };

                    enum E {
                        X;
                        static final int A = 1;

                        static final int B = 2;
                    }

                    interface I {
                        int A = 1;

                        int B = 2;
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void ignoresStraySemicolonBetweenFields() {
        String input = """
                class T {
                    int a;
                    ;
                    int b;
                    ;

                    int c;
                }
                """;
        String expected = """
                class T {
                    int a;
                    int b;

                    int c;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void ignoresLineBreaksInsideCommentThatStartsOnLineOfPreviousField() {
        String input = """
                class T {
                    int a; /* x
                    y */
                    // explains b
                    int b;
                }
                """;
        String expected = """
                class T {
                    int a;
                    /* x
                    y */
                    // explains b
                    int b;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void keepsSourceBlankLineBetweenCommentAndField() {
        String input = """
                class T {
                    // section

                    int a;
                    // section

                    int b;

                    void m() {}

                    /* section */

                    int c;

                    enum E {
                        X;
                        // section

                        static final int A = 1;
                    }

                    record R(int x) {
                        // section

                        static final int A = 1;
                    }

                    interface I {
                        // section

                        int A = 1;
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsSourceBlankLineBetweenTwoCommentsAboveField() {
        String input = """
                class T {
                    // section

                    // explains a
                    int a;
                    // section

                    /* explains b */
                    int b;
                    Object anonymous = new Object() {
                        // section

                        // explains c
                        int c;
                    };
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsSourceBlankLineAfterCommentThatStartsOnLineOfPreviousField() {
        String input = """
                class T {
                    int a; /* x
                    y */

                    int b;
                }
                """;
        String expected = """
                class T {
                    int a;
                    /* x
                    y */

                    int b;
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void keepsSourceBlankLineAfterInlineCommentThatEndsInOpeningBrace() {
        String input = """
                class T {
                    int a; /* note */ // example {

                    int b;
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsCommentsBelowSemicolonOfEnumWithoutConstants() {
        String input = """
                class T {
                    enum A {
                        ;
                        // section

                        static int a;
                    }

                    enum B {
                        // no constants
                        ;
                        // section

                        // explains b
                        static int b;
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    private void assertFormatsTo(String input, String expected) {
        String output = formatter.format(input);

        assertThat(output).isEqualTo(expected);
        assertThat(formatter.format(output)).isEqualTo(output);
    }
}
