package io.princeofspace;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Formats every showroom scenario at every supported Java level from its own, under the six showroom configurations,
 * and compares with its {@code expected.txt}. Prefer fixing the formatter to match; after agreed behavior changes,
 * regenerate with {@code RegenerateShowroomGoldens} (see {@code REGENERATE_SHOWROOM}).
 *
 * <p>Also runs under the default {@code ./gradlew :core:test} task. To run only this suite:
 * {@code ./gradlew :core:showroomGoldenTest}.
 */
@Tag("showroom-golden")
class FormatterScenarioTest {

    static List<ShowroomScenario> scenarios() {
        return ShowroomScenario.all(ShowroomScenario.root());
    }

    /*
     * Scenarios pass alone yet could fail together or under the whole import block, and the comparison page hands the
     * other formatters exactly this joined input. Only the page build composes it otherwise, so compose it here.
     */
    @Test
    void composedViewsMatchFormattingTheComposedInput(@TempDir Path views) throws IOException {
        ComposeShowroomViews.compose(ShowroomScenario.root(), views);
        List<Integer> levels = ShowroomScenario.all(ShowroomScenario.root()).stream()
                .map(ShowroomScenario::level)
                .distinct()
                .toList();
        assertThat(levels).isNotEmpty();
        for (int level : levels) {
            Path directory = views.resolve("java" + level);
            String source = ShowroomScenario.read(directory.resolve("FormatterShowcase.java"));
            for (String config : ShowroomScenario.CONFIGS) {
                Formatter formatter = new Formatter(ShowroomScenario.config(config, level));
                String once = formatter.format(source);
                assertThat(once)
                        .as("composed java %s, %s", level, config)
                        .isEqualTo(ShowroomScenario.read(directory.resolve(config + ".java")));
                assertThat(formatter.format(once))
                        .as("second pass of composed java %s, %s", level, config)
                        .isEqualTo(once);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void matchesExpectedOutputs(ShowroomScenario scenario) {
        assertThat(scenario.expected()).as("expected file of %s", scenario).exists();
        ExpectedOutputs expected = ExpectedOutputs.parse(ShowroomScenario.read(scenario.expected()));
        String source = ShowroomScenario.read(scenario.input());

        List<ExpectedOutputs.Variant> variants = new ArrayList<>();
        for (int level : scenario.levels()) {
            for (String config : ShowroomScenario.CONFIGS) {
                variants.add(new ExpectedOutputs.Variant(level, config));
            }
        }
        assertThat(expected.coverageProblems(variants)).as("%s", scenario).isEmpty();

        for (ExpectedOutputs.Variant variant : variants) {
            Formatter formatter = new Formatter(ShowroomScenario.config(variant.config(), variant.level()));
            String once = formatter.format(source);
            assertThat(once)
                    .as("%s at java %s, %s", scenario, variant.level(), variant.config())
                    .isEqualTo(expected.textFor(variant));
            assertThat(formatter.format(once))
                    .as("second pass of %s at java %s, %s", scenario, variant.level(), variant.config())
                    .isEqualTo(once);
        }
    }
}
