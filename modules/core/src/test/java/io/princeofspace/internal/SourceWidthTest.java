package io.princeofspace.internal;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.MatchAllPatternExpr;
import com.github.javaparser.ast.expr.RecordPatternExpr;
import com.github.javaparser.ast.expr.TextBlockLiteralExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.type.IntersectionType;
import com.github.javaparser.printer.DefaultPrettyPrinter;
import com.github.javaparser.printer.Printer;
import com.github.javaparser.utils.LineSeparator;
import io.princeofspace.RepoPaths;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link WidthMeasurer#sourceWidth} stands in for {@code Node.toString().length()}, so each width it gives has
 * to be the one the stock printer produces, and it may give a width without the tree's printer only where the
 * stock printer prints no comment.
 */
class SourceWidthTest {

    private static final JavaParser PARSER =
            new JavaParser(new ParserConfiguration().setLanguageLevel(JavaParserLanguageLevels.fromRelease(25)));
    private static final FormatterConfig DEFAULT_CONFIG = FormatterConfig.builder().build();

    @Test
    void gives_every_node_of_the_repository_sources_the_width_of_its_stock_text() throws IOException {
        Path root = RepoPaths.repoRoot();
        List<Path> sources;
        try (Stream<Path> core = Files.walk(root.resolve("modules/core/src"));
                Stream<Path> examples = Files.walk(root.resolve("examples"))) {
            sources = Stream.concat(core, examples)
                    .filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
        assertThat(sources).hasSizeGreaterThan(100);

        // The node being measured: the printer of each tree counts how often the tree is asked for it.
        Node[] measured = {null};
        int[] printsOfMeasured = {0};
        Printer printer = countingPrintsOf(measured, printsOfMeasured);
        int parsed = 0;
        int givenWithoutTheTree = 0;
        int leftToTheTree = 0;
        int givenOnSeveralLines = 0;
        for (Path source : sources) {
            ParseResult<CompilationUnit> result = PARSER.parse(Files.readString(source));
            if (!result.isSuccessful()) {
                // A fixture that is meant not to parse has no nodes to measure.
                continue;
            }
            parsed++;
            CompilationUnit unit = result.getResult().orElseThrow();
            unit.printer(printer);
            for (Node node : unit.findAll(Node.class)) {
                measured[0] = node;
                printsOfMeasured[0] = 0;
                int width = WidthMeasurer.sourceWidth(node);
                String where = "a %s in %s".formatted(node.getClass().getSimpleName(), root.relativize(source));
                // A node a comment could reach is printed by the tree's printer, for that node once.
                boolean aCommentCouldReachIt = stockPrinterCouldPrintAComment(node);
                assertThat(printsOfMeasured[0])
                        .as("prints by the tree's printer for %s", where)
                        .isEqualTo(aCommentCouldReachIt ? 1 : 0);
                if (aCommentCouldReachIt) {
                    leftToTheTree++;
                    continue;
                }
                String stockText = node.toString();
                assertThat(width)
                        .as("stock width of %s", where)
                        .isEqualTo(stockText.length() + StringLiteralFormatter.sourceEscapeExpansion(node));
                givenWithoutTheTree++;
                if (stockText.contains("\n")) {
                    givenOnSeveralLines++;
                }
            }
        }
        assertThat(parsed).isGreaterThan(100);
        assertThat(givenWithoutTheTree).isGreaterThan(20_000);
        assertThat(leftToTheTree).isGreaterThan(100);
        assertThat(givenOnSeveralLines).isGreaterThan(100);
    }

    /**
     * Node kinds the repository sources do not contain, so the walk over them never compares these. Each is put
     * into a short source here and held to the same stock width.
     */
    @Test
    void gives_the_stock_width_of_constructs_the_repository_sources_do_not_contain() {
        String members = """
                int @Ann [] outer @Ann [] = new int[1][2];
                int[] a = null, b[] = null, c[][] = null;
                int d[], e;
                void varargs(@Ann String... xs) {}
                class Nested<T extends Runnable & java.io.Serializable> {}
                java.util.List<? extends @Ann Number> upper;
                java.util.List<? super Integer> lower;
                @Ann(value = { 1, 2 }, name = "x") int annotated;
                """;
        String statements = """
                Object cast = (Runnable & java.io.Serializable) null;
                if (o instanceof Point(int x, int y) && x > y) { }
                if (o instanceof Line(Point(int x1, int y1), Point(var a, var b))) { }
                if (o instanceof Rect(_, _)) { }
                java.util.function.Function<Integer, Integer> f = (final int a) -> a + 1;
                java.util.function.BiFunction<Integer, Integer, Integer> g = (var a, var b) -> a + b;
                java.util.function.Supplier<int[]> arrays = int[]::new;
                java.util.function.Function<String, String> typed = this::<String>name;
                int[][] nested = new int[][] { { 1 }, { 2, 3 } };
                int stepped = i++ - --j + -k + ~bits + (flag ? 1 : 2);
                Object[] made = new Object[] { outer.new Inner<>(), a.b.c.d, f()[0], Outer.this.field, super.toString() };
                for (int i = 0, j = 1; i < j; i++, j--) { }
                @Ann int local = 1;
                """;
        ParseResult<CompilationUnit> result =
                PARSER.parse("class C {\n" + members + "\nvoid m() {\n" + statements + "\n}\n}\n");
        assertThat(result.isSuccessful()).as("parse problems: %s", result.getProblems()).isTrue();
        CompilationUnit unit = result.getResult().orElseThrow();
        Node[] measured = {null};
        int[] printsOfMeasured = {0};
        unit.printer(countingPrintsOf(measured, printsOfMeasured));

        Set<Class<?>> measuredKinds = new HashSet<>();
        for (Node node : unit.findAll(Node.class)) {
            if (node.getParentNode().isEmpty()) {
                // The root of a parse carries the line-separator key, which only the tree's printer answers for.
                continue;
            }
            measured[0] = node;
            printsOfMeasured[0] = 0;
            int width = WidthMeasurer.sourceWidth(node);
            String kind = node.getClass().getSimpleName();
            // The source holds no comment, so none of its nodes needs the tree's printer.
            assertThat(printsOfMeasured[0]).as("prints by the tree's printer for a %s", kind).isZero();
            assertThat(width)
                    .as("stock width of a %s", kind)
                    .isEqualTo(node.toString().length() + StringLiteralFormatter.sourceEscapeExpansion(node));
            measuredKinds.add(node.getClass());
        }
        assertThat(measuredKinds)
                .containsAll(Set.<Class<?>>of(IntersectionType.class, MatchAllPatternExpr.class, RecordPatternExpr.class));
    }

    /** Text the stock printer prints on several lines, indentation and line breaks included. */
    @Test
    void gives_the_stock_width_of_text_the_stock_printer_prints_on_several_lines() {
        Node[] measured = {null};
        int[] printsOfMeasured = {0};
        Printer printer = countingPrintsOf(measured, printsOfMeasured);
        for (String expression : List.of("(a, b) -> { return a; }", "\"\"\"\n    text\n    \"\"\"", "new Object() { int x; }")) {
            CompilationUnit unit = compilationUnit("class C {\n    Object f = " + expression + ";\n}\n", printer);
            Node initializer = unit.getType(0)
                    .getFields()
                    .get(0)
                    .getVariable(0)
                    .getInitializer()
                    .orElseThrow();
            assertThat(initializer.toString()).as("stock text of %s", expression).contains("\n");

            for (Node node : initializer.findAll(Node.class)) {
                measured[0] = node;
                printsOfMeasured[0] = 0;
                int width = WidthMeasurer.sourceWidth(node);
                String where = "a %s in %s".formatted(node.getClass().getSimpleName(), expression);
                assertThat(printsOfMeasured[0]).as("prints by the tree's printer for %s", where).isZero();
                assertThat(width)
                        .as("stock width of %s", where)
                        .isEqualTo(node.toString().length() + StringLiteralFormatter.sourceEscapeExpansion(node));
            }
        }
    }

    @Test
    void measures_a_text_block_without_asking_the_tree_for_it() {
        int[] prints = {0};
        CompilationUnit unit = compilationUnit("class C {\n    String greeting = \"\"\"\n        hello\n        \"\"\";\n}\n", countingInto(prints));
        TextBlockLiteralExpr textBlock = unit.findFirst(TextBlockLiteralExpr.class).orElseThrow();
        int stockWidth = textBlock.toString().length() + StringLiteralFormatter.sourceEscapeExpansion(textBlock);
        prints[0] = 0;

        assertThat(WidthMeasurer.sourceWidth(textBlock)).isEqualTo(stockWidth);
        assertThat(WidthMeasurer.flatWidth(textBlock, DEFAULT_CONFIG)).isEqualTo(stockWidth);
        assertThat(prints[0]).as("prints by the tree's printer").isZero();
    }

    /**
     * The widths are stated here by hand, from the text the stock printer is known to print for each node. A
     * node the stock printer prints differently without comments has its width from the tree's printer only, so
     * each of the four reasons for asking the tree is held to a width that says a comment, or the line separator
     * of the tree, is in it. One node without any of them is held to the tree not being asked.
     */
    @Test
    void gives_a_node_that_a_comment_or_a_line_separator_could_change_the_width_the_tree_prints() {
        String eol = System.lineSeparator();
        Node[] measured = {null};
        int[] printsOfMeasured = {0};
        CompilationUnit unit = compilationUnit("class C {\n"
                + "    int b = 2; // tail\n"
                + "    int[] made = { 1, /* inside */ 2 };\n"
                + "\n"
                + "    /* detached */\n"
                + "\n"
                + "    int x;\n"
                + "}\n", countingPrintsOf(measured, printsOfMeasured));

        // The trailing comment is the comment of its field, and the stock printer puts it in front.
        FieldDeclaration tailed = unit.getType(0).getFieldByName("b").orElseThrow();
        assertThat(tailed.getComment()).as("comment of the field").isPresent();
        assertThat(measuredByTheTree(measured, printsOfMeasured, tailed))
                .isEqualTo(("// tail" + eol + "int b = 2;").length());

        // The comment inside the initializer belongs to a node below the initializer, and the stock printer
        // breaks the line after it.
        ArrayInitializerExpr initializer = unit.findFirst(ArrayInitializerExpr.class).orElseThrow();
        assertThat(initializer.getComment()).isEmpty();
        assertThat(initializer.getAllContainedComments()).hasSize(1);
        assertThat(measuredByTheTree(measured, printsOfMeasured, initializer))
                .isEqualTo(("{ 1, /* inside */" + eol + "2 }").length());

        // A comment that a blank line separates from what follows it is an orphan comment of what contains
        // both, here the class, and the stock printer prints it in front of the field that follows.
        FieldDeclaration detached = unit.getType(0).getFieldByName("x").orElseThrow();
        assertThat(detached.getComment()).isEmpty();
        assertThat(detached.getAllContainedComments()).isEmpty();
        assertThat(detached.getParentNode().orElseThrow().getOrphanComments()).hasSize(1);
        assertThat(measuredByTheTree(measured, printsOfMeasured, detached))
                .isEqualTo(("/* detached */" + eol + "int x;").length());

        // The declarator under that field has no comment in or around it, so the tree's printer is not asked.
        VariableDeclarator declarator = tailed.getVariable(0);
        measured[0] = declarator;
        printsOfMeasured[0] = 0;
        int declaratorWidth = WidthMeasurer.sourceWidth(declarator);
        assertThat(printsOfMeasured[0]).as("prints by the tree's printer for the declarator").isZero();
        assertThat(declaratorWidth).isEqualTo("b = 2".length());

        // The root of a parse carries the line-separator key, and the stock printer breaks lines with it.
        BlockStmt block = PARSER.parseStatement("{\n    a();\n    b();\n}").getResult().orElseThrow().asBlockStmt();
        String underLf = "{\n    a();\n    b();\n}";
        block.setData(Node.LINE_SEPARATOR_KEY, LineSeparator.LF);
        assertThat(WidthMeasurer.sourceWidth(block)).isEqualTo(underLf.length());
        block.setData(Node.LINE_SEPARATOR_KEY, LineSeparator.CRLF);
        assertThat(WidthMeasurer.sourceWidth(block)).isEqualTo(underLf.replace("\n", "\r\n").length());
    }

    /**
     * Whether the stock printer could print a comment in the text of {@code node}, read with JavaParser's own
     * search rather than the one under test: a comment of its own, an orphan comment of its own or of its parent,
     * a comment of any kind at or below it, or the line-separator key.
     */
    private static boolean stockPrinterCouldPrintAComment(Node node) {
        if (node.containsData(Node.LINE_SEPARATOR_KEY) || node.getComment().isPresent()) {
            return true;
        }
        if (node.getParentNode().map(parent -> !parent.getOrphanComments().isEmpty()).orElse(false)) {
            return true;
        }
        return node.findAll(Node.class).stream().anyMatch(below -> below instanceof Comment
                || below.getComment().isPresent()
                || !below.getOrphanComments().isEmpty());
    }

    /** The width {@link WidthMeasurer#sourceWidth} gives for {@code node}, after checking the tree's printer gave it. */
    private static int measuredByTheTree(Node[] measured, int[] printsOfMeasured, Node node) {
        measured[0] = node;
        printsOfMeasured[0] = 0;
        int width = WidthMeasurer.sourceWidth(node);
        assertThat(printsOfMeasured[0]).as("prints by the tree's printer for a %s", node.getClass().getSimpleName())
                .isEqualTo(1);
        return width;
    }

    private static CompilationUnit compilationUnit(String source, Printer printer) {
        CompilationUnit unit = PARSER.parse(source).getResult().orElseThrow();
        unit.printer(printer);
        return unit;
    }

    /**
     * A stand-in for the printer of a tree: prints as the stock printer does and counts each node it is asked
     * for, in {@code prints}[0].
     */
    private static Printer countingInto(int[] prints) {
        return node -> {
            prints[0]++;
            return new DefaultPrettyPrinter().print(node);
        };
    }

    /**
     * A stand-in for the printer of a tree: prints as the stock printer does and counts in {@code prints}[0]
     * how often it is asked for the node held in {@code measured}[0]. JavaParser's own visitor asks the tree for
     * the text of some nodes inside the one it prints, such as the type of a variable, so a count over all
     * nodes would not tell whether the node itself was printed by the tree.
     */
    private static Printer countingPrintsOf(Node[] measured, int[] prints) {
        return node -> {
            if (isTheMeasuredNode(node, measured[0])) {
                prints[0]++;
            }
            return new DefaultPrettyPrinter().print(node);
        };
    }

    /**
     * Identity, not the structural equality {@code Node.equals} gives: only the measured node itself counts, and
     * an equal sibling, such as a second {@code int} in the same declaration, must not.
     */
    @SuppressWarnings("PMD.CompareObjectsWithEquals") // identity is what the count needs here
    private static boolean isTheMeasuredNode(Node node, Node measured) {
        return node == measured;
    }
}
