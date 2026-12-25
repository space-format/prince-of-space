package io.princeofspace.internal;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.FieldDeclaration;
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
 * to be the one the stock printer produces, comments included. Only a node carrying a line separator of its own
 * needs the tree's printer.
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
        int commented = 0;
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
                // Read before the stock text below, which asks the tree's printer for the node again.
                int printsByTheTree = printsOfMeasured[0];
                String where = "a %s in %s".formatted(node.getClass().getSimpleName(), root.relativize(source));
                String stockText = node.toString();
                assertThat(width)
                        .as("stock width of %s", where)
                        .isEqualTo(stockText.length() + StringLiteralFormatter.sourceEscapeExpansion(node));
                if (node.containsData(Node.LINE_SEPARATOR_KEY)) {
                    continue;
                }
                assertThat(printsByTheTree).as("prints by the tree's printer for %s", where).isZero();
                givenWithoutTheTree++;
                if (stockText.contains("//") || stockText.contains("/*")) {
                    commented++;
                }
                if (stockText.contains("\n")) {
                    givenOnSeveralLines++;
                }
            }
        }
        assertThat(parsed).isGreaterThan(100);
        assertThat(givenWithoutTheTree).isGreaterThan(20_000);
        assertThat(commented).isGreaterThan(100);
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
            // Below the parse root no node carries a line separator, so none of them needs the tree's printer.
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
     * Commented lists: a comment per row, one per element and a free-standing one before the closing
     * brace. The stock printer's text is the expected value for every node below the array.
     */
    @Test
    void gives_the_stock_width_of_every_node_of_a_commented_list() {
        for (String elements : List.of(
                "1, 2, // first row\n        3, 4 // second row\n",
                "1, // one\n        2, /* two */\n        3 // three\n",
                "1,\n        /* above two */\n        2,\n        3,\n        // end of table\n")) {
            int[] prints = {0};
            CompilationUnit unit = compilationUnit(
                    "class C {\n    int[] made = {\n        " + elements + "    };\n}\n", countingInto(prints));
            ArrayInitializerExpr array = unit.findFirst(ArrayInitializerExpr.class).orElseThrow();
            for (Node node : array.findAll(Node.class)) {
                prints[0] = 0;
                int width = WidthMeasurer.sourceWidth(node);
                assertThat(prints[0]).as("prints by the tree's printer for %s", node.getClass()).isZero();
                assertThat(width)
                        .as("stock width of a %s in %s", node.getClass().getSimpleName(), elements)
                        .isEqualTo(node.toString().length() + StringLiteralFormatter.sourceEscapeExpansion(node));
            }
        }
    }

    /**
     * The widths are stated here by hand, from the text the stock printer is known to print for each node, so a
     * width that says a comment is in the text cannot come from a printer that drops comments.
     */
    @Test
    void gives_commented_nodes_their_width_and_leaves_only_a_line_separator_to_the_tree() {
        String eol = System.lineSeparator();
        Node[] measured = {null};
        int[] prints = {0};
        CompilationUnit unit = compilationUnit("class C {\n"
                + "    int b = 2; // tail\n"
                + "    int[] made = { 1, /* inside */ 2 };\n"
                + "\n"
                + "    /* detached */\n"
                + "\n"
                + "    int x;\n"
                + "}\n", countingPrintsOf(measured, prints));
        FieldDeclaration tailed = unit.getType(0).getFieldByName("b").orElseThrow();
        ArrayInitializerExpr initializer = unit.findFirst(ArrayInitializerExpr.class).orElseThrow();
        FieldDeclaration detached = unit.getType(0).getFieldByName("x").orElseThrow();
        assertThat(detached.getParentNode().orElseThrow().getOrphanComments()).hasSize(1);

        measured[0] = tailed;
        // The trailing comment is the comment of its field, and the stock printer puts it in front.
        assertThat(WidthMeasurer.sourceWidth(tailed)).isEqualTo(("// tail" + eol + "int b = 2;").length());
        measured[0] = initializer;
        // The comment inside the initializer makes the stock printer break the line after it.
        assertThat(WidthMeasurer.sourceWidth(initializer))
                .isEqualTo(("{ 1, /* inside */" + eol + "2 }").length());
        measured[0] = detached;
        // A free-standing comment of the class is printed in front of the field that follows it.
        assertThat(WidthMeasurer.sourceWidth(detached)).isEqualTo(("/* detached */" + eol + "int x;").length());
        assertThat(prints[0]).as("prints by the tree's printer").isZero();

        // The root of a parse carries the line-separator key, and the stock printer breaks lines with it.
        BlockStmt block = PARSER.parseStatement("{\n    a();\n    b();\n}").getResult().orElseThrow().asBlockStmt();
        String underLf = "{\n    a();\n    b();\n}";
        block.setData(Node.LINE_SEPARATOR_KEY, LineSeparator.LF);
        assertThat(WidthMeasurer.sourceWidth(block)).isEqualTo(underLf.length());
        block.setData(Node.LINE_SEPARATOR_KEY, LineSeparator.CRLF);
        assertThat(WidthMeasurer.sourceWidth(block)).isEqualTo(underLf.replace("\n", "\r\n").length());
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
