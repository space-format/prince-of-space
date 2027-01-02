package io.princeofspace.internal;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Encodes a tightening of Rule 3: a single continuation step must not exceed {@code 2 * indentSize}
 * spaces when comparing consecutive non-blank lines in formatted output (no stacking two continuation
 * jumps without an intervening line break that establishes a new baseline).
 *
 * <p>This catches parenthesized lambdas where formal parameters use one continuation step from the
 * {@code (} line but the closing {@code ) ->} line used an extra {@code indentSize} (showroom
 * scenario 44 around the {@code ) ->} line).
 */
class ContinuationIndentStepTest {

    private static final String PARENTHESIZED_LAMBDA_SOURCE =
            """
            import java.util.Map;
            import java.util.Optional;
            import java.util.concurrent.CompletableFuture;
            import java.util.function.BiFunction;

            class C_sample {
                void m() {
                    BiFunction<
                            Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>>,
                            Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>>,
                            Integer> cmp_sample =
                            (
                                            Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> left_sample,
                                            Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> right_sample
                                    ) -> left_sample.getKey().compareTo(right_sample.getKey());
                }
            }
            """;

    private static final String NESTED_LAMBDA_CHAIN_SOURCE =
            """
            import java.util.List;
            import java.util.concurrent.ExecutorService;

            class C_sample {
                private List<String> items;
                private ExecutorService executorService;

                void m_sample() {
                    items.forEach(outerLine -> executorService.submit(() -> items.stream().filter(inner -> inner != null && inner.compareTo(outerLine) != 0).forEach(innerLine -> {
                        Runnable scoped = () -> System.out.println(innerLine + outerLine + "showroom-scenario63-nested-tail-extra-long-symbolic-handle-sample");
                        scoped.run();
                    })));
                }
            }
            """;

    private static final String INDENT_AND_CLOSER = "indentSize={0} closingParenOnNewLine={1}";

    /**
     * Between any two consecutive non-blank lines, an increase in leading space count must not
     * exceed {@code 2 * indentSize}. This matches Rule 3's single continuation unit ({@code 2 *
     * indentSize}) as the maximum <em>per line transition</em> unless a narrower Rule 7 chain step
     * ({@code indentSize}) applies — chain steps are smaller and therefore allowed.
     */
    @ParameterizedTest(name = INDENT_AND_CLOSER + " name={2}")
    @MethodSource("lambdaShapes")
    void rule3_singleLineIndentIncrease_neverExceedsTwoIndentSteps(int indentSize, boolean closingParenOnNewLine, String name) {
        Formatter formatter = formatter(72, WrapStyle.BALANCED, closingParenOnNewLine, indentSize, JavaLanguageLevel.of(21));
        String once = formatter.format(PARENTHESIZED_LAMBDA_SOURCE.replace("sample", name));
        String twice = formatter.format(once);
        assertThat(twice).as("idempotency").isEqualTo(once);

        assertConsecutiveIndentIncreasesBounded(once, indentSize);
    }

    /**
     * Regression shape matching showroom scenario 44: wrapped generic {@link java.util.function.BiFunction}
     * with line-broken type arguments, assignment RHS starts with {@code (} on its own line, long
     * parameter lines, then {@code ) -> ...}. The closing {@code ) ->} line must align to the
     * standalone {@code '('} line (Rule 8: closing delimiter on its own line at the opener's
     * indentation column).
     */
    @ParameterizedTest(name = INDENT_AND_CLOSER + " name={2}")
    @MethodSource("lambdaShapes")
    void rule8_parenthesizedLambdaClosing_paren_arrow_aligns_openParenLine(int indentSize, boolean closingParenOnNewLine, String name) {
        Formatter formatter = formatter(72, WrapStyle.BALANCED, closingParenOnNewLine, indentSize, JavaLanguageLevel.of(21));
        String out = formatter.format(PARENTHESIZED_LAMBDA_SOURCE.replace("sample", name));
        assertThat(formatter.format(out)).as("idempotency").isEqualTo(out);

        String[] lines = out.split("\\R", -1);
        int closeArrowLine = indexOfLineContaining(lines, ") ->");
        assertThat(closeArrowLine)
                .as(
                        "expected ') ->' line in formatted output%n%s",
                        excerpt(lines, 0, Math.min(lines.length, 40)))
                .isGreaterThanOrEqualTo(0);

        int openParenLine = indexOfStandaloneOpenParenLineBefore(lines, closeArrowLine);
        assertThat(openParenLine)
                .as(
                        "expected '(' line before ') ->' in formatted output%n%s",
                        excerpt(lines, 0, Math.min(lines.length, 40)))
                .isGreaterThanOrEqualTo(0);

        int openIndent = leadingSpaces(lines[openParenLine]);
        int closeIndent = leadingSpaces(lines[closeArrowLine]);
        assertThat(closeIndent)
                .as(
                        "') ->' indent must equal '(' line indent (Rule 8); see showroom Java 25 scenario 44")
                .isEqualTo(openIndent);
    }

    @ParameterizedTest(name = INDENT_AND_CLOSER)
    @CsvSource({"4, true", "4, false", "8, true", "8, false"})
    void rule3_nestedLambdaChainIndentIncrease_neverExceedsTwoIndentSteps(int indentSize, boolean closingParenOnNewLine) {
        Formatter formatter = formatter(90, WrapStyle.BALANCED, closingParenOnNewLine, indentSize, JavaLanguageLevel.of(25));
        String once = formatter.format(NESTED_LAMBDA_CHAIN_SOURCE);
        String twice = formatter.format(once);
        assertThat(twice).as("idempotency").isEqualTo(once);

        assertConsecutiveIndentIncreasesBounded(once, indentSize);
    }

    /** At indent size 4 the lambda body stays on the closing line with a 4-letter name and wraps with a longer one. */
    static List<Arguments> lambdaShapes() {
        List<Arguments> shapes = new ArrayList<>();
        for (int indentSize : new int[] {4, 8}) {
            for (boolean closingParenOnNewLine : new boolean[] {true, false}) {
                for (String name : new String[] {"sample", "abcd"}) {
                    shapes.add(Arguments.of(indentSize, closingParenOnNewLine, name));
                }
            }
        }
        return shapes;
    }

    private static void assertConsecutiveIndentIncreasesBounded(String formatted, int indentSize) {
        String[] lines = formatted.split("\\R", -1);
        int maxStep = 2 * indentSize;
        int prevNonBlank = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            if (prevNonBlank >= 0) {
                int a = leadingSpaces(lines[prevNonBlank]);
                int b = leadingSpaces(lines[i]);
                if (b > a) {
                    assertThat(b - a)
                            .as(
                                    "indent jump from line %d to %d must be <= %d (2 * indentSize)",
                                    prevNonBlank + 1,
                                    i + 1,
                                    maxStep)
                            .isLessThanOrEqualTo(maxStep);
                }
            }
            prevNonBlank = i;
        }
    }

    private static Formatter formatter(
            int lineLength,
            WrapStyle wrapStyle,
            boolean closeOnNewLine,
            int indentSize,
            JavaLanguageLevel languageLevel) {
        return new Formatter(
                FormatterConfig.builder()
                        .lineLength(lineLength)
                        .wrapStyle(wrapStyle)
                        .closingParenOnNewLine(closeOnNewLine)
                        .indentSize(indentSize)
                        .javaLanguageLevel(languageLevel)
                        .build());
    }

    private static int leadingSpaces(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private static int indexOfLineContaining(String[] lines, String needle) {
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(needle)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Finds the nearest line above {@code beforeIndex} whose trimmed text is exactly {@code "("} — the
     * showroom layout for a parenthesized lambda whose parameter list is wrapped.
     */
    private static int indexOfStandaloneOpenParenLineBefore(String[] lines, int beforeIndex) {
        for (int i = beforeIndex - 1; i >= 0; i--) {
            if (lines[i].trim().equals("(")) {
                return i;
            }
        }
        return -1;
    }

    private static String excerpt(String[] lines, int start, int end) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < end; i++) {
            sb.append(String.format("%4d|%s%n", i + 1, lines[i]));
        }
        return sb.toString();
    }
}
