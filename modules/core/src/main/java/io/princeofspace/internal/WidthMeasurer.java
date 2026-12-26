package io.princeofspace.internal;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.expr.ArrayAccessExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.CastExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.InstanceOfExpr;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.MethodReferenceExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.TextBlockLiteralExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.printer.DefaultPrettyPrinter;
import com.github.javaparser.printer.DefaultPrettyPrinterVisitor;
import com.github.javaparser.printer.Printer;
import com.github.javaparser.printer.configuration.DefaultPrinterConfiguration;
import io.princeofspace.model.FormatterConfig;

/**
 * Computes the width a node takes in source, by adding up the widths of its parts instead of printing the
 * whole node. A part's text comes from JavaParser's stock printer, without its search for sibling comments
 * where there are none to find.
 */
final class WidthMeasurer {
    private static final int SINGLE_PARAMETER_COUNT = 1;
    private static final int TERNARY_SEPARATOR_WIDTH = 3; // " ? " / " : "

    /**
     * Prints the text {@link Node#toString()} prints, comments included: JavaParser's default configuration and
     * stock visitor. The one difference is that the visitor looks for free-standing comments only where there are
     * some. To find those in front of a child, the stock visitor copies and sorts the parent's whole child list,
     * so measuring every element of a list of n elements sorts that list n times. Free-standing comments are the
     * only comments among a node's children, so without them the search prints nothing. One printer serves every
     * caller, because {@link DefaultPrettyPrinter#print} builds a fresh visitor per call and changes no option.
     */
    private static final Printer WIDTH_PRINTER = new DefaultPrettyPrinter(
            configuration -> new DefaultPrettyPrinterVisitor(configuration) {
                @Override
                protected void printOrphanCommentsBeforeThisChildNode(Node node) {
                    if (node.getParentNode().map(parent -> !parent.getOrphanComments().isEmpty()).orElse(false)) {
                        super.printOrphanCommentsBeforeThisChildNode(node);
                    }
                }

                @Override
                protected void printOrphanCommentsEnding(Node node) {
                    if (!node.getOrphanComments().isEmpty()) {
                        super.printOrphanCommentsEnding(node);
                    }
                }
            },
            new DefaultPrinterConfiguration());

    private WidthMeasurer() {}

    static int flatWidth(Node node, FormatterConfig fmt) {
        if (node instanceof Expression expression) {
            return expressionWidth(expression, fmt) + InlineBlockComments.width(node);
        }
        return sourceWidth(node) + InlineBlockComments.width(node);
    }

    /**
     * The width {@code node} takes in source: the length of the text {@link Node#toString()} prints for it, plus
     * the characters that escaping the string literals inside it adds.
     *
     * <p>Asking the tree for that text is costly for each child of a wide node, so {@link #WIDTH_PRINTER}
     * prints it. A node carrying the line-separator key goes to the tree, because {@code toString()} prints it
     * with that line separator.
     *
     * <p>The two agree only while no other printer is installed on the node's compilation unit, because
     * {@code toString()} would print with that one instead; {@code InternalArchitectureTest} keeps this formatter
     * from installing one.
     */
    static int sourceWidth(Node node) {
        String text = node.containsData(Node.LINE_SEPARATOR_KEY) ? node.toString() : WIDTH_PRINTER.print(node);
        return text.length() + StringLiteralFormatter.sourceEscapeExpansion(node);
    }

    /** Flat width of a comma-separated argument list for method-call wrap decisions (block lambdas: header only). */
    static int argumentsFlatWidthForMethodCalls(NodeList<? extends Expression> args, FormatterConfig fmt) {
        int w = 0;
        boolean first = true;
        for (Expression a : args) {
            if (!first) {
                w += 2;
            }
            first = false;
            if (a instanceof LambdaExpr lambda && lambda.getBody() instanceof BlockStmt) {
                w += blockLambdaHeaderWidthForCallFlatEstimate(lambda);
            } else {
                w += flatWidth(a, fmt);
            }
        }
        return w;
    }

    static int objectCreationScopeSuffixWidth(ObjectCreationExpr creation) {
        int width = ".new ".length();
        if (creation.getTypeArguments().isPresent()) {
            width += 2 + commaSeparatedTypeWidth(creation.getTypeArguments().get()) + 1;
        }
        width += sourceWidth(creation.getType());
        return width + (creation.getArguments().isEmpty() ? 2 : 1);
    }

    /**
     * Header-only width for {@code (params) -> { }} lambdas in argument-list flat-width estimates (not the full
     * {@link #lambdaHeaderWidth} body measurement).
     */
    private static int blockLambdaHeaderWidthForCallFlatEstimate(LambdaExpr lambda) {
        int paramsWidth;
        if (lambda.isEnclosingParameters()) {
            paramsWidth = 2 + commaSeparatedParameterWidth(lambda.getParameters());
        } else if (lambda.getParameters().size() == SINGLE_PARAMETER_COUNT) {
            paramsWidth = sourceWidth(lambda.getParameter(0));
        } else {
            paramsWidth = 2 + commaSeparatedParameterWidth(lambda.getParameters());
        }
        return paramsWidth + " -> { }".length();
    }

    private static int expressionWidth(Expression expression, FormatterConfig fmt) {
        if (expression instanceof LambdaExpr lambda) {
            return lambdaHeaderWidth(lambda, fmt);
        }
        if (expression instanceof MethodCallExpr call) {
            return methodCallWidth(call, fmt);
        }
        if (expression instanceof BinaryExpr binaryExpr) {
            return expressionWidth(binaryExpr.getLeft(), fmt)
                    + 1
                    + binaryExpr.getOperator().asString().length()
                    + 1
                    + expressionWidth(binaryExpr.getRight(), fmt);
        }
        if (expression instanceof ConditionalExpr conditionalExpr) {
            return expressionWidth(conditionalExpr.getCondition(), fmt)
                    + TERNARY_SEPARATOR_WIDTH
                    + expressionWidth(conditionalExpr.getThenExpr(), fmt)
                    + TERNARY_SEPARATOR_WIDTH
                    + expressionWidth(conditionalExpr.getElseExpr(), fmt);
        }
        if (expression instanceof StringLiteralExpr stringLiteralExpr) {
            return sourceWidth(stringLiteralExpr);
        }
        if (expression instanceof TextBlockLiteralExpr textBlockLiteralExpr) {
            return sourceWidth(textBlockLiteralExpr);
        }
        if (expression instanceof EnclosedExpr enclosedExpr) {
            return 2 + expressionWidth(enclosedExpr.getInner(), fmt);
        }
        if (expression instanceof FieldAccessExpr fieldAccessExpr) {
            return expressionWidth(fieldAccessExpr.getScope(), fmt)
                    + 1
                    + fieldAccessExpr.getNameAsString().length();
        }
        if (expression instanceof ArrayAccessExpr arrayAccessExpr) {
            return expressionWidth(arrayAccessExpr.getName(), fmt)
                    + 1
                    + expressionWidth(arrayAccessExpr.getIndex(), fmt)
                    + 1;
        }
        if (expression instanceof CastExpr castExpr) {
            return 2 + sourceWidth(castExpr.getType()) + 2 + expressionWidth(castExpr.getExpression(), fmt);
        }
        if (expression instanceof InstanceOfExpr instanceOfExpr) {
            return expressionWidth(instanceOfExpr.getExpression(), fmt)
                    + " instanceof ".length()
                    + sourceWidth(instanceOfExpr.getType());
        }
        if (expression instanceof ObjectCreationExpr objectCreationExpr) {
            int width = 0;
            if (objectCreationExpr.getScope().isPresent()) {
                width += expressionWidth(objectCreationExpr.getScope().get(), fmt) + 1;
            }
            width += "new ".length();
            if (objectCreationExpr.getTypeArguments().isPresent()) {
                width += 2 + commaSeparatedTypeWidth(objectCreationExpr.getTypeArguments().get()) + 1;
            }
            width += sourceWidth(objectCreationExpr.getType());
            width += 2 + commaSeparatedWidth(objectCreationExpr.getArguments(), fmt);
            if (objectCreationExpr.getAnonymousClassBody().isPresent()) {
                width += " { }".length();
            }
            return width;
        }
        if (expression instanceof MethodReferenceExpr methodReferenceExpr) {
            return expressionWidth(methodReferenceExpr.getScope(), fmt)
                    + 2
                    + methodReferenceExpr.getTypeArguments()
                            .map(typeArgs -> 2 + commaSeparatedTypeWidth(typeArgs))
                            .orElse(0)
                    + methodReferenceExpr.getIdentifier().length();
        }
        return sourceWidth(expression);
    }

    private static int methodCallWidth(MethodCallExpr methodCallExpr, FormatterConfig fmt) {
        int width = methodCallExpr.getScope().map(scope -> expressionWidth(scope, fmt) + 1).orElse(0);
        width += methodCallExpr.getNameAsString().length();
        width += methodCallExpr.getTypeArguments()
                .map(typeArgs -> 2 + commaSeparatedTypeWidth(typeArgs))
                .orElse(0);
        width += 2 + commaSeparatedWidth(methodCallExpr.getArguments(), fmt);
        return width;
    }

    private static int commaSeparatedWidth(NodeList<? extends Expression> expressions, FormatterConfig fmt) {
        int width = 0;
        boolean first = true;
        for (Expression expression : expressions) {
            if (!first) {
                width += 2;
            }
            first = false;
            width += expressionWidth(expression, fmt);
        }
        return width;
    }

    private static int commaSeparatedTypeWidth(NodeList<com.github.javaparser.ast.type.Type> types) {
        int width = 0;
        boolean first = true;
        for (com.github.javaparser.ast.type.Type type : types) {
            if (!first) {
                width += 2;
            }
            first = false;
            width += sourceWidth(type);
        }
        return width;
    }

    private static int lambdaHeaderWidth(LambdaExpr lambdaExpr, FormatterConfig fmt) {
        int parametersWidth;
        if (!lambdaExpr.isEnclosingParameters()
                && lambdaExpr.getParameters().size() == SINGLE_PARAMETER_COUNT) {
            // Parentheses optional for exactly one inferred-type parameter (JLS).
            parametersWidth = sourceWidth(lambdaExpr.getParameter(0));
        } else {
            // Including implicit parens for zero params `()`, multi-parameter lambdas, or malformed AST.
            parametersWidth = 2 + commaSeparatedParameterWidth(lambdaExpr.getParameters());
        }

        if (lambdaExpr.getBody().isBlockStmt()) {
            return parametersWidth + " -> { }".length();
        }
        if (lambdaExpr.getBody().isExpressionStmt()) {
            return parametersWidth
                    + " -> ".length()
                    + expressionWidth(lambdaExpr.getBody().asExpressionStmt().getExpression(), fmt);
        }
        return parametersWidth + " -> ".length() + sourceWidth(lambdaExpr.getBody());
    }

    static int commaSeparatedParameterWidth(NodeList<com.github.javaparser.ast.body.Parameter> parameters) {
        int width = 0;
        boolean first = true;
        for (com.github.javaparser.ast.body.Parameter parameter : parameters) {
            if (!first) {
                width += 2;
            }
            first = false;
            width += sourceWidth(parameter);
        }
        return width;
    }
}
