package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Formats every showroom example with the default configuration: each scenario's {@code input.java} and every
 * output stored in its {@code expected.txt} must reach a fixed point, {@code format(format(x)) == format(x)}.
 */
class ExamplesCorpusFormatTest {

    @Test
    void formatExpectedOutputs_idempotent() {
        List<ShowroomScenario> scenarios = ShowroomScenario.all(ShowroomScenario.root());
        assertThat(scenarios).isNotEmpty();
        for (ShowroomScenario scenario : scenarios) {
            for (ExpectedOutputs.Section section :
                    ExpectedOutputs.parse(ShowroomScenario.read(scenario.expected())).sections()) {
                assertIdempotent(scenario, section.text());
            }
        }
    }

    @Test
    void formatInputs_idempotent() {
        List<ShowroomScenario> scenarios = ShowroomScenario.all(ShowroomScenario.root());
        assertThat(scenarios).isNotEmpty();
        for (ShowroomScenario scenario : scenarios) {
            assertIdempotent(scenario, ShowroomScenario.read(scenario.input()));
        }
    }

    private static void assertIdempotent(ShowroomScenario scenario, String source) {
        Formatter formatter = new Formatter(FormatterConfig.builder()
                .javaLanguageLevel(JavaLanguageLevel.of(scenario.level()))
                .build());
        String once = formatter.format(source);
        assertThat(formatter.format(once)).as("%s", scenario).isEqualTo(once);
    }
}
