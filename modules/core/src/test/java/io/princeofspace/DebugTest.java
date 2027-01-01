package io.princeofspace;


import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Manual helper: formats one showroom scenario with a fixed config and writes the result to
 * {@code /tmp/actual-wide-cont4-true.java} for diffing against its expected outputs.
 */
class DebugTest {
    @Test
    void dumpFormattedShowcaseSampleToTmp() throws Exception {
        Path input = RepoPaths.examplesRoot()
                .resolve("scenarios/java8/003-constructor-with-many-parameters/input.java");
        String source = Files.readString(input, StandardCharsets.UTF_8);
        FormatterConfig config = FormatterConfig.builder()
            .wrapStyle(WrapStyle.WIDE)
            .closingParenOnNewLine(true)
            .javaLanguageLevel(JavaLanguageLevel.of(8))
            .build();

        Formatter f = new Formatter(config);
        String result = f.format(source);
        assertThat(f.format(result)).isEqualTo(result);
        Files.writeString(Path.of("/tmp/actual-wide-cont4-true.java"), result, StandardCharsets.UTF_8);
    }
}
