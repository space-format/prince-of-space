package io.princeofspace.internal;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.ArrayCreationLevel;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.LineComment;
import com.github.javaparser.ast.expr.ArrayAccessExpr;
import com.github.javaparser.ast.expr.ArrayCreationExpr;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.BooleanLiteralExpr;
import com.github.javaparser.ast.expr.CastExpr;
import com.github.javaparser.ast.expr.CharLiteralExpr;
import com.github.javaparser.ast.expr.ClassExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.DoubleLiteralExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.InstanceOfExpr;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.LongLiteralExpr;
import com.github.javaparser.ast.expr.MarkerAnnotationExpr;
import com.github.javaparser.ast.expr.MatchAllPatternExpr;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.MethodReferenceExpr;
import com.github.javaparser.ast.expr.Name;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.NullLiteralExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.RecordPatternExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.SuperExpr;
import com.github.javaparser.ast.expr.ThisExpr;
import com.github.javaparser.ast.expr.TypeExpr;
import com.github.javaparser.ast.expr.TypePatternExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.type.ArrayType;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.IntersectionType;
import com.github.javaparser.ast.type.PrimitiveType;
import com.github.javaparser.ast.type.TypeParameter;
import com.github.javaparser.ast.type.UnionType;
import com.github.javaparser.ast.type.UnknownType;
import com.github.javaparser.ast.type.VarType;
import com.github.javaparser.ast.type.VoidType;
import com.github.javaparser.ast.type.WildcardType;
import com.github.javaparser.utils.LineSeparator;
import io.princeofspace.RepoPaths;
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
 * {@link StockSourceWidth} stands in for {@code Node.toString()} wherever it answers, so each width it
 * returns has to be the one the stock printer produces.
 */
class StockSourceWidthTest {

    /** Every node kind the repository sources exercise through the counter; each is compared with the stock text. */
    private static final Set<Class<?>> COUNTED_KINDS = Set.<Class<?>>of(
            ArrayAccessExpr.class,
            ArrayCreationExpr.class,
            ArrayCreationLevel.class,
            ArrayInitializerExpr.class,
            ArrayType.class,
            AssignExpr.class,
            BinaryExpr.class,
            BooleanLiteralExpr.class,
            CastExpr.class,
            CharLiteralExpr.class,
            ClassExpr.class,
            ClassOrInterfaceType.class,
            ConditionalExpr.class,
            DoubleLiteralExpr.class,
            EnclosedExpr.class,
            ExpressionStmt.class,
            FieldAccessExpr.class,
            InstanceOfExpr.class,
            IntegerLiteralExpr.class,
            LambdaExpr.class,
            LongLiteralExpr.class,
            MarkerAnnotationExpr.class,
            MemberValuePair.class,
            MethodCallExpr.class,
            MethodReferenceExpr.class,
            Name.class,
            NameExpr.class,
            NormalAnnotationExpr.class,
            NullLiteralExpr.class,
            ObjectCreationExpr.class,
            Parameter.class,
            PrimitiveType.class,
            SimpleName.class,
            SingleMemberAnnotationExpr.class,
            StringLiteralExpr.class,
            SuperExpr.class,
            ThisExpr.class,
            TypeExpr.class,
            TypeParameter.class,
            TypePatternExpr.class,
            UnaryExpr.class,
            UnionType.class,
            UnknownType.class,
            VarType.class,
            VariableDeclarator.class,
            VariableDeclarationExpr.class,
            VoidType.class,
            WildcardType.class);

    /** What {@link WidthMeasurer#sourceWidth} asked the stock printer for before the counter existed. */
    private static int stockWidth(Node node) {
        return node.toString().length() + StringLiteralFormatter.sourceEscapeExpansion(node);
    }

    @Test
    void counts_what_the_stock_printer_prints_for_every_node_of_the_repository_sources() throws IOException {
        JavaParser parser = new JavaParser(
                new ParserConfiguration().setLanguageLevel(JavaParserLanguageLevels.fromRelease(25)));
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

        Set<Class<?>> countedKinds = new HashSet<>();
        int parsed = 0;
        int counted = 0;
        for (Path source : sources) {
            ParseResult<CompilationUnit> result = parser.parse(Files.readString(source));
            if (!result.isSuccessful()) {
                // A fixture that is meant not to parse has no nodes to count.
                continue;
            }
            parsed++;
            for (Node node : result.getResult().orElseThrow().findAll(Node.class)) {
                int width = StockSourceWidth.measure(node);
                if (width == StockSourceWidth.UNSUPPORTED) {
                    continue;
                }
                countedKinds.add(node.getClass());
                assertThat(width)
                        .as("stock width of a %s in %s", node.getClass().getSimpleName(), root.relativize(source))
                        .isEqualTo(stockWidth(node));
                counted++;
            }
        }
        assertThat(parsed).isGreaterThan(100);
        assertThat(counted).isGreaterThan(20_000);
        assertThat(countedKinds).containsAll(COUNTED_KINDS);
    }

    /**
     * Node kinds the repository sources do not contain, so the walk over them never compares these. Each is
     * put into a short source here and held to the same stock width.
     */
    @Test
    void counts_what_the_stock_printer_prints_for_constructs_the_repository_sources_do_not_contain() {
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
        JavaParser parser = new JavaParser(
                new ParserConfiguration().setLanguageLevel(JavaParserLanguageLevels.fromRelease(25)));
        ParseResult<CompilationUnit> result = parser.parse("class C {\n" + members + "\nvoid m() {\n" + statements + "\n}\n}\n");
        assertThat(result.isSuccessful()).as("parse problems: %s", result.getProblems()).isTrue();

        Set<Class<?>> countedKinds = new HashSet<>();
        for (Node node : result.getResult().orElseThrow().findAll(Node.class)) {
            int width = StockSourceWidth.measure(node);
            if (width == StockSourceWidth.UNSUPPORTED) {
                continue;
            }
            countedKinds.add(node.getClass());
            assertThat(width)
                    .as("stock width of a %s", node.getClass().getSimpleName())
                    .isEqualTo(stockWidth(node));
        }
        assertThat(countedKinds)
                .containsAll(Set.<Class<?>>of(IntersectionType.class, MatchAllPatternExpr.class, RecordPatternExpr.class));
    }

    @Test
    void leaves_to_the_stock_printer_a_node_that_a_comment_could_be_printed_around() {
        SimpleName named = new SimpleName("value");
        assertThat(StockSourceWidth.measure(named)).isEqualTo("value".length());

        named.setComment(new BlockComment());
        assertThat(StockSourceWidth.measure(named)).isEqualTo(StockSourceWidth.UNSUPPORTED);

        SimpleName commented = new SimpleName("other");
        commented.addOrphanComment(new LineComment());
        assertThat(StockSourceWidth.measure(commented)).isEqualTo(StockSourceWidth.UNSUPPORTED);

        ArrayInitializerExpr array = new ArrayInitializerExpr(new NodeList<>(new IntegerLiteralExpr("1")));
        IntegerLiteralExpr element = (IntegerLiteralExpr) array.getValues().get(0);
        assertThat(StockSourceWidth.measure(element)).isEqualTo(1);
        array.addOrphanComment(new LineComment());
        assertThat(StockSourceWidth.measure(element)).isEqualTo(StockSourceWidth.UNSUPPORTED);

        SimpleName root = new SimpleName("value");
        root.setData(Node.LINE_SEPARATOR_KEY, LineSeparator.CR);
        assertThat(StockSourceWidth.measure(root)).isEqualTo(StockSourceWidth.UNSUPPORTED);
    }

    @Test
    void leaves_to_the_stock_printer_what_the_stock_printer_prints_on_several_lines() {
        JavaParser parser = new JavaParser(
                new ParserConfiguration().setLanguageLevel(JavaParserLanguageLevels.fromRelease(25)));
        for (String expression : List.of("(a, b) -> { return a; }", "\"\"\"\n    text\n    \"\"\"")) {
            Expression node = parser.parseExpression(expression).getResult().orElseThrow();
            assertThat(StockSourceWidth.measure(node)).isEqualTo(StockSourceWidth.UNSUPPORTED);
            assertThat(WidthMeasurer.sourceWidth(node)).isEqualTo(stockWidth(node));
        }
    }
}
