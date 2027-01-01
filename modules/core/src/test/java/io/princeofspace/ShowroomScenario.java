package io.princeofspace;

import com.github.javaparser.ParserConfiguration.LanguageLevel;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One showroom scenario folder, {@code examples/scenarios/java<N>/<number>-<name>/}, where {@code N} is the first of the
 * comparison page's Java versions that shows the scenario. See {@code docs/showroom-scenarios.md}.
 */
record ShowroomScenario(int level, String name, Path directory) {

    /**
     * The showroom cross-product of {@code wrapStyle} and {@code closingParenOnNewLine}. Of identical expected outputs,
     * the first in this order is the regular file and the others link to it.
     */
    static final List<String> CONFIGS = List.of(
            "balanced-closingparen-false",
            "balanced-closingparen-true",
            "narrow-closingparen-false",
            "narrow-closingparen-true",
            "wide-closingparen-false",
            "wide-closingparen-true");

    private static final Pattern LEVEL_DIRECTORY = Pattern.compile("java(\\d+)");
    private static final Pattern PARSER_LEVEL = Pattern.compile("JAVA_(\\d+)");

    static Path root() {
        return RepoPaths.examplesRoot().resolve("scenarios");
    }

    /** Every scenario, lowest level first. A name is the scenario's identity, so it may appear only once. */
    static List<ShowroomScenario> all(Path root) {
        List<ShowroomScenario> scenarios = new ArrayList<>();
        for (Path levelDirectory : children(root)) {
            Matcher level = LEVEL_DIRECTORY.matcher(fileName(levelDirectory));
            if (!level.matches()) {
                throw new IllegalStateException("Expected a java<N> directory: " + levelDirectory);
            }
            for (Path directory : children(levelDirectory)) {
                scenarios.add(new ShowroomScenario(Integer.parseInt(level.group(1)), fileName(directory), directory));
            }
        }
        long names = scenarios.stream().map(ShowroomScenario::name).distinct().count();
        if (names != scenarios.size()) {
            throw new IllegalStateException("Two scenario folders share a name under " + root);
        }
        scenarios.sort(Comparator.comparingInt(ShowroomScenario::level).thenComparing(ShowroomScenario::name));
        return scenarios;
    }

    /** Every Java release from 8 that the bundled parser accepts, so a new one is tested as soon as it arrives. */
    static List<Integer> supportedLevels() {
        return Arrays.stream(LanguageLevel.values())
                .map(value -> PARSER_LEVEL.matcher(value.name()))
                .filter(Matcher::matches)
                .map(matcher -> Integer.parseInt(matcher.group(1)))
                .filter(release -> release >= JavaLanguageLevel.MIN_SUPPORTED_LEVEL)
                .sorted()
                .toList();
    }

    static FormatterConfig config(String name, int level) {
        String[] parts = name.split("-", 3);
        return FormatterConfig.builder()
                .wrapStyle(WrapStyle.valueOf(parts[0].toUpperCase(Locale.ROOT)))
                .closingParenOnNewLine(Boolean.parseBoolean(parts[2]))
                .javaLanguageLevel(JavaLanguageLevel.of(level))
                .build();
    }

    /** The supported levels this scenario is formatted at: its own and every higher one. */
    List<Integer> levels() {
        return supportedLevels().stream().filter(release -> release >= level).toList();
    }

    Path input() {
        return directory.resolve("input.java");
    }

    String expected(int atLevel, String config) {
        Path file = ExpectedOutputs.file(directory, level, new ExpectedOutputs.Variant(atLevel, config));
        return ExpectedOutputs.read(directory, file);
    }

    /** Reads with line endings normalised, so a CRLF checkout compares like an LF one. */
    static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String toString() {
        return "java" + level + "/" + name;
    }

    private static List<Path> children(Path directory) {
        try (Stream<Path> entries = Files.list(directory)) {
            // Finder and editors leave hidden files behind; they are not scenarios.
            return entries.filter(path -> !fileName(path).startsWith(".")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String fileName(Path path) {
        return String.valueOf(path.getFileName());
    }
}
