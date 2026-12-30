package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Rule 9 and TDR-038: blank lines around statements and their comments come from the source. */
class StatementBlankLinePreservationTest {

    private final Formatter formatter = new Formatter(FormatterConfig.defaults());

    @Test
    void keepsSourceBlankLineBetweenStatementsOfColonStyleCase() {
        String input = """
                class T {
                    int m(int x) {
                        switch (x) {
                            case 1:
                                a();
                                b();

                                c(); // explains c


                                d();
                                break;
                            default:
                                a();

                                // explains b
                                b();
                        }
                        return switch (x) {
                            case 1:
                                a();

                                yield 1;
                            default:
                                yield 2;
                        };
                    }
                }
                """;
        String expected = """
                class T {
                    int m(int x) {
                        switch (x) {
                            case 1:
                                a();
                                b();

                                // explains c
                                c();

                                d();
                                break;
                            default:
                                a();

                                // explains b
                                b();
                        }
                        return switch (x) {
                            case 1:
                                a();

                                yield 1;
                            default:
                                yield 2;
                        };
                    }
                }
                """;

        assertFormatsTo(input, expected);
    }

    @Test
    void keepsSourceBlankLineBetweenCommentAndStatement() {
        String input = """
                class T {
                    void m(int x) {
                        // first section

                        a();
                        /* second section */

                        b();
                        Runnable r = () -> {
                            // in lambda

                            c();
                        };
                        switch (x) {
                            case 1:
                                // in case

                                d();
                        }
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsSourceBlankLineBetweenTwoCommentsInOneStatementGap() {
        String input = """
                class T {
                    void m(int x) {
                        a();
                        // section

                        // explains b
                        b();
                        switch (x) {
                            case 1:
                                c();
                                // section

                                /* explains d */
                                d();
                        }
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsSourceBlankLineBeforeCommentThatEndsBlock() {
        String input = """
                class T {
                    void m(int x) {
                        while (x > 0) {
                            a();

                            // ends the loop

                            // in two parts
                        }
                        switch (x) {
                            default:
                                b();

                                // ends the case
                        }
                        c();

                        // ends the method
                    }

                    void onlyComments() {
                        // nothing yet

                        // but soon
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void addsNoBlankLineAroundAdjacentComments() {
        String input = """
                class T {
                    void m(int x) {
                        // first
                        a();
                        // section
                        // explains b
                        b();
                        switch (x) {
                            case 1:
                                // first
                                a();
                                // section
                                /* explains b */
                                b();
                                // ends the case
                        }
                        // ends the method
                    }
                }
                """;

        assertFormatsTo(input, input);
    }

    @Test
    void keepsSourceBlankLineAfterLineCommentThatEndsInOpeningBrace() {
        String input = """
                class T {
                    void m() {
                        // if (ready) {

                        a();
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
