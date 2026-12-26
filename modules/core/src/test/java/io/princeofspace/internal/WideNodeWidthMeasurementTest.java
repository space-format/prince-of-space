package io.princeofspace.internal;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.printer.DefaultPrettyPrinter;
import com.github.javaparser.printer.Printer;
import com.github.javaparser.utils.LineSeparator;
import io.princeofspace.ChildReadCountingArray;
import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Width measurement of a wide array node. JavaParser's stock printer sorts the whole element list of a node
 * before printing any child, so measuring each element with it makes a pass quadratic in the number of
 * elements. These cases pin the output, and that measuring an element neither asks the tree's own printer nor
 * reads the list the element stands in.
 */
class WideNodeWidthMeasurementTest {

    private static final String CASES = "/io/princeofspace/internal/width/";
    private static final int PINNED_LINE_LENGTH = 80;
    private static final List<String> INPUTS = List.of("Lookup", "Roles", "Rows");
    private static final Map<String, Class<? extends Node>> ELEMENT_KIND =
            Map.of("Lookup", IntegerLiteralExpr.class, "Roles", StringLiteralExpr.class, "Rows", IntegerLiteralExpr.class);
    private static final ParserConfiguration PARSER_CONFIGURATION = new ParserConfiguration()
            .setLanguageLevel(
                    JavaParserLanguageLevels.toLanguageLevel(FormatterConfig.builder().build().javaLanguageLevel()));

    static Stream<Arguments> pinnedOutputs() {
        return Stream.of(WrapStyle.values())
                .flatMap(style -> INPUTS.stream().map(input -> Arguments.of(input, style)));
    }

    @ParameterizedTest(name = "{0} array, {1}")
    @MethodSource("pinnedOutputs")
    void formats_a_wide_array_to_its_pinned_output_and_leaves_it_there(String input, WrapStyle style) {
        Formatter formatter = new Formatter(config(style));
        String source = read(input + "Input.java");
        String expected = read(input + "Output-" + style + ".java");

        String output = formatter.format(source);

        assertThat(output).isEqualTo(expected);
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest(name = "{0} array, {1}")
    @MethodSource("pinnedOutputs")
    void never_asks_the_tree_for_its_stock_text_of_an_array_element(String input, WrapStyle style) {
        FormatterConfig config = config(style);
        String source = read(input + "Input.java");
        String settled = read(input + "Output-" + style + ".java");
        List<String> asked = new ArrayList<>();

        // One pass over the source as written, then one over the output the formatter settles on.
        assertThat(new PrettyPrinter(config).print(parse(source, recordingInto(asked))))
                .isEqualTo(new PrettyPrinter(config).print(parse(source, null)));
        assertThat(new PrettyPrinter(config).print(parse(settled, recordingInto(asked))))
                .isEqualTo(settled);

        assertThat(asked).doesNotContain(ELEMENT_KIND.get(input).getSimpleName());
    }

    @Test
    void asks_the_tree_for_the_same_few_nodes_whatever_the_array_width() {
        List<String> fortyElements = treePrinterUse(40);

        assertThat(treePrinterUse(400)).isEqualTo(fortyElements);
        assertThat(fortyElements).doesNotContain(IntegerLiteralExpr.class.getSimpleName());
    }

    @Test
    void measures_an_initializer_once_when_deciding_whether_it_breaks_after_the_equals_sign() {
        // Only a node carrying a line separator leaves its width to the tree's printer, which records the request.
        StringBuilder source = new StringBuilder(
                "class Lookup {\n    private static final int[] OFFSETS = {\n        1, 2, 3, // small\n        ");
        for (int element = 4; element <= 40; element++) {
            source.append(element).append(", ");
        }
        source.setLength(source.length() - 2);
        source.append("\n    };\n}\n");
        List<String> asked = new ArrayList<>();
        CompilationUnit unit = parse(source.toString(), recordingInto(asked));
        unit.findFirst(ArrayInitializerExpr.class)
                .orElseThrow()
                .setData(Node.LINE_SEPARATOR_KEY, LineSeparator.LF);

        new PrettyPrinter(config(WrapStyle.BALANCED)).print(unit);

        assertThat(Collections.frequency(asked, ArrayInitializerExpr.class.getSimpleName()))
                .isEqualTo(1);
    }

    /** The stock printer reads a parent's list of children to sort it before it prints any one of them. */
    @Test
    void measures_the_elements_of_a_commented_list_without_reading_its_list_of_children() {
        IntegerLiteralExpr commented = new IntegerLiteralExpr("1");
        commented.setLineComment(" first");
        ChildReadCountingArray array =
                new ChildReadCountingArray(new NodeList<>(commented, new IntegerLiteralExpr("2")));
        int readsBefore = array.reads();

        array.getValues().forEach(WidthMeasurer::sourceWidth);

        assertThat(array.reads() - readsBefore).as("reads of the list of children").isZero();
    }

    /** Kinds of node the tree's printer was asked for while one pass formatted an {@code int[]} of literals. */
    private static List<String> treePrinterUse(int elements) {
        StringBuilder source = new StringBuilder("class Lookup {\n    private static final int[] OFFSETS = {");
        for (int element = 1; element <= elements; element++) {
            source.append(element).append(", ");
        }
        source.setLength(source.length() - 2);
        source.append("};\n}\n");
        List<String> asked = new ArrayList<>();
        new PrettyPrinter(config(WrapStyle.WIDE)).print(parse(source.toString(), recordingInto(asked)));
        return asked;
    }

    /** A stand-in for the stock printer of a tree: records each node it is asked for, then prints it as that printer would. */
    private static Printer recordingInto(List<String> asked) {
        return node -> {
            asked.add(node.getClass().getSimpleName());
            return new DefaultPrettyPrinter().print(node);
        };
    }

    private static FormatterConfig config(WrapStyle style) {
        return FormatterConfig.builder()
                .wrapStyle(style)
                .lineLength(PINNED_LINE_LENGTH)
                .closingParenOnNewLine(false)
                .build();
    }

    private static CompilationUnit parse(String source, Printer stockPrinter) {
        CompilationUnit unit = new JavaParser(PARSER_CONFIGURATION)
                .parse(source)
                .getResult()
                .orElseThrow();
        if (stockPrinter != null) {
            unit.printer(stockPrinter);
        }
        CommentUtils.indexSourceCommentStarts(unit);
        return unit;
    }

    private static String read(String name) {
        try (InputStream in = WideNodeWidthMeasurementTest.class.getResourceAsStream(CASES + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
