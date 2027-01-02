package io.princeofspace;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.Range;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.TypeDeclaration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Joins the per-scenario files into one file per Java version of the comparison page, which the
 * {@code :core:composeShowroomViews} task runs. A version shows every scenario stored at it or below, in number order.
 *
 * <p>Arguments: the scenarios directory and the directory to write into. Each {@code java<N>/} there gets
 * {@code FormatterShowcase.java}, the joined inputs the other formatters format, and {@code <config>.java}, the
 * joined expected outputs.
 */
public final class ComposeShowroomViews {

    /** The Java versions the comparison page offers. Scenarios may be stored at any level between them. */
    static final List<Integer> PAGE_VERSIONS = List.of(8, 17, 21, 25);

    private static final String PACKAGE = "package com.example.showcase;";
    /* A scenario that is only part of a type sits in this class, which the composed view replaces with its own. */
    private static final String WRAPPER = "class Scenario {";
    private static final String EMPTY_WRAPPER = "class Scenario {}";
    /* For a scenario that shows a constructor, which is valid Java only inside a class of the same name. */
    private static final String SHOWCASE_WRAPPER = "class FormatterShowcase {";

    private static final Set<String> WRAPPERS = Set.of(WRAPPER, SHOWCASE_WRAPPER, EMPTY_WRAPPER);

    private ComposeShowroomViews() {}

    public static void main(String[] args) throws IOException {
        compose(Path.of(args[0]), Path.of(args[1]));
    }

    static void compose(Path scenarios, Path target) throws IOException {
        List<ShowroomScenario> all = ShowroomScenario.all(scenarios);
        int newest = PAGE_VERSIONS.get(PAGE_VERSIONS.size() - 1);
        List<ShowroomScenario> unseen =
                all.stream().filter(scenario -> scenario.level() > newest).toList();
        if (!unseen.isEmpty()) {
            throw new IllegalStateException(
                    "The comparison page stops at Java " + newest + ", so add a version that shows " + unseen);
        }
        for (int level : PAGE_VERSIONS) {
            // The other formatters see one whole file per level: formatted alone, the imports would all look unused.
            List<ShowroomScenario> view = view(all, level);
            Path directory = target.resolve("java" + level);
            Files.createDirectories(directory);
            write(directory.resolve("FormatterShowcase.java"), view, true,
                    scenario -> ShowroomScenario.read(scenario.input()));
            for (String config : ShowroomScenario.CONFIGS) {
                write(directory.resolve(config + ".java"), view, false, scenario -> scenario.expected(level, config));
            }
        }
    }

    /** The scenarios one version of the page shows, in the order its joined files hold them. */
    static List<ShowroomScenario> view(List<ShowroomScenario> all, int level) {
        return all.stream()
                .filter(scenario -> scenario.level() <= level)
                .sorted(Comparator.comparing(ComposeShowroomViews::number)
                        .thenComparingInt(ShowroomScenario::level)
                        .thenComparing(ShowroomScenario::name))
                .toList();
    }

    /** Whether the input's outer class only makes it valid Java, so the joined files drop it. */
    static boolean isWrapped(String input, TypeDeclaration<?> type) {
        return WRAPPERS.contains(input.lines().toList().get(type.getBegin().orElseThrow().line - 1));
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
     * preceding imports and comments head the file, or the one type declaration every wrapped member goes into. Lines
     * below the last scenario's wrapper end the file.
     *
     * <p>Unformatted input gets a blank line below that declaration's opening brace; formatted output must not, because
     * the formatter removes one there (Rule 9).
     */
    static String join(List<String> outputs, boolean unformatted) {
        List<String> comments = new ArrayList<>();
        List<String> imports = new ArrayList<>();
        List<String> members = new ArrayList<>();
        List<String> ending = List.of();
        List<String> declaration = null;
        for (String output : outputs) {
            if (!ending.isEmpty()) {
                throw new IllegalStateException(
                        "Only the last scenario can have lines below its class, which end the joined file: " + ending);
            }
            List<String> lines = Arrays.asList(output.split("\n"));
            CompilationUnit unit = parse(output);
            // Taken from the syntax tree: a text block can hold a line that reads like a wrapper.
            int outer = unit.getType(0).getBegin().orElseThrow().line - 1;
            String opening = lines.get(outer);
            if (!WRAPPERS.contains(opening)) {
                if (declaration != null) {
                    throw new IllegalStateException(
                            "Two scenarios are not wrapped in 'class Scenario' or 'class FormatterShowcase'");
                }
                List<String> file = trim(lines);
                if (file.get(0).equals(PACKAGE)) {
                    file = trim(file.subList(1, file.size()));
                }
                declaration = withoutClosingBrace(file);
                continue;
            }
            // Comments go above every import: google-java-format and palantir refuse a comment between two imports.
            // No blank line between two scenarios' imports either, because the formatter keeps none there.
            splitHeading(unit, lines.subList(0, outer), comments, imports);
            int end = unit.getType(0).getEnd().orElseThrow().line;
            if (!opening.equals(EMPTY_WRAPPER)) {
                List<String> body = withoutClosingBrace(lines.subList(outer, end));
                addBlock(members, body.subList(1, body.size()));
            }
            ending = lines.subList(end, lines.size());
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
        file.addAll(ending);
        return String.join("\n", file) + "\n";
    }

    /**
     * Sorts the lines above a wrapper into comments and imports, and drops the package declaration. Declarations are cut
     * out by column, because a comment can open on the same line after one.
     */
    private static void splitHeading(
            CompilationUnit unit, List<String> heading, List<String> comments, List<String> imports) {
        List<Range> packageSpan = unit.getPackageDeclaration().flatMap(Node::getRange).stream().toList();
        List<Range> importSpans =
                unit.getImports().stream().flatMap(node -> node.getRange().stream()).toList();
        // A comment at the top of the file can belong to the unit itself, which its contained comments leave out.
        List<Range> commentSpans = Stream.concat(unit.getComment().stream(), unit.getAllContainedComments().stream())
                .flatMap(node -> node.getRange().stream())
                .toList();
        List<String> own = new ArrayList<>();
        boolean belowAnImport = false;
        for (int index = 0; index < heading.size(); index++) {
            int number = index + 1;
            String line = heading.get(index);
            StringBuilder rest = new StringBuilder(line);
            List<String> declared = new ArrayList<>();
            // From the right, so that the columns still to be cut keep their place.
            for (Range span : Stream.concat(packageSpan.stream(), importSpans.stream())
                    .filter(span -> span.begin.line <= number && number <= span.end.line)
                    .sorted(Comparator.comparingInt((Range span) -> span.begin.column).reversed())
                    .toList()) {
                int from = span.begin.line == number ? span.begin.column - 1 : 0;
                int to = span.end.line == number ? span.end.column : line.length();
                if (importSpans.contains(span)) {
                    declared.add(0, line.substring(from, to));
                }
                rest.delete(from, to);
            }
            imports.addAll(declared);
            belowAnImport |= !declared.isEmpty();
            boolean cut = rest.length() != line.length();
            boolean commented =
                    commentSpans.stream().anyMatch(span -> span.begin.line < number && number < span.end.line);
            // A blank line that only separated imports goes; one inside a comment is part of its text.
            if (cut ? !rest.toString().isBlank() : commented || !(line.isBlank() && belowAnImport)) {
                own.add(cut ? rest.toString().strip() : line);
            }
        }
        // A blank line between a heading comment and its imports stays, as the input has it.
        comments.addAll(belowAnImport ? withoutLeadingBlanks(own) : trim(own));
    }

    static CompilationUnit parse(String source) {
        ParserConfiguration configuration =
                new ParserConfiguration()
                        .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE)
                        // The formatter accepts escaped keywords; positions still refer to the source as written.
                        .setPreprocessUnicodeEscapes(true);
        ParseResult<CompilationUnit> parsed = new JavaParser(configuration).parse(source);
        // A syntax error can still return a recovered tree, whose ranges are not to be trusted. Only syntax errors carry
        // a cause; the rest come from language level validators, which wrongly reject `var` in scenario 007b's lambda.
        if (parsed.getProblems().stream().anyMatch(problem -> problem.getCause().isPresent())) {
            throw new IllegalStateException("A scenario does not parse: " + parsed.getProblems() + "\n" + source);
        }
        return parsed.getResult().orElseThrow();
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

    private static List<String> withoutLeadingBlanks(List<String> lines) {
        int from = 0;
        while (from < lines.size() && lines.get(from).isBlank()) {
            from++;
        }
        return lines.subList(from, lines.size());
    }

    static List<String> trim(List<String> lines) {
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
