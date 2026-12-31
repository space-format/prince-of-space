package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** R10: a Markdown comment that ends a file is emitted once, in that file, like a line comment there. */
class EndOfFileMarkdownCommentTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    private record Shape(String name, String input, String expected) {
        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Shape> fileEndings() {
        return Stream.of(
                new Shape("no line ending", "class A {}\n/// note", "class A {\n}\n/// note\n"),
                new Shape("one line ending", "class A {}\n/// note\n", "class A {\n}\n/// note\n"),
                new Shape("blank line", "class A {}\n/// note\n\n", "class A {\n}\n/// note\n"),
                new Shape("Windows line ending", "class A {}\r\n/// note\r\n", "class A {\n}\n/// note\n"),
                new Shape("final SUB character", "class A {}\n/// note\n\u001A", "class A {\n}\n/// note\n"),
                new Shape("SUB character and line ending", "class A {}\n/// note\n\u001A\n", "class A {\n}\n/// note\n"),
                new Shape("comment of two lines", "class A {}\n/// one\n/// two\n", "class A {\n}\n/// one\n/// two\n"),
                new Shape("after an enum", "enum E { A }\n/// note\n", "enum E {\n    A\n}\n/// note\n"),
                new Shape("comment only", "/// note\n", "/// note\n"));
    }

    @ParameterizedTest
    @MethodSource("fileEndings")
    void markdownCommentThatEndsAFileStaysAfterItsLastType(Shape shape) {
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(shape.input());

        assertThat(output).isEqualTo(shape.expected());
        assertThat(formatter.format(output)).isEqualTo(output);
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

        String output = formatter.format("\n\n\n\nclass Next { int f; }\n");

        assertThat(output).isEqualTo("class Next {\n    int f;\n}\n");
        assertThat(formatter.format(output)).isEqualTo(output);
    }
}
