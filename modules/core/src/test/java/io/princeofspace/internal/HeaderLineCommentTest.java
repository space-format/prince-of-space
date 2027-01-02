package io.princeofspace.internal;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HeaderLineCommentTest {

    private static final String MARKER = "hdr_comment";

    // Rule 10: a header line comment prints once, on the first pass and at convergence, for any header shape
    @ParameterizedTest(name = "clauses={0} wrapStyle={1} multiline={2} commentAfterName={3}")
    @MethodSource("headerShapes")
    void rule10_headerLineComment_printsOnce(
            int clauses, WrapStyle wrapStyle, boolean multiline, boolean commentAfterName) {
        String clauseText = switch (clauses) {
            case 0 -> "";
            case 1 -> "extends Base";
            case 2 -> "implements Runnable";
            default -> "extends Base implements Runnable, Other";
        };
        String head = "class Header";
        // A line comment after the name must end its line, so that header always wraps the clauses.
        String source = commentAfterName
                ? head + " // " + MARKER + "\n    " + clauseText + " {\n}\n"
                : head + (clauseText.isEmpty() ? "" : (multiline ? "\n    " : " ") + clauseText)
                        + " { // " + MARKER + "\n}\n";
        FormatterConfig config = FormatterConfig.builder()
                .lineLength(40)
                .wrapStyle(wrapStyle)
                .javaLanguageLevel(JavaLanguageLevel.of(17))
                .build();

        String firstPass = new Formatter(config, true).format(source);
        String converged = new Formatter(config).format(source);

        assertThat(firstPass).as("first pass of %s", source).containsOnlyOnce(MARKER);
        assertThat(converged).as("converged output of %s", source).containsOnlyOnce(MARKER);
        assertThat(new Formatter(config).format(converged)).as("idempotent for %s", source).isEqualTo(converged);
    }

    static List<Arguments> headerShapes() {
        List<Arguments> shapes = new ArrayList<>();
        for (int clauses = 0; clauses <= 3; clauses++) {
            for (WrapStyle wrapStyle : WrapStyle.values()) {
                for (boolean multiline : new boolean[] {false, true}) {
                    for (boolean commentAfterName : new boolean[] {false, true}) {
                        shapes.add(Arguments.of(clauses, wrapStyle, multiline, commentAfterName));
                    }
                }
            }
        }
        return shapes;
    }
}
