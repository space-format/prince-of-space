package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rule 1 and Rule 10: comments after the last constant or member of an {@code enum} body, and after the last
 * member of an {@code @interface} body, stay inside that body before its closing brace on the first pass and
 * after convergence.
 */
class TypeBodyEndingCommentTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    private record Case(String shape, String input, String expected) {
        @Override
        public String toString() {
            return shape;
        }
    }

    static Stream<Case> enumConstantEndings() {
        return Stream.of(
                new Case("plain constants", """
                        enum ReleaseChannel {
                            STABLE,
                            PREVIEW
                            // internal builds stay out of public channels
                        }
                        """, """
                        enum ReleaseChannel {
                            STABLE,
                            PREVIEW
                            // internal builds stay out of public channels
                        }
                        """),
                new Case("constant with constructor arguments", """
                        enum TimeoutTier {
                            FAST(100),
                            STANDARD(500)
                            // batch jobs configure their own deadline
                        }
                        """, """
                        enum TimeoutTier {
                            FAST(100),
                            STANDARD(500)
                            // batch jobs configure their own deadline
                        }
                        """),
                new Case("constant with anonymous class body", """
                        enum HashStrategy {
                            SHA256 {
                                @Override
                                public String toString() {
                                    return "sha-256";
                                }
                            }
                            // legacy MD5 intentionally omitted
                        }
                        """, """
                        enum HashStrategy {
                            SHA256 {
                                @Override
                                public String toString() {
                                    return "sha-256";
                                }
                            }
                            // legacy MD5 intentionally omitted
                        }
                        """),
                new Case("trailing comma after last constant", """
                        enum Region {
                            APAC,
                            EMEA,
                            // AMERICAS moves here after cutover
                        }
                        """, """
                        enum Region {
                            APAC,
                            EMEA
                            // AMERICAS moves here after cutover
                        }
                        """),
                new Case("semicolon after constants without members", """
                        enum Mode {
                            READ,
                            WRITE;
                            // no instance helpers needed
                        }
                        """, """
                        enum Mode {
                            READ,
                            WRITE
                            // no instance helpers needed
                        }
                        """),
                new Case("semicolon inline comment followed by ending comment", """
                        enum Lifecycle {
                            STARTING,
                            RUNNING; // end of states
                            // transitions live in StateMachine
                        }
                        """, """
                        enum Lifecycle {
                            STARTING,
                            RUNNING; // end of states
                            // transitions live in StateMachine
                        }
                        """),
                new Case("block, Javadoc, Markdown and repeated comments after constants", """
                        enum Protocol {
                            HTTP,
                            HTTPS
                            /* reserved for experimental transports */
                            /** Trailing Javadoc before closing brace. */
                            /// Markdown note at the tail.
                            // end of constants
                            // end of constants
                        }
                        """, """
                        enum Protocol {
                            HTTP,
                            HTTPS
                            /* reserved for experimental transports */
                            /**
                             * Trailing Javadoc before closing brace.
                             */
                            /// Markdown note at the tail.
                            // end of constants
                            // end of constants
                        }
                        """));
    }

    static Stream<Case> enumMemberEndings() {
        return Stream.of(
                new Case("after field", """
                        enum LogLevel {
                            INFO,
                            ERROR;
                            final int code = 1;
                            // wire codes match the protocol spec
                        }
                        """, """
                        enum LogLevel {
                            INFO,
                            ERROR;
                            final int code = 1;
                            // wire codes match the protocol spec
                        }
                        """),
                new Case("after method", """
                        enum LogLevel {
                            INFO,
                            ERROR;

                            boolean isError() {
                                return this == ERROR;
                            }
                            // severity ordering relies on declaration order
                        }
                        """, """
                        enum LogLevel {
                            INFO,
                            ERROR;
                            boolean isError() {
                                return this == ERROR;
                            }
                            // severity ordering relies on declaration order
                        }
                        """),
                new Case("after abstract method", """
                        enum Operation {
                            PLUS {
                                @Override
                                int apply(int a, int b) {
                                    return a + b;
                                }
                            };

                            abstract int apply(int a, int b);
                            // binary operators only
                        }
                        """, """
                        enum Operation {
                            PLUS {
                                @Override
                                int apply(int a, int b) {
                                    return a + b;
                                }
                            };
                            abstract int apply(int a, int b);
                            // binary operators only
                        }
                        """),
                new Case("after constructor", """
                        enum Port {
                            HTTP(80);

                            Port(int number) {
                                if (number <= 0) {
                                    throw new IllegalArgumentException();
                                }
                            }
                            // privileged ports bind at startup
                        }
                        """, """
                        enum Port {
                            HTTP(80);
                            Port(int number) {
                                if (number <= 0) {
                                    throw new IllegalArgumentException();
                                }
                            }
                            // privileged ports bind at startup
                        }
                        """),
                new Case("after static initializer", """
                        enum Registry {
                            INSTANCE;

                            static {
                                System.lineSeparator();
                            }
                            // eager hook registration ends here
                        }
                        """, """
                        enum Registry {
                            INSTANCE;
                            static {
                                System.lineSeparator();
                            }
                            // eager hook registration ends here
                        }
                        """),
                new Case("after nested type", """
                        enum Codec {
                            JSON;

                            static final class Options {
                                int limit;
                            }
                            // streaming helpers live in Options
                        }
                        """, """
                        enum Codec {
                            JSON;
                            static final class Options {
                                int limit;
                            }
                            // streaming helpers live in Options
                        }
                        """),
                new Case("constant-free enum after field", """
                        enum Constants {
                            ;
                            static final int DEFAULT_PORT = 8080;
                            // utility holder without instances
                        }
                        """, """
                        enum Constants {
                            ;
                            static final int DEFAULT_PORT = 8080;
                            // utility holder without instances
                        }
                        """),
                new Case("same-line comment after multi-line method closing brace", """
                        enum Validator {
                            STRICT;

                            void check(int port) {
                                if (port <= 0) {
                                    throw new IllegalArgumentException();
                                }
                            } // end check
                        }
                        """, """
                        enum Validator {
                            STRICT;
                            void check(int port) {
                                if (port <= 0) {
                                    throw new IllegalArgumentException();
                                }
                            }
                            // end check
                        }
                        """),
                new Case("block, Javadoc, Markdown and repeated comments after member", """
                        enum ServiceState {
                            READY;
                            int code;
                            /* tail block */
                            /** Tail Javadoc. */
                            /// Tail Markdown.
                            // end of enum
                            // end of enum
                        }
                        """, """
                        enum ServiceState {
                            READY;
                            int code;
                            /* tail block */
                            /**
                             * Tail Javadoc.
                             */
                            /// Tail Markdown.
                            // end of enum
                            // end of enum
                        }
                        """));
    }

    static Stream<Case> annotationMemberEndings() {
        return Stream.of(
                new Case("after element without default", """
                        class Enclosing {
                            @interface Endpoint {
                                String path();
                                // query parameters bind separately
                            }
                        }
                        """, """
                        class Enclosing {
                            @interface Endpoint {
                                String path();
                                // query parameters bind separately
                            }
                        }
                        """),
                new Case("after element with scalar default", """
                        @interface RetryPolicy {
                            int maxAttempts() default 3;
                            // backoff multiplier uses the global default
                        }
                        """, """
                        @interface RetryPolicy {
                            int maxAttempts() default 3;
                            // backoff multiplier uses the global default
                        }
                        """),
                new Case("after element with array default", """
                        @interface AllowedRoles {
                            String[] value() default {"USER", "ADMIN"};
                            // guest access uses @PublicEndpoint
                        }
                        """, """
                        @interface AllowedRoles {
                            String[] value() default {"USER", "ADMIN"};
                            // guest access uses @PublicEndpoint
                        }
                        """),
                new Case("after constant field", """
                        @interface Limits {
                            int value();

                            int MAX_SIZE = 1024;
                            // unit is bytes
                        }
                        """, """
                        @interface Limits {
                            int value();

                            int MAX_SIZE = 1024;
                            // unit is bytes
                        }
                        """),
                new Case("after nested type", """
                        @interface Audited {
                            Level value() default Level.INFO;

                            enum Level {
                                INFO,
                                WARN
                            }
                            // inner enum avoids a top-level name clash
                        }
                        """, """
                        @interface Audited {
                            Level value() default Level.INFO;

                            enum Level {
                                INFO,
                                WARN
                            }
                            // inner enum avoids a top-level name clash
                        }
                        """),
                new Case("inline block comment after final element semicolon", """
                        @interface Tagged {
                            String value(); /* non-empty tag */
                        }
                        """, """
                        @interface Tagged {
                            String value();
                            /* non-empty tag */
                        }
                        """),
                new Case("annotated @interface with block, Javadoc, Markdown and repeated ending comments", """
                        @Deprecated
                        public @interface FeatureFlag {
                            String name();
                            /* tail block */
                            /** Tail Javadoc. */
                            /// Tail Markdown.
                            // end of annotation
                            // end of annotation
                        }
                        """, """
                        @Deprecated
                        public @interface FeatureFlag {
                            String name();
                            /* tail block */
                            /**
                             * Tail Javadoc.
                             */
                            /// Tail Markdown.
                            // end of annotation
                            // end of annotation
                        }
                        """),
                new Case("empty annotation type body with comment", """
                        @interface Marker {
                            // intentionally has no elements
                        }
                        """, """
                        @interface Marker {
                            // intentionally has no elements
                        }
                        """));
    }

    @ParameterizedTest
    @MethodSource("enumConstantEndings")
    void commentAfterLastEnumConstant_printsBeforeClosingBrace(Case testCase) {
        assertFormatting(CONFIG, testCase.input(), testCase.expected());
    }

    @Test
    void commentAfterLastEnumConstant_withTrailingCommasEnabled_printsAfterCommaBeforeClosingBrace() {
        FormatterConfig trailingCommasConfig = FormatterConfig.builder()
                .javaLanguageLevel(JavaLanguageLevel.of(25))
                .trailingCommas(true)
                .build();
        String input = """
                enum ReleaseChannel {
                    STABLE,
                    PREVIEW
                    // internal builds stay out of public channels
                }
                """;
        String expected = """
                enum ReleaseChannel {
                    STABLE,
                    PREVIEW,
                    // internal builds stay out of public channels
                }
                """;

        assertFormatting(trailingCommasConfig, input, expected);
    }

    @ParameterizedTest
    @MethodSource("enumMemberEndings")
    void commentAfterLastEnumMember_printsBeforeClosingBrace(Case testCase) {
        assertFormatting(CONFIG, testCase.input(), testCase.expected());
    }

    @ParameterizedTest
    @MethodSource("annotationMemberEndings")
    void commentAfterLastAnnotationMember_printsBeforeClosingBrace(Case testCase) {
        assertFormatting(CONFIG, testCase.input(), testCase.expected());
    }

    private static void assertFormatting(FormatterConfig config, String input, String expected) {
        assertThat(new Formatter(config, true).format(input)).isEqualTo(expected);
        Formatter formatter = new Formatter(config);
        assertThat(formatter.format(input)).isEqualTo(expected);
        assertThat(formatter.format(expected)).isEqualTo(expected);
    }
}
