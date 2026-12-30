package io.princeofspace;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Run with {@code REGENERATE_SHOWROOM=true ./gradlew :core:test --tests RegenerateShowroomGoldens} (or
 * {@code -DregenerateShowroom=true} if your Gradle forwards system properties to the test JVM) to
 * rewrite every scenario's {@code expected.txt} from the current formatter.
 */
class RegenerateShowroomGoldens {

    @Test
    void regenerateShowroomOutputs() throws IOException {
        Assumptions.assumeTrue(
                Boolean.parseBoolean(System.getProperty("regenerateShowroom"))
                        || "true".equalsIgnoreCase(System.getenv("REGENERATE_SHOWROOM")),
                "Set -DregenerateShowroom=true or REGENERATE_SHOWROOM=true to refresh expected files");

        for (ShowroomScenario scenario : ShowroomScenario.all(ShowroomScenario.root())) {
            String source = ShowroomScenario.read(scenario.input());
            Map<ExpectedOutputs.Variant, String> outputs = new LinkedHashMap<>();
            for (String config : ShowroomScenario.CONFIGS) {
                for (int level : scenario.levels()) {
                    Formatter formatter = new Formatter(ShowroomScenario.config(config, level));
                    outputs.put(new ExpectedOutputs.Variant(level, config), formatter.format(source));
                }
            }
            Files.writeString(scenario.expected(), ExpectedOutputs.render(outputs), StandardCharsets.UTF_8);
        }
    }
}
