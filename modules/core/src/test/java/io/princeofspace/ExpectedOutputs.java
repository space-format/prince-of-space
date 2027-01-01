package io.princeofspace;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A scenario's expected outputs: {@code <config>.java} for each configuration, and {@code java<M>/<config>.java} where
 * the output changes at a later level {@code M}. A level reads the file of the highest such directory at or below it.
 * Files with the same text are symbolic links to the first of them, in level then configuration order.
 */
final class ExpectedOutputs {

    /** A level and configuration pair. */
    record Variant(int level, String config) {}

    private static final Pattern LEVEL_DIRECTORY = Pattern.compile("java\\d+");
    private static final String SUFFIX = ".java";
    /* What Git leaves in place of a link when it cannot create one: the target's path, with no line end. */
    private static final Pattern UNMADE_LINK = Pattern.compile("[\\w./-]+\\.java");

    private ExpectedOutputs() {}

    /** The file that holds the output of this level and configuration, for a scenario stored at {@code lowest}. */
    static Path file(Path scenario, int lowest, Variant variant) {
        String name = variant.config() + SUFFIX;
        for (int level = variant.level(); level > lowest; level--) {
            Path override = scenario.resolve("java" + level).resolve(name);
            if (Files.exists(override)) {
                return override;
            }
        }
        return scenario.resolve(name);
    }

    static String read(Path file) {
        String content = ShowroomScenario.read(file);
        if (UNMADE_LINK.matcher(content).matches()) {
            throw new IllegalStateException(file + " is a symbolic link checked out as text. Turn on symbolic links "
                    + "(git config core.symlinks true; on Windows also Developer Mode) and check the file out again.");
        }
        return content;
    }

    /**
     * Replaces the scenario's expected files.
     *
     * @param scenario the scenario folder
     * @param lowest the level the scenario is stored at
     * @param outputs every output of the scenario, lowest level first and then in configuration order
     */
    static void write(Path scenario, int lowest, Map<Variant, String> outputs) throws IOException {
        // Writing to a link would write into the file it names, so nothing old may stay.
        for (Path old : stored(scenario)) {
            Files.delete(old);
        }
        for (Path directory : levelDirectories(scenario)) {
            Files.delete(directory);
        }
        Map<String, Path> written = new LinkedHashMap<>();
        Map<String, String> current = new LinkedHashMap<>();
        for (Map.Entry<Variant, String> output : outputs.entrySet()) {
            Variant variant = output.getKey();
            String text = output.getValue();
            String before = current.put(variant.config(), text);
            if (variant.level() != lowest && text.equals(before)) {
                continue;
            }
            Path directory = variant.level() == lowest ? scenario : scenario.resolve("java" + variant.level());
            Files.createDirectories(directory);
            Path file = directory.resolve(variant.config() + SUFFIX);
            Path first = written.putIfAbsent(text, file);
            if (first == null) {
                Files.writeString(file, text, StandardCharsets.UTF_8);
            } else {
                Files.createSymbolicLink(file, directory.relativize(first));
            }
        }
    }

    /**
     * Faults in the scenario folder's files for the levels it is tested at: a configuration with no file, a later level
     * file that no level reads or that repeats what the level reads without it, and any file that should not be there.
     */
    static List<String> problems(Path scenario, int lowest, List<Integer> levels) {
        List<String> problems = new ArrayList<>();
        List<Path> unread = new ArrayList<>(stored(scenario));
        for (String config : ShowroomScenario.CONFIGS) {
            String before = null;
            for (int level : levels) {
                Path file = file(scenario, lowest, new Variant(level, config));
                if (!Files.exists(file)) {
                    problems.add("missing: " + scenario.relativize(file));
                    break;
                }
                String text = read(file);
                if (unread.remove(file) && level != lowest && text.equals(before)) {
                    problems.add("repeats the level below: " + scenario.relativize(file));
                }
                before = text;
            }
        }
        unread.forEach(file -> problems.add("read by no level: " + scenario.relativize(file)));
        for (Path entry : entries(scenario)) {
            String name = String.valueOf(entry.getFileName());
            boolean known = name.equals("input.java")
                    || name.equals("notes.md")
                    || isOutput(entry)
                    || isLevelDirectory(entry);
            if (!known) {
                problems.add("unexpected file: " + name);
            }
        }
        return problems;
    }

    /** Every expected file of the scenario, links included. */
    static List<Path> stored(Path scenario) {
        return Stream.concat(Stream.of(scenario), levelDirectories(scenario).stream())
                .flatMap(directory -> entries(directory).stream())
                .filter(ExpectedOutputs::isOutput)
                .toList();
    }

    private static boolean isOutput(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.endsWith(SUFFIX)
                && ShowroomScenario.CONFIGS.contains(name.substring(0, name.length() - SUFFIX.length()));
    }

    private static boolean isLevelDirectory(Path path) {
        return Files.isDirectory(path)
                && LEVEL_DIRECTORY.matcher(String.valueOf(path.getFileName())).matches();
    }

    private static List<Path> levelDirectories(Path scenario) {
        return entries(scenario).stream().filter(ExpectedOutputs::isLevelDirectory).toList();
    }

    private static List<Path> entries(Path directory) {
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.filter(path -> !String.valueOf(path.getFileName()).startsWith(".")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
