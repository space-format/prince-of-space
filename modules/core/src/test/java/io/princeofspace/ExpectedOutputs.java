package io.princeofspace;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A scenario's {@code expected.txt}: one section per distinct output. A section header names every Java level and
 * configuration that produce the text below it, for example
 * {@code // === java 8 | balanced-* ; java 9+ | *-closingparen-true ===}. The text runs, byte for byte, to the next
 * header or the end of the file.
 */
record ExpectedOutputs(List<Section> sections) {

    /** A level and configuration pair. */
    record Variant(int level, String config) {}

    record Clause(List<LevelRange> levels, List<String> configs) {
        boolean covers(Variant variant) {
            return levels.stream().anyMatch(range -> range.covers(variant.level()))
                    && configs.stream().anyMatch(selector -> selects(selector, variant.config()));
        }
    }

    /** {@code to} is {@link Integer#MAX_VALUE} for an open range such as {@code 9+}. */
    record LevelRange(int from, int to) {
        boolean covers(int level) {
            return level >= from && level <= to;
        }

        @Override
        public String toString() {
            if (to == Integer.MAX_VALUE) {
                return from + "+";
            }
            return from == to ? String.valueOf(from) : from + "-" + to;
        }
    }

    record Section(String header, List<Clause> clauses, String text) {
        boolean covers(Variant variant) {
            return clauses.stream().anyMatch(clause -> clause.covers(variant));
        }
    }

    private static final Pattern HEADER = Pattern.compile("(?m)^// === (java .*) ===\n");
    private static final Pattern CLAUSE = Pattern.compile("java ([0-9+, -]+) \\| ([a-z*, -]+)");
    private static final Pattern CLAUSE_SEPARATOR = Pattern.compile(" ; ");
    private static final Pattern LIST_SEPARATOR = Pattern.compile(", ");
    private static final Pattern RANGE = Pattern.compile("(\\d+)(?:-(\\d+)|(\\+))?");

    static ExpectedOutputs parse(String content) {
        List<Section> sections = new ArrayList<>();
        Matcher header = HEADER.matcher(content);
        boolean found = header.find();
        if (!found || header.start() != 0) {
            throw new IllegalArgumentException("An expected file starts with a '// === java ... ===' header");
        }
        while (found) {
            String line = header.group(1);
            int textStart = header.end();
            found = header.find();
            int textEnd = found ? header.start() : content.length();
            sections.add(new Section(line, clauses(line), content.substring(textStart, textEnd)));
        }
        return new ExpectedOutputs(sections);
    }

    /** Writes outputs grouped by identical text, in the iteration order of {@code outputs}. */
    static String render(Map<Variant, String> outputs) {
        int highest = outputs.keySet().stream().mapToInt(Variant::level).max().orElseThrow();
        Map<String, Map<String, TreeSet<Integer>>> byText = new LinkedHashMap<>();
        outputs.forEach((variant, text) -> byText.computeIfAbsent(text, key -> new LinkedHashMap<>())
                .computeIfAbsent(variant.config(), key -> new TreeSet<>())
                .add(variant.level()));

        StringBuilder content = new StringBuilder();
        byText.forEach((text, levelsByConfig) -> {
            if (!text.endsWith("\n") || HEADER.matcher(text).find()) {
                throw new IllegalArgumentException("Output cannot be stored as a section: " + text);
            }
            Map<String, List<String>> configsByLevels = new LinkedHashMap<>();
            levelsByConfig.forEach((config, levels) -> configsByLevels
                    .computeIfAbsent(describeLevels(levels, highest), key -> new ArrayList<>())
                    .add(config));
            List<String> clauses = new ArrayList<>();
            configsByLevels.forEach((levels, configs) ->
                    clauses.add("java " + levels + " | " + describeConfigs(configs)));
            content.append("// === ").append(String.join(" ; ", clauses)).append(" ===\n").append(text);
        });
        return content.toString();
    }

    /** Coverage faults for the given pairs: one covered by no section or by several, and a section covering none. */
    List<String> coverageProblems(List<Variant> variants) {
        List<String> problems = new ArrayList<>();
        for (Variant variant : variants) {
            String pair = "java " + variant.level() + " " + variant.config();
            int covering = Math.toIntExact(sections.stream().filter(section -> section.covers(variant)).count());
            switch (covering) {
                case 0 -> problems.add(pair + " is covered by no section");
                case 1 -> { }
                default -> problems.add(pair + " is covered by " + covering + " sections");
            }
        }
        for (Section section : sections) {
            if (variants.stream().noneMatch(section::covers)) {
                problems.add("unused section: " + section.header());
            }
        }
        return problems;
    }

    String textFor(Variant variant) {
        return sections.stream()
                .filter(section -> section.covers(variant))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No section covers " + variant))
                .text();
    }

    private static List<Clause> clauses(String line) {
        List<Clause> clauses = new ArrayList<>();
        for (String part : CLAUSE_SEPARATOR.split(line, -1)) {
            Matcher clause = CLAUSE.matcher(part);
            if (!clause.matches()) {
                throw new IllegalArgumentException("Unreadable section header clause: " + part);
            }
            List<LevelRange> levels = new ArrayList<>();
            for (String range : LIST_SEPARATOR.split(clause.group(1), -1)) {
                Matcher matcher = RANGE.matcher(range);
                if (!matcher.matches()) {
                    throw new IllegalArgumentException("Unreadable level range: " + range);
                }
                int from = Integer.parseInt(matcher.group(1));
                int to = matcher.group(3) != null
                        ? Integer.MAX_VALUE
                        : Integer.parseInt(matcher.group(2) != null ? matcher.group(2) : matcher.group(1));
                levels.add(new LevelRange(from, to));
            }
            clauses.add(new Clause(levels, List.of(LIST_SEPARATOR.split(clause.group(2), -1))));
        }
        return clauses;
    }

    private static boolean selects(String selector, String config) {
        return config.matches(selector.replace("*", ".*"));
    }

    private static String describeLevels(TreeSet<Integer> levels, int highest) {
        List<String> ranges = new ArrayList<>();
        Integer from = levels.first();
        while (from != null) {
            int to = from;
            while (levels.contains(to + 1)) {
                to++;
            }
            ranges.add(new LevelRange(from, to == highest ? Integer.MAX_VALUE : to).toString());
            from = levels.higher(to);
        }
        return String.join(", ", ranges);
    }

    private static String describeConfigs(List<String> configs) {
        if (configs.containsAll(ShowroomScenario.CONFIGS)) {
            return "*";
        }
        List<String> remaining = new ArrayList<>(configs);
        List<String> selectors = new ArrayList<>();
        for (String selector : List.of("*-closingparen-false", "*-closingparen-true", "balanced-*", "narrow-*", "wide-*")) {
            List<String> matched = ShowroomScenario.CONFIGS.stream().filter(config -> selects(selector, config)).toList();
            if (remaining.containsAll(matched)) {
                selectors.add(selector);
                remaining.removeAll(matched);
            }
        }
        selectors.addAll(remaining);
        return String.join(", ", selectors);
    }
}
