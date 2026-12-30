package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Formats every showroom example with the default configuration: each scenario's {@code input.java} and every
 * output stored in its {@code expected.txt} must reach a fixed point, {@code format(format(x)) == format(x)}, at
 * every supported Java level it stands for.
 */
class ExamplesCorpusFormatTest {

    @Test
    void formatExpectedOutputs_idempotent() {
        List<ShowroomScenario> scenarios = ShowroomScenario.all(ShowroomScenario.root());
        assertThat(scenarios).isNotEmpty();
        for (ShowroomScenario scenario : scenarios) {
            for (ExpectedOutputs.Section section :
                    ExpectedOutputs.parse(ShowroomScenario.read(scenario.expected())).sections()) {
                for (int level : scenario.levels()) {
                    if (ShowroomScenario.CONFIGS.stream()
                            .anyMatch(config -> section.covers(new ExpectedOutputs.Variant(level, config)))) {
                        assertIdempotent(scenario, level, section.text());
                    }
                }
            }
        }
    }

    @Test
    void formatInputs_idempotent() {
        List<ShowroomScenario> scenarios = ShowroomScenario.all(ShowroomScenario.root());
        assertThat(scenarios).isNotEmpty();
        for (ShowroomScenario scenario : scenarios) {
            String source = ShowroomScenario.read(scenario.input());
            for (int level : scenario.levels()) {
                assertIdempotent(scenario, level, source);
            }
        }
    }

    private static void assertIdempotent(ShowroomScenario scenario, int level, String source) {
        Formatter formatter = new Formatter(FormatterConfig.builder()
                .javaLanguageLevel(JavaLanguageLevel.of(level))
                .build());
        String once = formatter.format(source);
        assertThat(formatter.format(once)).as("%s at java %s", scenario, level).isEqualTo(once);
    }
}
