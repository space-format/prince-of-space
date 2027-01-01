package io.princeofspace;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
            Path directory = scenario.resolve("java" + level);
            rejectLinkedDirectory(directory);
            // A broken link is still the level's file, so reading it fails rather than using a lower level's.
            if (Files.exists(directory.resolve(name), LinkOption.NOFOLLOW_LINKS)) {
                return directory.resolve(name);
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
     * Replaces the scenario's expected files. The new files are all made before an old one is removed, so a failure to
     * make them, or to have a place for them, leaves the old ones as they were.
     *
     * @param scenario the scenario folder
     * @param lowest the level the scenario is stored at
     * @param outputs every output of the scenario, lowest level first and then in configuration order
     */
    static void write(Path scenario, int lowest, Map<Variant, String> outputs) throws IOException {
        List<Path> old = stored(scenario);
        Path staging = Files.createTempDirectory(scenario, ".regenerate");
        try {
            List<Path> staged = stage(staging, lowest, outputs);
            for (Path file : staged) {
                Path directory = parent(scenario.resolve(staging.relativize(file)));
                if (Files.exists(directory, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(directory)) {
                    throw new IllegalStateException("A file is in the way of a directory: " + directory);
                }
            }
            for (Path file : old) {
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IllegalStateException("A directory is in the way of a file: " + file);
                }
            }
            // Writing to a link would write into the file it names, so nothing old may stay.
            for (Path file : old) {
                Files.delete(file);
            }
            for (Path file : staged) {
                Path target = scenario.resolve(staging.relativize(file));
                Files.createDirectories(parent(target));
                Files.move(file, target);
            }
            for (Path directory : levelDirectories(scenario)) {
                if (isEmpty(directory)) {
                    Files.delete(directory);
                }
            }
        } finally {
            delete(staging);
        }
    }

    /** Makes the expected files under {@code root} and returns them in the order they were made. */
    private static List<Path> stage(Path root, int lowest, Map<Variant, String> outputs) throws IOException {
        List<Path> files = new ArrayList<>();
        Map<String, Path> written = new LinkedHashMap<>();
        Map<String, String> current = new LinkedHashMap<>();
        for (Map.Entry<Variant, String> output : outputs.entrySet()) {
            Variant variant = output.getKey();
            String text = output.getValue();
            String before = current.put(variant.config(), text);
            if (variant.level() != lowest && text.equals(before)) {
                continue;
            }
            Path directory = variant.level() == lowest ? root : root.resolve("java" + variant.level());
            Files.createDirectories(directory);
            Path file = directory.resolve(variant.config() + SUFFIX);
            Path first = written.putIfAbsent(text, file);
            if (first == null) {
                Files.writeString(file, text, StandardCharsets.UTF_8);
            } else {
                Files.createSymbolicLink(file, directory.relativize(first));
            }
            files.add(file);
        }
        return files;
    }

    private static void delete(Path staging) throws IOException {
        try (Stream<Path> entries = Files.walk(staging)) {
            for (Path entry : entries.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(entry);
            }
        }
    }

    private static boolean isEmpty(Path directory) throws IOException {
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.findAny().isEmpty();
        }
    }

    /**
     * Faults in the scenario folder's files for the levels it is tested at: a configuration with no file, a later level
     * file that no level reads or that repeats what the level reads without it, a file that is not the link or regular
     * file regeneration would make, and any file that should not be there.
     */
    static List<String> problems(Path scenario, int lowest, List<Integer> levels) {
        List<String> problems = new ArrayList<>();
        List<Path> unread = new ArrayList<>(stored(scenario));
        Map<String, Path> regular = new LinkedHashMap<>();
        Map<String, String> current = new LinkedHashMap<>();
        for (int level : levels) {
            for (String config : ShowroomScenario.CONFIGS) {
                Path file = file(scenario, lowest, new Variant(level, config));
                if (!Files.exists(file)) {
                    problems.add("missing: " + scenario.relativize(file));
                    continue;
                }
                String text = read(file);
                String before = current.put(config, text);
                if (!unread.remove(file)) {
                    continue;
                }
                if (level != lowest && text.equals(before)) {
                    problems.add("repeats the level below: " + scenario.relativize(file));
                    continue;
                }
                Path first = regular.putIfAbsent(text, file);
                if (first == null) {
                    if (Files.isSymbolicLink(file)) {
                        problems.add("should be a regular file: " + scenario.relativize(file));
                    }
                } else if (!linksTo(file, first)) {
                    problems.add("should link to " + scenario.relativize(first) + ": " + scenario.relativize(file));
                }
            }
        }
        unread.forEach(file -> problems.add("read by no level: " + scenario.relativize(file)));
        for (Path entry : entries(scenario)) {
            String name = String.valueOf(entry.getFileName());
            if (isLevelDirectory(entry)) {
                entries(entry).stream()
                        .filter(file -> !isOutput(file))
                        .forEach(file -> problems.add("unexpected file: " + scenario.relativize(file)));
            } else if (!name.equals("input.java") && !name.equals("notes.md") && !isOutput(entry)) {
                problems.add("unexpected file: " + name);
            }
        }
        return problems.stream().distinct().toList();
    }

    private static Path parent(Path path) {
        return Objects.requireNonNull(path.getParent(), () -> "No directory holds " + path);
    }

    private static boolean linksTo(Path link, Path target) {
        try {
            return Files.isSymbolicLink(link)
                    && Files.readSymbolicLink(link).equals(parent(link).relativize(target));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
        rejectLinkedDirectory(path);
        return Files.isDirectory(path)
                && LEVEL_DIRECTORY.matcher(String.valueOf(path.getFileName())).matches();
    }

    /* Following one would read, and regeneration would delete, files that belong somewhere else. */
    private static void rejectLinkedDirectory(Path path) {
        if (LEVEL_DIRECTORY.matcher(String.valueOf(path.getFileName())).matches() && Files.isSymbolicLink(path)) {
            throw new IllegalStateException("A java<N> directory may not be a symbolic link: " + path);
        }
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
