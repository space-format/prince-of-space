package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** R10: a Markdown comment that ends a file is emitted once, in that file, like a line comment there. */
class EndOfFileMarkdownCommentTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    @ParameterizedTest
    @ValueSource(strings = {
        "class A {}\n/// note",
        "class A {}\n/// note\n",
        "class A {}\n/// note\n\n",
        "class A {}\r\n/// note\r\n",
        "class A {}\n/// note\n\u001A",
        "class A {}\n/// note\n\u001A\n"
    })
    void markdownCommentStaysAfterTheLastTypeForEveryFileEnding(String input) {
        assertFormatsTo(new Formatter(CONFIG), input, "class A {\n}\n/// note\n");
    }

    static Stream<Arguments> otherLastElements() {
        return Stream.of(
                Arguments.of("class A {}\n/// one\n/// two\n", "class A {\n}\n/// one\n/// two\n"),
                Arguments.of("enum E { A }\n/// note\n", "enum E {\n    A\n}\n/// note\n"),
                Arguments.of("/// only\n", "/// only\n"));
    }

    @ParameterizedTest
    @MethodSource("otherLastElements")
    void markdownCommentStaysAtTheEndOfTheFile(String input, String expected) {
        assertFormatsTo(new Formatter(CONFIG), input, expected);
    }

    static Stream<Arguments> sourcesEndingInAMarkdownComment() {
        return Stream.of(
                Arguments.of("class A {}\n/// note\n\n", false),
                Arguments.of("class A {\n/// note\n", false),
                Arguments.of("/// note\n", false),
                // The parser stops at the SUB character, before the end of the source. The convergence loop hides that,
                // because its later passes use up what the first one left behind.
                Arguments.of("class A {}\n/// note\n\u001Aclass B {}\n", true));
    }

    @ParameterizedTest
    @MethodSource("sourcesEndingInAMarkdownComment")
    void sourceLeavesNothingForTheNextOne(String previous, boolean fastSinglePass) {
        Formatter formatter = new Formatter(CONFIG, fastSinglePass);
        formatter.formatResult(previous);

        assertFormatsTo(formatter, "\n\n\n\nclass Next { int f; }\n", "class Next {\n    int f;\n}\n");
    }

    private static void assertFormatsTo(Formatter formatter, String input, String expected) {
        String output = formatter.format(input);

        assertThat(output).isEqualTo(expected);
        assertThat(formatter.format(output)).isEqualTo(output);
    }
}
