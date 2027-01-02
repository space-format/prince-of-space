package io.princeofspace.cli;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WarmUpTest {
    /** The warm-up ignores its result, so a sample that no longer parses would only show as a slow first save. */
    @Test
    void sampleFormats() {
        Formatter formatter = new Formatter(FormatterConfig.defaults());

        String formatted = formatter.format(WarmUp.SAMPLE);

        assertThat(formatter.format(formatted)).isEqualTo(formatted);
    }
}
