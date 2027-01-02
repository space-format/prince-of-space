package io.princeofspace.cli;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class FailureLineTest {
    /** The three ways the formatter reports a position: parser problem, lexer problem, and offset in the source. */
    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            value = {
                "int x = ;         | line 2, column 7: Parse error. Found \";\"",
                "char c = 'ab';    | line 2, column 12: Lexical error.",
                "String s = \"\\u00g1\"; | line 2, column 13: Invalid Unicode escape",
            })
    void namesLineAndColumn(String statement, String expected) {
        String source = "class T { void m() {\n" + statement + "\n} }\n";
        FormatResult result = new Formatter(FormatterConfig.defaults()).formatResult(source);

        assertThat(FailureLine.of((FormatResult.Failure) result, source)).startsWith(expected).hasLineCount(1);
    }
}
