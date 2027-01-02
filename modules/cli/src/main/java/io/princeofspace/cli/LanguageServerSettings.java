package io.princeofspace.cli;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads the {@link FormatterConfig} options from the JSON settings that a language client sends. */
final class LanguageServerSettings {
    /** Clients that send the settings of several servers at once keep each server's own under its name. */
    private static final String SECTION = "prince-of-space";

    private static final List<String> OPTIONS = Arrays.stream(FormatterConfig.class.getRecordComponents())
            .map(RecordComponent::getName)
            .toList();

    private LanguageServerSettings() {}

    /**
     * Returns {@code defaults} with the client's options applied.
     *
     * @param initializationOptions options sent at start, used while {@code settings} holds none
     * @param settings options sent later, which replace the ones sent at start
     * @throws IllegalArgumentException naming every unknown option and wrong value
     */
    static FormatterConfig read(
            FormatterConfig defaults, @Nullable Object initializationOptions, @Nullable Object settings) {
        JsonObject options = optionsIn(settings);
        if (options.isEmpty()) {
            options = optionsIn(initializationOptions);
        }
        FormatterConfig.Builder builder = FormatterConfig.builder()
                .indentStyle(defaults.indentStyle())
                .indentSize(defaults.indentSize())
                .lineLength(defaults.lineLength())
                .wrapStyle(defaults.wrapStyle())
                .closingParenOnNewLine(defaults.closingParenOnNewLine())
                .trailingCommas(defaults.trailingCommas())
                .javaLanguageLevel(defaults.javaLanguageLevel());
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, JsonElement> option : options.entrySet()) {
            if (option.getValue().isJsonNull() && OPTIONS.contains(option.getKey())) {
                continue;
            }
            try {
                apply(builder, option.getKey(), option.getValue());
            } catch (IllegalArgumentException e) {
                problems.add(e.getMessage());
            }
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", problems));
        }
        return builder.build();
    }

    private static JsonObject optionsIn(@Nullable Object settings) {
        if (!(settings instanceof JsonElement json) || json.isJsonNull() || isEmptyArray(json)) {
            return new JsonObject();
        }
        if (!json.isJsonObject()) {
            throw new IllegalArgumentException("expected an object with options, got: " + json);
        }
        JsonObject object = json.getAsJsonObject();
        return object.has(SECTION) ? optionsIn(object.get(SECTION)) : object;
    }

    /** An empty Lua table, as Neovim sends for empty settings, becomes an empty JSON array. */
    private static boolean isEmptyArray(JsonElement json) {
        return json.isJsonArray() && json.getAsJsonArray().isEmpty();
    }

    private static void apply(FormatterConfig.Builder builder, String name, JsonElement value) {
        switch (name) {
            case "indentStyle" -> builder.indentStyle(constant(name, value, IndentStyle.class));
            case "indentSize" -> builder.indentSize(positive(name, value));
            case "lineLength" -> builder.lineLength(positive(name, value));
            case "wrapStyle" -> builder.wrapStyle(constant(name, value, WrapStyle.class));
            case "closingParenOnNewLine" -> builder.closingParenOnNewLine(bool(name, value));
            case "trailingCommas" -> builder.trailingCommas(bool(name, value));
            case "javaLanguageLevel" -> builder.javaLanguageLevel(javaLanguageLevel(name, value));
            default -> throw new IllegalArgumentException("unknown option \"" + name + "\" (the options are "
                    + String.join(", ", OPTIONS) + ")");
        }
    }

    private static <E extends Enum<E>> E constant(String name, JsonElement value, Class<E> type) {
        for (E constant : type.getEnumConstants()) {
            if (value.isJsonPrimitive() && constant.name().equalsIgnoreCase(value.getAsString())) {
                return constant;
            }
        }
        throw wrongValue(
                name,
                Arrays.stream(type.getEnumConstants())
                        .map(constant -> '"' + constant.name().toLowerCase(Locale.ROOT) + '"')
                        .collect(Collectors.joining(" or ")),
                value);
    }

    private static int positive(String name, JsonElement value) {
        if (value instanceof JsonPrimitive number && number.isNumber()) {
            try {
                int result = number.getAsBigDecimal().intValueExact();
                if (result > 0) {
                    return result;
                }
            } catch (ArithmeticException e) {
                throw (IllegalArgumentException) wrongValue(name, "a whole number above 0", value).initCause(e);
            }
        }
        throw wrongValue(name, "a whole number above 0", value);
    }

    private static boolean bool(String name, JsonElement value) {
        if (value instanceof JsonPrimitive primitive && primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        throw wrongValue(name, "true or false", value);
    }

    /** Accepts a release number, or an object with the fields of {@link JavaLanguageLevel} for preview features. */
    private static JavaLanguageLevel javaLanguageLevel(String name, JsonElement value) {
        int release;
        boolean preview = false;
        if (value.isJsonObject()) {
            JsonObject level = value.getAsJsonObject();
            if (!level.keySet().equals(Set.of("level", "preview"))) {
                throw wrongValue(name, "a Java release such as 21, or {\"level\": 17, \"preview\": true}", value);
            }
            release = positive(name + ".level", level.get("level"));
            preview = bool(name + ".preview", level.get("preview"));
        } else {
            release = positive(name, value);
        }
        try {
            JavaLanguageLevel level = JavaLanguageLevel.of(release, preview);
            // The parser behind the formatter decides which releases it knows; it says so on first use.
            new Formatter(FormatterConfig.builder().javaLanguageLevel(level).build()).formatResult("");
            return level;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(name + ": " + e.getMessage(), e);
        }
    }

    private static IllegalArgumentException wrongValue(String name, String expected, JsonElement value) {
        return new IllegalArgumentException(name + " must be " + expected + ", got: " + value);
    }
}
