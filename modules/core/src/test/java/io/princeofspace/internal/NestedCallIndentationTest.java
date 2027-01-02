package io.princeofspace.internal;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressFBWarnings(
        value = "VA_FORMAT_STRING_USES_NEWLINE",
        justification = "Java text blocks + String.formatted; SpotBugs text block false positive")
class NestedCallIndentationTest {

    private static final String ROOT_CALL = "rootSink";

    @ParameterizedTest(name = "depth={0} args={1} ternary={2} lineSeparated={3} closingParenOnNewLine={4}")
    @MethodSource("generatedShapes")
    void wrappedStatements_keepContinuationIndentPositive_andCloserNotLeftOfOpeningStatement(
            int depth, int argCount, boolean ternary, boolean lineSeparated, boolean closingParenOnNewLine) {
        Formatter formatter = formatter(closingParenOnNewLine);
        String formatted = formatter.format(buildCase(depth, argCount, ternary, lineSeparated));
        assertThat(formatter.format(formatted)).as("idempotency").isEqualTo(formatted);

        int openingLineIndex = findLineIndexContaining(formatted, ROOT_CALL + "(");
        String[] lines = formatted.split("\\R", -1);
        int openingIndent = leadingSpaces(lines[openingLineIndex]);

        int statementEnd = findStatementEndLine(lines, openingLineIndex);
        assertThat(statementEnd)
                .as("statement should end after opening line")
                .isGreaterThan(openingLineIndex);

        for (int i = openingLineIndex + 1; i <= statementEnd; i++) {
            String line = lines[i];
            if (line.isBlank()) {
                continue;
            }
            int indent = leadingSpaces(line);
            assertThat(indent)
                    .as("line %d should have positive indentation", i + 1)
                    .isGreaterThan(0);

            String trimmed = line.trim();
            if (trimmed.endsWith(");")
                    || trimmed.equals(")")
                    || trimmed.equals("));")
                    || trimmed.equals(")));")
                    || trimmed.equals(")))));")) {
                assertThat(indent)
                        .as("closing delimiter line %d must not be left of opening statement", i + 1)
                        .isGreaterThanOrEqualTo(openingIndent);
            }
        }
    }

    static List<Arguments> generatedShapes() {
        boolean[] offOn = {false, true};
        List<Arguments> shapes = new ArrayList<>();
        for (int depth = 1; depth <= 4; depth++) {
            for (int argCount = 5; argCount <= 8; argCount++) {
                for (boolean ternary : offOn) {
                    for (boolean lineSeparated : offOn) {
                        for (boolean closingParenOnNewLine : offOn) {
                            shapes.add(Arguments.of(depth, argCount, ternary, lineSeparated, closingParenOnNewLine));
                        }
                    }
                }
            }
        }
        return shapes;
    }

    private static String buildCase(int depth, int argCount, boolean ternary, boolean lineSeparated) {
        String expression = ternary
                ? buildTernaryNestedCall(depth, argCount, lineSeparated)
                : buildNestedCall(depth, argCount, lineSeparated);
        return """
                class C {
                    Object m() {
                        return %s(%s);
                    }
                }
                """.formatted(ROOT_CALL, expression);
    }

    private static String buildNestedCall(int depth, int argCount, boolean lineSeparated) {
        String expr = buildCallWithArgs(callName(depth), argCount);
        for (int d = depth - 1; d >= 1; d--) {
            String join = lineSeparated ? "\n                                " : "";
            expr = callName(d) + "(" + join + expr + ")";
        }
        return expr;
    }

    private static String buildTernaryNestedCall(int depth, int argCount, boolean lineSeparated) {
        String thenExpr = buildNestedCall(depth, argCount, lineSeparated);
        String elseExpr = buildNestedCall(Math.max(1, depth - 1), argCount, lineSeparated);
        return "veryLongConditionExpressionForCheck ? " + thenExpr + " : " + elseExpr;
    }

    private static String callName(int depth) {
        return "innerMethod" + depth + "WithLongIdentifier";
    }

    private static String buildCallWithArgs(String callName, int argCount) {
        List<String> args = new ArrayList<>();
        for (int i = 0; i < argCount; i++) {
            args.add(("longArgumentName" + i + "_for_" + callName).toLowerCase(Locale.ROOT));
        }
        return callName + "(" + String.join(", ", args) + ")";
    }

    private static Formatter formatter(boolean closingParenOnNewLine) {
        return new Formatter(
                FormatterConfig.builder()
                        .lineLength(80)
                        .wrapStyle(WrapStyle.BALANCED)
                        .closingParenOnNewLine(closingParenOnNewLine)
                        .indentSize(4)
                        .javaLanguageLevel(JavaLanguageLevel.of(17))
                        .build());
    }

    private static int leadingSpaces(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private static int findLineIndexContaining(String text, String needle) {
        String[] lines = text.split("\\R", -1);
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(needle)) {
                return i;
            }
        }
        throw new AssertionError("Missing line containing: " + needle);
    }

    private static int findStatementEndLine(String[] lines, int openingLineIndex) {
        for (int i = openingLineIndex; i < lines.length; i++) {
            if (lines[i].trim().endsWith(";")) {
                return i;
            }
        }
        throw new AssertionError("Missing statement terminator after opening line index " + openingLineIndex);
    }
}
