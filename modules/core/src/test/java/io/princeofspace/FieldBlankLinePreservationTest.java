package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Rule 9: blank lines between consecutive fields come from the source. */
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

    private void assertFormatsTo(String input, String expected) {
        String output = formatter.format(input);

        assertThat(output).isEqualTo(expected);
        assertThat(formatter.format(output)).isEqualTo(output);
    }
}
