package io.princeofspace;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.TypeDeclaration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Cuts each whole file behind the comparison page, ours and the other formatters', back into one block per scenario,
 * which the {@code :core:splitShowroomViews} task runs. No formatter adds, drops or reorders the members of a class, so
 * a scenario's block is found by counting the members its input has.
 *
 * <p>Arguments: the scenarios directory, the composed views, the other formatters' outputs and the directory to write
 * into. Each {@code java<N>/} there gets {@code scenarios.tsv} (folder, number, lowest Java level and title, in the
 * order the files hold them) and one {@code <folder>/<output>.java} per scenario and output.
 */
public final class SplitShowroomViews {

    private static final Pattern TITLE = Pattern.compile("//\\s*Scenario\\s+\\w+:\\s*(.+)");

    /** A scenario's share of a whole file: how many members are its own, and whether its input declares the class. */
    record Share(ShowroomScenario scenario, int members, boolean declaresTheClass) {

        static Share of(ShowroomScenario scenario) {
            String input = ShowroomScenario.read(scenario.input());
            TypeDeclaration<?> type = ComposeShowroomViews.parse(input).getType(0);
            return new Share(scenario, type.getMembers().size(), !ComposeShowroomViews.isWrapped(input, type));
        }
    }

    private SplitShowroomViews() {}

    public static void main(String[] args) throws IOException {
        split(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]), Path.of(args[3]));
    }

    static void split(Path scenarios, Path views, Path external, Path target) throws IOException {
        List<ShowroomScenario> all = ShowroomScenario.all(scenarios);
        List<Path> formatters;
        try (Stream<Path> entries = Files.list(external)) {
            formatters = entries.filter(Files::isDirectory).sorted().toList();
        }
        for (int level : ComposeShowroomViews.PAGE_VERSIONS) {
            List<Share> shares = pageOrder(ComposeShowroomViews.view(all, level).stream().map(Share::of).toList());
            Map<String, Path> outputs = new LinkedHashMap<>();
            for (String config : ShowroomScenario.CONFIGS) {
                outputs.put(config, views.resolve("java" + level).resolve(config + ".java"));
            }
            for (Path formatter : formatters) {
                outputs.put(String.valueOf(formatter.getFileName()), formatter.resolve("java" + level + ".java"));
            }
            Path directory = Files.createDirectories(target.resolve("java" + level));
            for (Map.Entry<String, Path> output : outputs.entrySet()) {
                List<String> blocks = blocks(ShowroomScenario.read(output.getValue()), shares, output.getValue());
                for (int index = 0; index < shares.size(); index++) {
                    Path scenario = Files.createDirectories(
                            directory.resolve(shares.get(index).scenario().name()));
                    Files.writeString(
                            scenario.resolve(output.getKey() + ".java"), blocks.get(index), StandardCharsets.UTF_8);
                }
            }
            Files.write(
                    directory.resolve("scenarios.tsv"),
                    shares.stream().map(share -> row(share.scenario())).toList(),
                    StandardCharsets.UTF_8);
        }
    }

    /**
     * The order a whole file holds the scenarios in: one that is only comments and imports heads the file, then the one
     * that declares the class, then the rest as the view has them.
     */
    static List<Share> pageOrder(List<Share> view) {
        List<Share> ordered = new ArrayList<>(view);
        ordered.sort((first, second) -> Integer.compare(rank(first), rank(second)));
        return ordered;
    }

    private static int rank(Share share) {
        if (share.declaresTheClass()) {
            return 1;
        }
        return share.members() == 0 ? 0 : 2;
    }

    /** One block per share, without its surrounding blank lines. Together they hold every other line of the file. */
    static List<String> blocks(String output, List<Share> shares, Path file) {
        CompilationUnit unit = ComposeShowroomViews.parse(output);
        TypeDeclaration<?> type = unit.getType(0);
        int counted = shares.stream().mapToInt(Share::members).sum();
        if (type.getMembers().size() != counted) {
            throw new IllegalStateException(
                    file + " has " + type.getMembers().size() + " members, the scenario inputs have " + counted);
        }
        List<String> lines = Arrays.asList(output.split("\n"));
        int importsEnd = unit.getImports().stream()
                .mapToInt(SplitShowroomViews::lastLine)
                .max()
                .orElse(0);
        int brace = type.getName().getBegin().orElseThrow().line;
        while (!lines.get(brace - 1).contains("{")) {
            brace++;
        }
        List<String> blocks = new ArrayList<>();
        int from = 0;
        int member = 0;
        for (int index = 0; index < shares.size(); index++) {
            Share share = shares.get(index);
            member += share.members();
            // Only the file's head can be cut out for a scenario without members, and it ends with the last import.
            boolean memberless = share.members() == 0 && !share.declaresTheClass();
            if (memberless && (index > 0 || importsEnd == 0)) {
                throw new IllegalStateException(
                        file + " has no lines that can be told apart as " + share.scenario() + "'s");
            }
            int to;
            if (index == shares.size() - 1) {
                to = lines.size();
            } else if (share.members() > 0) {
                to = lastLine(type.getMember(member - 1));
            } else if (share.declaresTheClass()) {
                to = brace;
            } else {
                to = importsEnd;
            }
            blocks.add(String.join("\n", ComposeShowroomViews.trim(lines.subList(from, to))));
            from = to;
        }
        return blocks;
    }

    private static int lastLine(Node node) {
        return node.getEnd().orElseThrow().line;
    }

    private static String row(ShowroomScenario scenario) {
        String name = scenario.name();
        int dash = name.indexOf('-');
        String number = name.substring(0, dash).replaceFirst("^0+", "");
        Matcher comment = TITLE.matcher(ShowroomScenario.read(scenario.input()));
        String words = name.substring(dash + 1).replace('-', ' ');
        String title = comment.find()
                ? comment.group(1).strip()
                : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
        return String.join("\t", name, number, String.valueOf(scenario.level()), title);
    }
}
