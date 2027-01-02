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
        assertThat(failureLine("class T { void m() {\n" + statement + "\n} }\n")).startsWith(expected).hasLineCount(1);
    }

    /** The parser reports the last token it accepted, so it has no position when the first one is wrong. */
    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            value = {
                "<<<<<<< HEAD\\npackage a;\\n            | line 1, column 1: Parse error. Found \"<<\"",
                "#!/usr/bin/java\\n\\n\\t} class T {}    | line 3, column 2: Parse error. Found \"}\"",
                "\" at source offset 9999\" class T {}    | line 1, column 1: Parse error. Found  \"\\\" at source offset 9999\\\"\" <STRING_LITERAL>",
                "\" at line 99, column 9\" class T {}    | line 1, column 1: Parse error. Found  \"\\\" at line 99, column 9\\\"\" <STRING_LITERAL>",
                "\", expected one of b\" class T {}    | line 1, column 1: Parse error. Found  \"\\\", expected one of b\\\"\" <STRING_LITERAL>",
                "/* a\\r\\n * } */ // \u2028 }\\r\\n /**/ } class T {} | line 3, column 7: Parse error. Found \"}\"",
            })
    void namesTheFirstTokenWhenItIsWrong(String source, String expected) {
        assertThat(failureLine(source.translateEscapes())).isEqualTo(expected);
    }

    private static String failureLine(String source) {
        FormatResult result = new Formatter(FormatterConfig.defaults()).formatResult(source);
        return FailureLine.of((FormatResult.Failure) result, source);
    }
}
