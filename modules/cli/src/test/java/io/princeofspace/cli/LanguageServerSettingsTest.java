package io.princeofspace.cli;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class LanguageServerSettingsTest {
    private static final FormatterConfig DEFAULTS = FormatterConfig.defaults();

    @Test
    void readsEveryFormatterOption() {
        JsonElement settings = json("""
                {"indentStyle": "tabs", "indentSize": 1, "lineLength": 90, "wrapStyle": "narrow",
                 "closingParenOnNewLine": false, "trailingCommas": true,
                 "javaLanguageLevel": {"level": 16, "preview": true}}""");

        assertThat(settings.getAsJsonObject().keySet())
                .as("a new FormatterConfig option needs a setting too")
                .containsExactlyInAnyOrder(Arrays.stream(FormatterConfig.class.getRecordComponents())
                        .map(RecordComponent::getName)
                        .toArray(String[]::new));
        assertThat(LanguageServerSettings.read(DEFAULTS, settings, null))
                .isEqualTo(new FormatterConfig(
                        IndentStyle.TABS, 1, 90, WrapStyle.NARROW, false, true, JavaLanguageLevel.of(16, true)));
    }

    @Test
    void settingsSentLaterReplaceTheOnesSentAtStartUnlessEmpty() {
        JsonElement atStart = json("{\"lineLength\": 90, \"indentSize\": 2}");
        JsonElement later = json("{\"other-server\": {\"x\": 1}, \"prince-of-space\": {\"lineLength\": 80, \"wrapStyle\": null}}");

        assertThat(LanguageServerSettings.read(DEFAULTS, atStart, later))
                .isEqualTo(FormatterConfig.builder().lineLength(80).build());
        for (String empty : List.of("{}", "[]", "null", "{\"prince-of-space\": {}}")) {
            assertThat(LanguageServerSettings.read(DEFAULTS, atStart, json(empty)))
                    .as(empty)
                    .isEqualTo(FormatterConfig.builder().lineLength(90).indentSize(2).build());
        }
    }

    @Test
    void namesEveryUnknownOptionAndWrongValue() {
        JsonElement settings = json("""
                {"lineLenght": 90, "indentSize": "four", "lineLength": 0, "wrapStyle": "fancy",
                 "trailingCommas": "yes", "javaLanguageLevel": 99, "indentWidth": null}""");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> LanguageServerSettings.read(DEFAULTS, settings, null))
                .withMessageContaining("unknown option \"lineLenght\" (the options are indentStyle, indentSize, lineLength,")
                .withMessageContaining("indentSize must be a whole number above 0, got: \"four\"")
                .withMessageContaining("lineLength must be a whole number above 0, got: 0")
                .withMessageContaining("wrapStyle must be \"wide\" or \"narrow\" or \"balanced\", got: \"fancy\"")
                .withMessageContaining("trailingCommas must be true or false, got: \"yes\"")
                .withMessageContaining("javaLanguageLevel: Unsupported Java release 99")
                .withMessageContaining("unknown option \"indentWidth\"");
    }

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }
}
