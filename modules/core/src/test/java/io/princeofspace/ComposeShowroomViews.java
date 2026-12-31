package io.princeofspace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Joins the per-scenario files into one file per Java level, which the {@code :core:composeShowroomViews} task runs.
 * A level shows every scenario stored at it or below, in number order.
 *
 * <p>Arguments: the scenarios directory and the directory to write into. Each {@code java<N>/} there gets
 * {@code FormatterShowcase.java}, the joined inputs the other formatters format, and {@code <config>.java}, the
 * joined expected outputs.
 */
public final class ComposeShowroomViews {

    private static final String PACKAGE = "package com.example.showcase;";
    /* A scenario that is only part of a type sits in this class, which the composed view replaces with its own. */
    private static final String WRAPPER = "class Scenario {";
    private static final String EMPTY_WRAPPER = "class Scenario {}";
    /* For a scenario that shows a constructor, which is valid Java only inside a class of the same name. */
    private static final String SHOWCASE_WRAPPER = "class FormatterShowcase {";

    private ComposeShowroomViews() {}

    public static void main(String[] args) throws IOException {
        compose(Path.of(args[0]), Path.of(args[1]));
    }

    static void compose(Path scenarios, Path target) throws IOException {
        List<ShowroomScenario> all = ShowroomScenario.all(scenarios);
        for (int level : all.stream().map(ShowroomScenario::level).distinct().toList()) {
            // The other formatters see one whole file per level: formatted alone, the imports would all look unused.
            List<ShowroomScenario> view = all.stream()
                    .filter(scenario -> scenario.level() <= level)
                    .sorted(Comparator.comparing(ComposeShowroomViews::number)
                            .thenComparingInt(ShowroomScenario::level)
                            .thenComparing(ShowroomScenario::name))
                    .toList();
            Path directory = target.resolve("java" + level);
            Files.createDirectories(directory);
            write(directory.resolve("FormatterShowcase.java"), view, true,
                    scenario -> ShowroomScenario.read(scenario.input()));
            for (String config : ShowroomScenario.CONFIGS) {
                write(directory.resolve(config + ".java"), view, false, scenario -> ExpectedOutputs
                        .parse(ShowroomScenario.read(scenario.expected()))
                        .textFor(new ExpectedOutputs.Variant(level, config)));
            }
        }
    }

    private static String number(ShowroomScenario scenario) {
        return scenario.name().substring(0, scenario.name().indexOf('-'));
    }

    private static void write(
            Path file, List<ShowroomScenario> view, boolean unformatted, Function<ShowroomScenario, String> output)
            throws IOException {
        Files.writeString(file, join(view.stream().map(output).toList(), unformatted), StandardCharsets.UTF_8);
    }

    /**
     * Joins scenario files, raw or formatted. Each is either a wrapped scenario, whose wrapper lines are dropped and whose
     * preceding imports and comments head the file, or the one type declaration every wrapped member goes into.
     * Unformatted input gets a blank line below that declaration's opening brace; formatted output must not, because the
     * formatter removes one there (Rule 9).
     */
    static String join(List<String> outputs, boolean unformatted) {
        List<String> comments = new ArrayList<>();
        List<String> imports = new ArrayList<>();
        List<String> members = new ArrayList<>();
        List<String> declaration = null;
        for (String output : outputs) {
            List<String> lines = trim(Arrays.asList(output.split("\n")));
            if (!lines.isEmpty() && lines.get(0).equals(PACKAGE)) {
                lines = trim(lines.subList(1, lines.size()));
            }
            int wrapper = Math.max(
                    Math.max(lines.indexOf(WRAPPER), lines.indexOf(SHOWCASE_WRAPPER)), lines.indexOf(EMPTY_WRAPPER));
            if (wrapper < 0) {
                if (declaration != null) {
                    throw new IllegalStateException("Two scenarios are not wrapped in 'class Scenario'");
                }
                declaration = withoutClosingBrace(lines);
                continue;
            }
            // Comments go above every import: google-java-format and palantir refuse a comment between two imports.
            // No blank line between two scenarios' imports either, because the formatter keeps none there.
            List<String> above = trim(lines.subList(0, wrapper));
            int firstImport = 0;
            while (firstImport < above.size() && !above.get(firstImport).startsWith("import ")) {
                firstImport++;
            }
            comments.addAll(above.subList(0, firstImport));
            imports.addAll(above.subList(firstImport, above.size()));
            if (!lines.get(wrapper).equals(EMPTY_WRAPPER)) {
                addBlock(members, withoutClosingBrace(lines.subList(wrapper, lines.size())).subList(1,
                        lines.size() - wrapper - 1));
            }
        }
        if (declaration == null) {
            throw new IllegalStateException("No scenario declares the class that holds the others");
        }
        List<String> file = new ArrayList<>(List.of(PACKAGE));
        List<String> heading = new ArrayList<>(comments);
        heading.addAll(imports);
        addBlock(file, heading);
        addBlock(file, declaration);
        if (unformatted) {
            addBlock(file, members);
        } else {
            file.addAll(members);
        }
        file.add("}");
        return String.join("\n", file) + "\n";
    }

    /** The lines of a type without the brace that closes it, which {@code {}} shares with the opening line. */
    private static List<String> withoutClosingBrace(List<String> lines) {
        List<String> result = new ArrayList<>(lines);
        int last = result.size() - 1;
        String closing = result.get(last);
        if (closing.equals("}")) {
            result.remove(last);
        } else if (closing.endsWith("{}")) {
            result.set(last, closing.substring(0, closing.length() - 1));
        } else {
            throw new IllegalStateException("Expected a type's closing brace, found: " + closing);
        }
        return result;
    }

    private static void addBlock(List<String> target, List<String> block) {
        List<String> lines = trim(block);
        if (lines.isEmpty()) {
            return;
        }
        if (!target.isEmpty()) {
            target.add("");
        }
        target.addAll(lines);
    }

    private static List<String> trim(List<String> lines) {
        int from = 0;
        int to = lines.size();
        while (from < to && lines.get(from).isBlank()) {
            from++;
        }
        while (to > from && lines.get(to - 1).isBlank()) {
            to--;
        }
        return lines.subList(from, to);
    }
}
