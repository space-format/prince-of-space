package io.princeofspace;

import com.github.javaparser.StaticJavaParser;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** Phase 5: comments survive formatting and formatting is idempotent when comments are present. */
class CommentPreservationTest {

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void nestedReceiverCommentsStayAtTheirOwnCallBoundaries(WrapStyle style) {
        String input = """
                class T {
                    Object field = Outer // outer
                        .of(Inner /* detail */ // inner
                            // before inner dot
                            .builder().build())
                        .finish();
                    Object f() {
                        return wrap(holder.value // field receiver
                            .first(Other // argument receiver
                                .make())
                            .last());
                    }
                }
                """;
        String expected = """
                class T {
                    Object field = Outer // outer
                        .of(Inner /* detail */ // inner
                            // before inner dot
                            .builder()
                            .build())
                        .finish();

                    Object f() {
                        return wrap(holder.value // field receiver
                            .first(Other // argument receiver
                                .make())
                            .last());
                    }
                }
                """;
        FormatterConfig config = FormatterConfig.builder().wrapStyle(style).build();
        assertThat(new Formatter(config, true).format(input)).isEqualTo(expected);
        Formatter formatter = new Formatter(config);
        assertThat(formatter.format(input)).isEqualTo(expected);
        assertThat(formatter.format(expected)).isEqualTo(expected);
        assertThatCode(() -> StaticJavaParser.parse(expected)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void receiverTrailingCommentsStayOnTheirOriginalLines(WrapStyle style) {
        String input = """
                class T {
                    void f() {
                        final Person person = Person //
                            .builder().firstName("John").lastName("Doe").driverLicense(DriverLicense //
                            .builder().id("id").build())
                            .build();
                        Object x = this // explanation
                            .foo();
                        Object y = obj.field // label
                            // standalone
                            .first().last();
                        Object z = super // superclass
                            .foo();
                        Object a = value /* detail */ // explanation
                            .foo();
                        Object b = value
                            // standalone only
                            .foo();
                    }
                }
                """;
        String expected = """
                class T {
                    void f() {
                        final Person person = Person //
                            .builder()
                            .firstName("John")
                            .lastName("Doe")
                            .driverLicense(DriverLicense //
                                .builder()
                                .id("id")
                                .build())
                            .build();
                        Object x = this // explanation
                            .foo();
                        Object y = obj.field // label
                            // standalone
                            .first()
                            .last();
                        Object z = super // superclass
                            .foo();
                        Object a = value /* detail */ // explanation
                            .foo();
                        Object b = value
                            // standalone only
                            .foo();
                    }
                }
                """;
        FormatterConfig config = FormatterConfig.builder().wrapStyle(style).build();
        String singlePass = new Formatter(config, true).format(input);
        assertThat(singlePass).isEqualTo(expected);
        Formatter formatter = new Formatter(config);
        assertThat(formatter.format(input)).isEqualTo(expected);
        assertThat(formatter.format(expected)).isEqualTo(expected);
        assertThatCode(() -> StaticJavaParser.parse(expected)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void inlineBlockCommentsInEmptyCalls_stayInsideParentheses(WrapStyle style) {
        FormatterConfig config = FormatterConfig.builder().wrapStyle(style).build();
        String input = """
                class T {
                    void m() {
                        f(/* c */);
                        receiver.first(/* first */).second(/* second */ /* last */);
                        g(
                            /* separate */
                        );
                        h(
                            // line comment
                        );
                    }
                }
                """;

        String singlePass = new Formatter(config, true).format(input);
        assertThat(singlePass).contains("f(/* c */)", ".first(/* first */)", ".second(/* second */ /* last */)");
        assertThat(singlePass).containsPattern("g\\(\\R\\h*/\\* separate \\*/\\R\\h*\\)");
        assertThat(singlePass).containsPattern("h\\(\\R\\h*// line comment\\R\\h*\\)");
        Formatter formatter = new Formatter(config);
        String output = formatter.format(input);
        assertThat(output).isEqualTo(singlePass);
        assertThat(formatter.format(output)).isEqualTo(output);
        assertThatCode(() -> StaticJavaParser.parse(output)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void trailingSoleArgumentComment_staysInsideChainedCall(WrapStyle style) {
        FormatterConfig config = FormatterConfig.builder().lineLength(120).wrapStyle(style).build();
        String call = ".transform(";
        for (String comment : new String[] {"// closing marker", "/* closing marker */"}) {
            String input = """
                    class T {
                        Object m() {
                            return receiver
                                .transform(value COMMENT
                                )
                                .finish();
                        }
                    }
                    """.replace("COMMENT", comment);

            String singlePass = new Formatter(config, true).format(input);
            assertThat(singlePass).containsOnlyOnce(comment);
            assertThat(singlePass.indexOf(comment)).isGreaterThan(singlePass.indexOf(call));
            assertThat(singlePass.indexOf(comment)).isLessThan(singlePass.indexOf(')', singlePass.indexOf(call)));

            Formatter formatter = new Formatter(config);
            String output = formatter.format(input);
            assertThat(output).containsOnlyOnce(comment);
            assertThat(output.indexOf(comment)).isGreaterThan(output.indexOf(call));
            assertThat(output.indexOf(comment)).isLessThan(output.indexOf(')', output.indexOf(call)));
            assertThatCode(() -> StaticJavaParser.parse(output)).doesNotThrowAnyException();
            assertThat(formatter.format(output)).isEqualTo(output);
        }
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void nestedEmptyArrayCommentsWithTabs_preserveFollowingMemberIndent(WrapStyle style) {
        FormatterConfig config = FormatterConfig.builder()
                .indentStyle(IndentStyle.TABS)
                .indentSize(1)
                .wrapStyle(style)
                .javaLanguageLevel(JavaLanguageLevel.of(25))
                .build();
        String input = """
                class T {
                    int[][] values = {{
                        // Empty row.
                        /* No elements. */
                    }};
                    int following = 1;
                    void after() {
                        int local = 2;
                    }
                }
                """;

        String output = new Formatter(config, true).format(input);

        assertThat(output).containsOnlyOnce("// Empty row.");
        assertThat(output).containsOnlyOnce("/* No elements. */");
        assertThat(output).contains("\n\tint following = 1;");
        assertThat(output).contains("\n\tvoid after() {\n\t\tint local = 2;\n\t}");
        String openingLine = output.lines().filter(line -> line.contains("int[][] values =")).findFirst().orElseThrow();
        String closingLine = output.lines().filter(line -> line.stripLeading().startsWith("}")).findFirst().orElseThrow();
        assertThat(closingLine.replace("\t", "    ").indexOf('}'))
                .isEqualTo(openingLine.replace("\t", "    ").lastIndexOf('{'));
        Formatter formatter = new Formatter(config);
        String stable = formatter.format(input);
        assertThat(stable).containsOnlyOnce("// Empty row.").containsOnlyOnce("/* No elements. */");
        assertThat(stable).contains("\n\tint following = 1;");
        assertThat(formatter.format(stable)).isEqualTo(stable);
    }

    @TableTest("""
            Wrap style               | Indent style
            {WIDE, NARROW, BALANCED} | SPACES
            {WIDE, NARROW, BALANCED} | TABS
            """)
    void distinctCallAndArgumentComments_areBothPreservedAndAligned(WrapStyle style, IndentStyle indentStyle) {
        FormatterConfig config = FormatterConfig.builder()
                .lineLength(120)
                .wrapStyle(style)
                .indentStyle(indentStyle)
                .build();
        Formatter formatter = new Formatter(config);
        for (String[] comments : new String[][] {{"// CALL", "// ARG"}, {"/* CALL */", "/* ARG */"}}) {
            String input = """
                    class T {
                        Object m() {
                            return receiver
                                CALL_COMMENT
                                .first(
                                    ARG_COMMENT
                                    value)
                                .second();
                        }
                    }
                    """.replace("CALL_COMMENT", comments[0]).replace("ARG_COMMENT", comments[1]);

            String singlePass = new Formatter(config, true).format(input);
            String commentLine = singlePass.lines().filter(line -> line.contains(comments[1])).findFirst().orElseThrow();
            String argumentLine = singlePass.lines().filter(line -> line.stripLeading().startsWith("value)")).findFirst().orElseThrow();
            assertThat(argumentLine.substring(0, argumentLine.indexOf("value)")))
                    .isEqualTo(commentLine.substring(0, commentLine.indexOf(comments[1])));

            String output = formatter.format(input);

            assertThat(output).containsOnlyOnce(comments[0]).containsOnlyOnce(comments[1]);
            assertThat(output.indexOf(comments[0])).isLessThan(output.indexOf(".first("));
            assertThat(output.indexOf(comments[1])).isGreaterThan(output.indexOf(".first("));
            assertThatCode(() -> StaticJavaParser.parse(output)).doesNotThrowAnyException();
            assertThat(formatter.format(output)).isEqualTo(output);
        }
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void emptyCommentsBetweenManyArguments_arePreservedAndConverge(WrapStyle style) {
        String input = """
                class T {
                    void m() {
                        receiver.call(//
                                Alpha.class,//
                                Bravo.class,//
                                Charlie.class,//
                                Delta.class,//
                                Echo.class,//
                                Foxtrot.class,//
                                Golf.class,//
                                Hotel.class,//
                                India.class,//
                                Juliet.class,//
                                Kilo.class,//
                                Lima.class,//
                                Mike.class,//
                                November.class//
                        );
                    }
                }
                """;
        Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(120).wrapStyle(style).build());

        String output = formatter.format(input);

        assertThat(StaticJavaParser.parse(output).getAllContainedComments()).hasSize(15);
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void commentsBeforeLaterShortArguments_stayInsideCall(WrapStyle style) {
        Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(120).wrapStyle(style).build());
        for (String comment : new String[] {"//", "// second argument"}) {
            String input = "class T {void m(){receiver.call(1,\n" + comment + "\n2);}}";

            String output = formatter.format(input);

            assertThat(StaticJavaParser.parse(output).getAllContainedComments()).hasSize(1);
            assertThat(output.indexOf(comment)).isGreaterThan(output.indexOf("call("));
            assertThat(output.indexOf(comment)).isLessThan(output.indexOf("2"));
            assertThat(formatter.format(output)).isEqualTo(output);
        }
    }

    private static final Formatter DEFAULT = new Formatter(FormatterConfig.defaults());
    private static final FormatterConfig JAVA_25_CONFIG =
            FormatterConfig.builder()
                    .indentSize(2)
                    .lineLength(100)
                    .javaLanguageLevel(JavaLanguageLevel.of(25))
                    .build();
    private static final Formatter JAVA_25 = new Formatter(JAVA_25_CONFIG);

    @ParameterizedTest
    @ValueSource(strings = {"first", "\\" + "uuuu0041"})
    void javadocsStayWithTheirFields(String firstValue) {
        String input =
                """
                class T {
                    /**
                     * First field.
                     *        h
                     *       /|\\
                     *      / | \\
                     *     /  |  \\
                     *    d   e   g
                     *   /|\\      |
                     *  / | \\     |
                     * a  b  c    f
                     */
                    String first = "FIRST_VALUE";

                    /** Second field. */
                    String second = "second";

                    /** Third field. */
                    String third = "third";
                }
                """.replace("FIRST_VALUE", firstValue);

        String output = DEFAULT.format(input);

        var type = StaticJavaParser.parse(output).getType(0);
        assertThat(type.getFieldByName("second").orElseThrow().getJavadocComment().orElseThrow().getContent())
                .contains("Second field.");
        assertThat(type.getFieldByName("third").orElseThrow().getJavadocComment().orElseThrow().getContent())
                .contains("Third field.");
        assertThat(DEFAULT.format(output)).isEqualTo(output);
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void consecutiveLineCommentsBetweenChainCalls_preservedInOrder(WrapStyle style) {
        Formatter formatter = new Formatter(FormatterConfig.builder()
                .wrapStyle(style)
                .javaLanguageLevel(JavaLanguageLevel.of(25))
                .build());
        String input = """
                class Repro {
                    Object configure(Builder b) {
                        return b
                                .first()
                                // Comment A, line one of two, explaining why the second call
                                // comes next: line two of two.
                                .second()
                                // Single-line comment B.
                                .third();
                    }
                }
                """;
        String expected = """
                class Repro {
                    Object configure(Builder b) {
                        return b
                            .first()
                            // Comment A, line one of two, explaining why the second call
                            // comes next: line two of two.
                            .second()
                            // Single-line comment B.
                            .third();
                    }
                }
                """;

        String out = formatter.format(input);

        assertThat(out).isEqualTo(expected);
        assertThatCode(() -> StaticJavaParser.parse(out)).doesNotThrowAnyException();
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void threeLineCommentGroupsBetweenChainCalls_preservedOnce(WrapStyle style) {
        Formatter formatter = new Formatter(FormatterConfig.builder().wrapStyle(style).build());
        String input = """
                class T {
                    Object configure(Builder b) {
                        return b.first()
                            // A1
                            // A2
                            // A3
                            .second()
                            // B1
                            // B2
                            // B3
                            .third();
                    }
                }
                """;

        String out = formatter.format(input);

        assertThat(out).contains(".first()\n            // A1\n            // A2\n            // A3\n            .second()");
        assertThat(out).contains(".second()\n            // B1\n            // B2\n            // B3\n            .third()");
        assertThat(out).containsOnlyOnce("// A1").containsOnlyOnce("// A2").containsOnlyOnce("// A3")
                .containsOnlyOnce("// B1").containsOnlyOnce("// B2").containsOnlyOnce("// B3");
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    /**
     * Issue #185: comment-heavy files look comments up by source position. A lookup that missed a
     * comment, or took it from a node that no longer owned it, shows up here as a lost or doubled
     * comment.
     */
    @Test
    void manyCallsWithCommentsInEveryArgumentGap_formatWithEveryCommentUnchanged() {
        String inputCalls = """
                    foo(a, /* a# */ b);
                    foo(/* b# */ a, b /* c# */);
                    foo(a /* d# */, b);
                    foo(a, // e#
                        b);
                    foo(/* f# */);
                """;
        String expectedCalls = """
                        foo(a, /* a# */ b);
                        foo(/* b# */ a, b /* c# */);
                        foo(a /* d# */, b);
                        foo(a, // e#
                                b);
                        foo(/* f# */);
                """;
        StringBuilder input = new StringBuilder("class A {\n  void m() {\n");
        StringBuilder expected = new StringBuilder("class A {\n    void m() {\n");
        for (int i = 0; i < 40; i++) {
            input.append(inputCalls.replace("#", Integer.toString(i)));
            expected.append(expectedCalls.replace("#", Integer.toString(i)));
        }
        input.append("  }\n}\n");
        expected.append("    }\n}\n");

        String out = DEFAULT.format(input.toString());

        assertThat(out).isEqualTo(expected.toString());
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void lineComment_beforeStatement_preserved() {
        String input =
                """
                class T {
                    void m() {
                        // explain
                        int x = 1;
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("// explain");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void blockComment_preserved() {
        String input =
                """
                class T {
                    void m() {
                        /*
                         * note
                         */
                        int x = 1;
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("/*");
        assertThat(out).contains("note");
        assertThat(out).contains("*/");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void javadocOnMethod_preserved() {
        String input =
                """
                class T {
                    /** Does work. */
                    void m() {}
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("/**");
        assertThat(out).contains("Does work.");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void endOfLineComment_preserved() {
        String input =
                """
                class T {
                    void m() {
                        int x = 1; // trailing
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("// trailing");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void trailingCommentOnWrappedBinaryExpression_preservedOnceAndConverges() {
        Formatter formatter =
                new Formatter(
                        FormatterConfig.builder()
                                .indentSize(2)
                                .lineLength(100)
                                .javaLanguageLevel(JavaLanguageLevel.of(25))
                                .build());
        String comment = "// +1 to account for \"no value\" (omitted tag)";
        String input =
                """
                class Reproducer {
                  void update(int[] tagIdxMultipliers, int[][] tagValues, int i) {
                    tagIdxMultipliers[i] =
                        tagIdxMultipliers[i - 1]
                            * (tagValues[i - 1].length + 1); // +1 to account for "no value" (omitted tag)
                  }
                }
                """;
        String expected =
                """
                class Reproducer {
                  void update(int[] tagIdxMultipliers, int[][] tagValues, int i) {
                    // +1 to account for "no value" (omitted tag)
                    tagIdxMultipliers[i] = tagIdxMultipliers[i - 1] * (tagValues[i - 1].length + 1);
                  }
                }
                """;

        String out = formatter.format(input);

        assertThat(out).isEqualTo(expected).containsOnlyOnce(comment);
        assertThatCode(() -> StaticJavaParser.parse(out)).doesNotThrowAnyException();
        assertThat(formatter.format(out)).isEqualTo(out);
    }

    @Test
    void commentBetweenStatements_preserved() {
        String input =
                """
                class T {
                    void a() {
                        int x = 1;
                        // between
                        int y = 2;
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("// between");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void consecutiveLineCommentsBeforeField_remainAdjacent_noBlankLineBetween() {
        String input =
                """
                class T {
                    // header 1
                    // header 2
                    int x;
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("// header 1\n    // header 2");
        assertThat(out).doesNotContain("// header 1\n\n    // header 2");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void typeUseNullable_nextToType_preserved() {
        String input =
                """
                class T {
                    @org.jspecify.annotations.Nullable String s() {
                        return null;
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("@org.jspecify.annotations.Nullable");
        assertThat(out).contains("String s()");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void blockCommentBetweenArrayInitializerElements_staysInlineBeforeItsValue() {
        String input =
                """
                class T {
                    static final String[] X = {"alpha", /* sep */ "beta", "gamma"};
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("{\"alpha\", /* sep */ \"beta\", \"gamma\"}");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void lineCommentBetweenArrayInitializerElements_preservedOnNewLine() {
        String input =
                """
                class T {
                    static final String[] X = {
                        "alpha",
                        // separator
                        "beta",
                        "gamma"
                    };
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("// separator");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void leadingBlockCommentInArrayInitializer_preservesInternalBlankLines() {
        String input =
                """
                class T {
                    static final String[] ITEMS = {
                        /*
                         * first paragraph
                         *
                         * second paragraph
                         */
                        "alpha",
                        "beta"
                    };
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("first paragraph");
        assertThat(out).contains("second paragraph");
        // Internal blank line in the leading block comment must survive as a bare ` *` separator line.
        assertThat(out).containsPattern("\\* first paragraph\\R\\s*\\*\\R\\s*\\* second paragraph");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void ifWithCommentBetweenConditionAndStatement_isIdempotent() {
        String input =
                """
                class T {
                    void m(boolean x) {
                        if (x) /* guard */ return;
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(out).contains("/* guard */");
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void lambdaBlock_blankLineBetweenStatements_idempotentLikeMethodBody() {
        String input =
                """
                class T {
                    void m() {
                        java.lang.Runnable r =
                                () -> {
                                    int a = 1;

                                    int b = 2;
                                };
                    }
                }
                """;
        String out = DEFAULT.format(input);
        assertThat(DEFAULT.format(out)).isEqualTo(out);
    }

    @Test
    void spotlessFenceAroundPrimitiveArray_preservesClosingMarkerBeforeBrace() {
        String input =
                """
                class T {
                  static final byte[] RANGES = {
                    // spotless:off
                    0, 0, 0, 1,
                    (byte) 0xFF, (byte) 0xFF,
                    // spotless:on
                  };
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out).containsPattern("// spotless:on\\R\\s*}");
    }

    @Test
    void spotlessFenceInsideAnnotationArray_preservesClosingMarkerBeforeBrace() {
        String input =
                """
                import org.junit.jupiter.params.provider.CsvSource;

                class T {
                  @CsvSource(
                      value = {
                        // spotless:off
                        "appId | token | remote-config-id",
                        // spotless:on
                      },
                      delimiterString = "|")
                  void test() {}
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out.indexOf("// spotless:on")).isLessThan(out.indexOf("},"));
        assertThat(out.indexOf("},")).isLessThan(out.indexOf("delimiterString"));
    }

    @Test
    void spotlessFenceInsideMethodArguments_preservesClosingMarkerBeforeParen() {
        String input =
                """
                class T {
                  Object arguments(Object... values) { return values; }

                  java.util.stream.Stream<Object> cases() {
                    return java.util.stream.Stream.of(
                        arguments(
                            // spotless:off
                            "alpha",
                            "bravo"
                            // spotless:on
                            ));
                  }
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out).containsPattern("// spotless:on\\R\\s*\\)\\)");
        assertThat(out).doesNotContainPattern("// spotless:on\\R\\s*\\R\\s*\\)");
    }

    @Test
    void spotlessFenceAfterTrailingExpressionLambda_preservesClosingMarkerOnce() {
        String input =
                """
                class T {
                  void consume(String value, java.util.function.IntUnaryOperator operator) {}

                  void test() {
                    // spotless:off
                    consume("a deliberately long argument that forces the trailing lambda call to wrap", x -> x + 1 // spotless:on
                    );
                  }
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out)
                .contains(
                        "a deliberately long argument that forces the trailing lambda call to wrap\", x -> x\n");
        assertClosingMarkerBeforeParen(out);
    }

    @Test
    void spotlessFenceAfterShortTrailingExpressionLambda_preservesClosingMarkerOnce() {
        String input =
                """
                class T {
                  void consume(String value, java.util.function.IntUnaryOperator operator) {}

                  void test() {
                    // spotless:off
                    consume("short", x -> x + 1 // spotless:on
                    );
                  }
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out).contains("consume(\"short\", x -> x + 1\n");
        assertClosingMarkerBeforeParen(out);
    }

    @Test
    void spotlessFenceInsideHoistedMethodChainArguments_preservesClosingMarker() {
        String input =
                """
                class T {
                  Chain source() { return null; }

                  Object test() {
                    // spotless:off
                    return source()
                        .transform("a deliberately long first argument", //
                            "a deliberately long second argument"
                            // spotless:on
                            )
                        .finish();
                  }

                  interface Chain {
                    Chain transform(String first, String second);
                    Object finish();
                  }
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertClosingMarkerBeforeParen(out);
        assertThat(out.lines().filter(line -> line.strip().equals("//")).count()).isOne();
    }

    @Test
    void spotlessFenceAfterTrailingLambdaInHoistedMethodChain_preservesClosingMarker() {
        String input =
                """
                class T {
                  Chain source() { return null; }

                  Object test() {
                    // spotless:off
                    return source().transform("a deliberately long first argument that forces the method chain to wrap", //
                        x -> x + 1 // spotless:on
                        ).finish();
                  }

                  interface Chain {
                    Chain transform(String s, java.util.function.IntUnaryOperator f);
                    Object finish();
                  }
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertClosingMarkerBeforeParen(out);
        assertThat(out.lines().filter(line -> line.strip().equals("//")).count()).isOne();
    }

    @Test
    void spotlessFenceInsideEmptyArray_preservesMarkersBeforeBrace() {
        String input =
                """
                class T {
                  int[] values = {
                    // spotless:off
                    // spotless:on
                  };
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out)
                .contains(
                        """
                          int[] values = {
                              // spotless:off
                              // spotless:on
                          };
                        """);
    }

    @Test
    void spotlessFenceInsideNestedEmptyArray_usesNestedElementIndent() {
        String input =
                """
                class T {
                  int[][] values = {
                    {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19},
                    {
                      // spotless:off
                      // spotless:on
                    }
                  };
                }
                """;

        String out = formatAndAssertFenceFixedPoint(input);

        assertThat(out)
                .contains(
                        """
                              {
                                  // spotless:off
                                  // spotless:on
                              }
                        """);
    }

    @Test
    void emptyArrayWithoutComments_remainsInline() {
        String input = "class T { int[] values = {}; }";

        String out = JAVA_25.format(input);

        assertThat(out).contains("int[] values = {};");
        StaticJavaParser.parse(out);
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, each source comment is emitted once. A parser that attaches this
    // shape's comment to several nodes makes the printer repeat it (the shape is from the JDK's Proxy).
    @Test
    void lineCommentBetweenParameters_isPrintedOnce() {
        String input = """
                class T {
                    private static Object newProxyInstance(Class<?> caller, // null if no SecurityManager
                            Constructor<?> cons, InvocationHandler h) {
                        return cons;
                    }
                }
                """;
        String expected = """
                class T {
                  private static Object newProxyInstance(
                      // null if no SecurityManager
                      Class<?> caller,
                      Constructor<?> cons,
                      InvocationHandler h
                  ) {
                    return cons;
                  }
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        assertThat(firstPass).containsOnlyOnce("// null if no SecurityManager");
        assertThat(out).isEqualTo(expected);
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, no source comment is dropped. A record pattern component holds this one.
    @Test
    void lineCommentBetweenRecordPatternComponents_isKept() {
        String input = """
                class T {
                    String name(Object o) {
                        return switch (o) {
                            case Point(var x, // metres east
                                    var y) -> "point";
                            default -> "other";
                        };
                    }
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        assertThat(firstPass).containsOnlyOnce("// metres east");
        assertThat(out).containsOnlyOnce("// metres east");
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, no source comment is dropped. An array creation level holds this one.
    @Test
    void lineCommentAfterArrayCreationLevel_isKept() {
        String input = """
                class T {
                    int[] values = new int[] // before the initializer
                            {1, 2, 3};
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        assertThat(firstPass).containsOnlyOnce("// before the initializer");
        assertThat(out).containsOnlyOnce("// before the initializer");
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, no source comment is dropped. An array type argument holds this one.
    @Test
    void lineCommentAfterArrayTypeArgument_isKept() {
        String input = """
                class T<K, V> extends Inner<K, V[] // the values
                        > {
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        assertThat(firstPass).containsOnlyOnce("// the values");
        assertThat(out).containsOnlyOnce("// the values");
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, the converged placement of a parameter or record component comment.
    @Test
    void parameterComment_movesBeforeTheReturnTypeWhenTheListFitsOneLine() {
        String input = """
                class T {
                    private static Object create(Object a, // why
                            Object b) {
                        return b;
                    }
                }
                """;
        String expected = """
                class T {
                  private static // why
                  Object create(Object a, Object b) {
                    return b;
                  }
                }
                """;

        String out = JAVA_25.format(input);

        assertThat(out).isEqualTo(expected);
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, the converged placement of a parameter or record component comment.
    @Test
    void recordComponentComment_movesAfterTheRecordKeywordWhenTheListFitsOneLine() {
        String input = """
                class T {
                    record R(int a, // why
                            int b) {
                    }
                }
                """;
        String expected = """
                class T {
                  record // why
                  R(int a, int b) {}
                }
                """;

        String out = JAVA_25.format(input);

        assertThat(out).isEqualTo(expected);
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10 with TDR-039, a multi-variable for header keeps its type beside a comment.
    @Test
    void commentAfterFirstForVariable_keepsTheDeclaredType() {
        String input = """
                class T {
                    void m() {
                        for (int i // first
                                = 0, j = 1; i < j; i++) {
                        }
                    }
                }
                """;

        String out = JAVA_25.format(input);

        assertThat(out).containsPattern("for \\(int // first\\R\\s*i = 0, j = 1;");
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, two comments that JavaParser leaves near one node both stay, in place.
    @Test
    void blockCommentBeforeTypeAndLineCommentAfterIt_areBothKept() {
        String input = """
                class T {
                    Object a = new /*@Nullable*/ String[] // by index
                            {"a", null};
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        assertThat(firstPass).containsOnlyOnce("/*@Nullable*/").containsOnlyOnce("// by index");
        assertThat(out).containsOnlyOnce("/*@Nullable*/").containsOnlyOnce("// by index");
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, a comment after the semicolon stays after it beside an earlier one.
    @Test
    void commentsOnAComponentAndAfterTheSemicolon_keepTheirSidesOfIt() {
        String input = """
                class T {
                    void m(Object o) {
                        int[][] g = new int[rows] // first level
                                [cols]; // grid
                        boolean b = o instanceof Point(var x, // metres east
                                var y); // point
                    }
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        for (String formatted : new String[] {firstPass, out}) {
            assertThat(formatted)
                    .containsOnlyOnce("// first level")
                    .containsOnlyOnce("// metres east")
                    .containsPattern("\\[cols\\]; // grid")
                    .containsPattern("var y\\s*\\); // point");
        }
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, source order. An array type argument holds the second comment.
    @Test
    void commentsAroundAGenericArrayTypeArgument_keepSourceOrder() {
        String input = """
                class T {
                    java.util // package
                        .List<String[] // element
                        > f() { return null; }
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        for (String formatted : new String[] {firstPass, out}) {
            assertThat(formatted)
                    .containsOnlyOnce("// package")
                    .containsOnlyOnce("// element")
                    .containsSubsequence("// package", "// element");
        }
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, source order. A record pattern component holds the second comment.
    @Test
    void commentsOnTwoRecordPatternComponents_keepSourceOrder() {
        String input = """
                class T {
                    boolean f(Object o) {
                        return o instanceof Point(var // first
                            x, var y // second
                        );
                    }
                }
                """;

        String firstPass = new Formatter(JAVA_25_CONFIG, true).format(input);
        String out = JAVA_25.format(input);

        for (String formatted : new String[] {firstPass, out}) {
            assertThat(formatted)
                    .containsOnlyOnce("// first")
                    .containsOnlyOnce("// second")
                    .containsSubsequence("// first", "// second");
        }
        assertThat(JAVA_25.format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, a line comment stays with the record pattern component it was written beside,
    // and Rules 3 and 8, the list indents and closes like any other wrapped list.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void commentsOnLaterRecordPatternComponents_stayAboveThem(WrapStyle style) {
        String input = """
                class T {
                    boolean f(Object o) {
                        return o instanceof Segment(Point(var x,
                            var y, // vertical
                            var z // depth
                        ), var label);
                    }
                }
                """;

        assertPatternLayout(style, true, input, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Segment(Point(
                                var x,
                                // vertical
                                var y,
                                // depth
                                var z
                        ), var label);
                    }
                }
                """);
        assertPatternLayout(style, false, input, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Segment(Point(
                                var x,
                                // vertical
                                var y,
                                // depth
                                var z), var label);
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, a line comment stays with the case pattern it was written beside, and Rule 3,
    // the patterns of one label line up.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void commentsOnCasePatterns_stayAboveThem(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    String f(Object o) {
                        return switch (o) {
                            case Integer _, Long _, // wide
                                Short _ -> "number";
                            case Point(_, _), // flat
                                Line(_, // from
                                    _) -> "shape";
                            default -> "other";
                        };
                    }
                }
                """, """
                class T {
                    String f(Object o) {
                        return switch (o) {
                            case
                                    Integer _,
                                    // wide
                                    Long _,
                                    Short _ -> "number";
                            case
                                    // flat
                                    Point(_, _),
                                    Line(
                                            // from
                                            _,
                                            _
                                    ) -> "shape";
                            default -> "other";
                        };
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, a comment on an unnamed pattern `_` stays with it, not with its neighbour.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void commentsOnUnnamedPatterns_stayAboveThem(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(_, // key
                            // ignored
                            // for old readers
                            _, int count, _ // checksum
                        );
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(
                                // key
                                _,
                                // ignored
                                // for old readers
                                _,
                                int count,
                                // checksum
                                _
                        );
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, a comment inside a later component stays with that component, not an earlier one.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void commentsInsideLaterRecordPatternComponents_stayWithThem(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Route(var start, Point( // the end
                            var x, var y), Label(var text // shown on the map
                            ), int // in metres
                            length, final // above the sea
                            int height, List< // in visiting order
                            String> // without the start
                            stops);
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Route(
                                var start,
                                // the end
                                Point(var x, var y),
                                Label(
                                        // shown on the map
                                        var text
                                ),
                                // in metres
                                int length,
                                // above the sea
                                final int height,
                                // in visiting order
                                // without the start
                                List<String> stops
                        );
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, no comment is lost: every comment above a component stays there, in source order.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void severalCommentsAboveARecordPatternComponent_allStayAboveIt(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Point(var x,
                            // height above the ground
                            // in metres
                            var y,
                            // never negative
                            /* checked by the constructor */
                            var z);
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Point(
                                var x,
                                // height above the ground
                                // in metres
                                var y,
                                // never negative
                                /* checked by the constructor */
                                var z
                        );
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, a line comment does not cross the block comment before it in a pattern's type,
    // and the list still prints one pattern per line.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void lineCommentAfterABlockCommentInAPatternType_keepsTheirOrder(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(var id, java /* package */ .util.List< // element
                            String> names);
                    }

                    String g(Object o) {
                        return switch (o) {
                            case Integer _, java /* package */ .util.List< // element
                                ?> _ -> "number or list";
                            default -> "other";
                        };
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(
                                var id,
                                java /* package */.util.List<// element
                                String> names
                        );
                    }

                    String g(Object o) {
                        return switch (o) {
                            case
                                    Integer _,
                                    java /* package */.util.List<// element
                                    ?> _ -> "number or list";
                            default -> "other";
                        };
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, a line comment written after a pattern stays above that pattern, whatever block
    // comments the pattern holds, and the list it is in prints one pattern per line.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void lineCommentAfterAPatternHoldingABlockComment_staysAboveThatPattern(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(Point(var x, /* north */ var y), // start
                            var label);
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(
                                // start
                                Point(var x, /* north */
                                var y),
                                var label
                        );
                    }
                }
                """);
    }

    // Intent: as above, for a block comment in the type of a nested component.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void lineCommentAfterAPatternHoldingABlockCommentInAType_staysAboveThatPattern(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(Point(int /* metres */ x, var y), // start
                            var label);
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(
                                // start
                                Point(int /* metres */ x, var y),
                                var label
                        );
                    }
                }
                """);
    }

    // Intent: as above, for a block comment after the pattern that ends on a later line, as reported in the review of
    // pull request 243.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void lineCommentAfterAMultiLineBlockComment_staysAboveThePatternBeforeBoth(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(var x /* metres
                            */, // east
                            var y);
                    }
                }
                """, """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(
                                /* metres
                            */
                                // east
                                var x,
                                var y
                        );
                    }
                }
                """);
    }

    // Intent: as above, for a case pattern.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void lineCommentAfterACasePatternHoldingABlockComment_staysAboveThatPattern(WrapStyle style) {
        assertPatternLayout(style, true, """
                class T {
                    String f(Object o) {
                        return switch (o) {
                            case Point(var x, /* north */ var y) // origin
                                -> "point";
                            default -> "other";
                        };
                    }
                }
                """, """
                class T {
                    String f(Object o) {
                        return switch (o) {
                            case
                                    // origin
                                    Point(var x, /* north */
                                    var y) -> "point";
                            default -> "other";
                        };
                    }
                }
                """);
    }

    // Intent: canonical Rule 10, each comment prints once.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void commentsOnBothSidesOfAPatternName_printOnce(WrapStyle style) {
        String input = """
                class T {
                    boolean f(Object o) {
                        return o instanceof Row(java.util.List< // element
                            String> /* sorted */ names // unique
                            , _);
                    }
                }
                """;
        FormatterConfig config =
                FormatterConfig.builder().wrapStyle(style).javaLanguageLevel(JavaLanguageLevel.of(25)).build();

        String out = new Formatter(config).format(input);

        for (String formatted : new String[] {new Formatter(config, true).format(input), out}) {
            assertThat(formatted)
                    .containsOnlyOnce("// element")
                    .containsOnlyOnce("/* sorted */")
                    .containsOnlyOnce("// unique");
        }
        assertThat(new Formatter(config).format(out)).isEqualTo(out);
    }

    // Intent: canonical Rule 10, only a line comment puts a pattern list on separate lines. A block comment stays
    // between its neighbours, on the line of the pattern before it.
    @ParameterizedTest
    @EnumSource(WrapStyle.class)
    void blockCommentAlone_doesNotSeparateAPatternList(WrapStyle style) {
        String input = """
                class T {
                    boolean f(Object o) {
                        return o instanceof Point(var x, /* up */ var y);
                    }

                    String g(Object o) {
                        return switch (o) {
                            case Integer _, /* wide */ Long _ -> "number";
                            default -> "other";
                        };
                    }
                }
                """;
        FormatterConfig config =
                FormatterConfig.builder().wrapStyle(style).javaLanguageLevel(JavaLanguageLevel.of(25)).build();

        String out = new Formatter(config).format(input);

        for (String formatted : new String[] {new Formatter(config, true).format(input), out}) {
            assertThat(formatted)
                    .contains("o instanceof Point(var x, /* up */")
                    .contains("case Integer _, /* wide */ Long _ ->");
        }
        assertThat(new Formatter(config).format(out)).isEqualTo(out);
    }

    /** Holds the first pass and the converged output to the same layout, comments and comment order. */
    private static void assertPatternLayout(
            WrapStyle style, boolean closingParenOnNewLine, String input, String expected) {
        FormatterConfig config = FormatterConfig.builder()
                .wrapStyle(style)
                .closingParenOnNewLine(closingParenOnNewLine)
                .javaLanguageLevel(JavaLanguageLevel.of(25))
                .build();
        String out = new Formatter(config).format(input);

        for (String formatted : new String[] {new Formatter(config, true).format(input), out}) {
            // Text blocks drop trailing spaces, so lines are compared without them.
            assertThat(formatted.lines().map(String::stripTrailing)).containsExactlyElementsOf(expected.lines().toList());
        }
        assertThat(new Formatter(config).format(out)).isEqualTo(out);
    }

    private static String formatAndAssertFenceFixedPoint(String input) {
        String out = JAVA_25.format(input);
        assertThat(out).containsOnlyOnce("// spotless:off").containsOnlyOnce("// spotless:on");
        assertThat(out.indexOf("// spotless:off")).isLessThan(out.indexOf("// spotless:on"));
        StaticJavaParser.parse(out);
        assertThat(JAVA_25.format(out)).isEqualTo(out);
        return out;
    }

    private static void assertClosingMarkerBeforeParen(String output) {
        assertThat(output).containsPattern("// spotless:on\\R\\s*\\)");
    }
}
