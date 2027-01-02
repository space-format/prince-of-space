package io.princeofspace;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A scenario's expected outputs, in its {@code output} directory: {@code <config>.java} for each configuration, and
 * {@code java<M>/<config>.java} where the output changes at a later level {@code M}. A level reads the file of the
 * highest such directory at or below it. Files with the same text are symbolic links to the first of them, in level then
 * configuration order.
 */
final class ExpectedOutputs {

    /** A level and configuration pair. */
    record Variant(int level, String config) {}

    private static final String DIRECTORY = "output";
    private static final Pattern LEVEL_DIRECTORY = Pattern.compile("java\\d+");
    private static final String SUFFIX = ".java";
    private static final Set<String> SCENARIO_ENTRIES = Set.of("input.java", "notes.md", DIRECTORY);
    /* What Git leaves in place of a link when it cannot create one: the target's path, with no line end. */
    private static final Pattern UNMADE_LINK = Pattern.compile("[\\w./-]+\\.java");

    private ExpectedOutputs() {}

    /** The file that holds the output of this level and configuration, for a scenario stored at {@code lowest}. */
    static Path file(Path scenario, int lowest, Variant variant) {
        String name = variant.config() + SUFFIX;
        Path outputs = outputDirectory(scenario);
        for (int level = variant.level(); level > lowest; level--) {
            Path directory = outputs.resolve("java" + level);
            rejectLinkedDirectory(directory);
            // A broken link is still the level's file, so reading it fails rather than using a lower level's.
            if (Files.exists(directory.resolve(name), LinkOption.NOFOLLOW_LINKS)) {
                return directory.resolve(name);
            }
        }
        return outputs.resolve(name);
    }

    private static Path outputDirectory(Path scenario) {
        Path outputs = scenario.resolve(DIRECTORY);
        rejectLinkedDirectory(outputs);
        return outputs;
    }

    /**
     * Reads an output. A link is followed only straight to a regular output file of the same scenario, spelled as
     * regeneration spells it, and the file that was checked is the one read.
     */
    static String read(Path scenario, Path file) {
        Path source = file;
        if (Files.isSymbolicLink(file)) {
            Path spelled = linkTarget(file);
            Path target = parent(file).resolve(spelled).normalize();
            Path directory = parent(target);
            Path outputs = outputDirectory(scenario);
            boolean inScenario = directory.equals(outputs)
                    || (outputs.equals(directory.getParent()) && isLevelDirectory(directory));
            // The system resolves `..` after following a directory link, so another spelling can reach another file.
            if (!inScenario
                    || !spelled.equals(parent(file).relativize(target))
                    || !isOutput(target)
                    || !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException(
                        file + " must link straight to a regular output file of its scenario, not " + spelled);
            }
            source = target;
        }
        String content = ShowroomScenario.read(source);
        if (UNMADE_LINK.matcher(content).matches()) {
            throw new IllegalStateException(file + " is a symbolic link checked out as text. Turn on symbolic links "
                    + "(git config core.symlinks true; on Windows also Developer Mode) and check the file out again.");
        }
        return content;
    }

    /**
     * Replaces the scenario's expected files. Every new file is made first and then moved over the old one, and files no
     * longer wanted are removed last, so a failure part way leaves no output missing.
     *
     * @param scenario the scenario folder
     * @param lowest the level the scenario is stored at
     * @param outputs every output of the scenario, lowest level first and then in configuration order
     */
    static void write(Path scenario, int lowest, Map<Variant, String> outputs) throws IOException {
        Path directory = outputDirectory(scenario);
        List<Path> old = stored(scenario);
        Path staging = Files.createTempDirectory(scenario, ".regenerate");
        try {
            List<Path> staged = stage(staging, lowest, outputs);
            for (Path file : staged) {
                Path holder = parent(directory.resolve(staging.relativize(file)));
                if (Files.exists(holder, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(holder)) {
                    throw new IllegalStateException("A file is in the way of a directory: " + holder);
                }
            }
            for (Path file : old) {
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IllegalStateException("A directory is in the way of a file: " + file);
                }
            }
            List<Path> installed = new ArrayList<>();
            for (Path file : staged) {
                Path target = directory.resolve(staging.relativize(file));
                Files.createDirectories(parent(target));
                // A rename replaces the old file or link itself; it never writes into the file a link names.
                Files.move(file, target, StandardCopyOption.ATOMIC_MOVE);
                installed.add(target);
            }
            for (Path file : old) {
                if (!installed.contains(file)) {
                    Files.delete(file);
                }
            }
            for (Path level : levelDirectories(directory)) {
                if (isEmpty(level)) {
                    Files.delete(level);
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
                String text = read(scenario, file);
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
        Path outputs = outputDirectory(scenario);
        Stream.of(
                        entries(scenario).stream().filter(entry -> !SCENARIO_ENTRIES.contains(name(entry))),
                        entries(outputs).stream().filter(entry -> !isOutput(entry) && !isLevelDirectory(entry)),
                        levelDirectories(outputs).stream()
                                .flatMap(level -> entries(level).stream())
                                .filter(entry -> !isOutput(entry)))
                .flatMap(unexpected -> unexpected)
                .forEach(entry -> problems.add("unexpected file: " + scenario.relativize(entry)));
        return problems.stream().distinct().toList();
    }

    private static Path parent(Path path) {
        return Objects.requireNonNull(path.getParent(), () -> "No directory holds " + path);
    }

    private static boolean linksTo(Path link, Path target) {
        return Files.isSymbolicLink(link) && linkTarget(link).equals(parent(link).relativize(target));
    }

    private static Path linkTarget(Path link) {
        try {
            return Files.readSymbolicLink(link);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Every expected file of the scenario, links included. */
    static List<Path> stored(Path scenario) {
        Path outputs = outputDirectory(scenario);
        return Stream.concat(Stream.of(outputs), levelDirectories(outputs).stream())
                .flatMap(directory -> entries(directory).stream())
                .filter(ExpectedOutputs::isOutput)
                .toList();
    }

    private static boolean isOutput(Path file) {
        String name = name(file);
        return name.endsWith(SUFFIX)
                && ShowroomScenario.CONFIGS.contains(name.substring(0, name.length() - SUFFIX.length()));
    }

    private static boolean isLevelDirectory(Path path) {
        if (!LEVEL_DIRECTORY.matcher(name(path)).matches()) {
            return false;
        }
        rejectLinkedDirectory(path);
        return Files.isDirectory(path);
    }

    /* Following one would read, and regeneration would delete, files that belong somewhere else. */
    private static void rejectLinkedDirectory(Path path) {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try {
            BasicFileAttributes attributes =
                    Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            // A Windows junction is not a symbolic link to Java: it is a directory that is also "other".
            if (attributes.isSymbolicLink() || attributes.isOther()) {
                throw new IllegalStateException("An output directory may not be a symbolic link or junction: " + path);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Path> levelDirectories(Path outputs) {
        return entries(outputs).stream().filter(ExpectedOutputs::isLevelDirectory).toList();
    }

    /** A new scenario has no output directory yet, so one that is absent, or a file, has no entries. */
    private static List<Path> entries(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.filter(path -> !name(path).startsWith(".")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String name(Path path) {
        return String.valueOf(path.getFileName());
    }
}
