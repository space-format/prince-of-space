package io.princeofspace.internal;

import com.github.javaparser.ast.ArrayCreationLevel;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AnnotationExpr;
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
import com.github.javaparser.ast.nodeTypes.NodeWithTypeArguments;
import com.github.javaparser.ast.nodeTypes.NodeWithVariables;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.type.ArrayType;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.IntersectionType;
import com.github.javaparser.ast.type.PrimitiveType;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.ast.type.TypeParameter;
import com.github.javaparser.ast.type.UnionType;
import com.github.javaparser.ast.type.UnknownType;
import com.github.javaparser.ast.type.VarType;
import com.github.javaparser.ast.type.VoidType;
import com.github.javaparser.ast.type.WildcardType;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Counts the characters JavaParser's stock printer prints for a node, without printing them.
 *
 * <p>{@link WidthMeasurer} needs {@code node.toString().length()}. The stock visitor answers that by building
 * the text in a new buffer and, before each node it visits, copying and sorting the parent's child list to find
 * the comments that precede it. Measuring every element of an n-element list that way costs O(n log n) per
 * element. This counter walks the same nodes and adds the length of each token the stock visitor prints.
 *
 * <p>It answers only where it reproduces the stock text exactly. Everywhere else it reports
 * {@link #UNSUPPORTED}, and the caller asks the stock printer itself:
 *
 * <ul>
 *   <li>node kinds it does not model, and every construct whose stock text contains a line break, such as a
 *       block, a text block or an anonymous class body;
 *   <li>a node around which the stock visitor could print a comment: one with a comment of its own, one with
 *       orphan comments of its own, or one whose parent has orphan comments. JavaParser makes a comment a child
 *       of a node only through {@code addOrphanComment}, and the stock visitor prints a node's own comment, the
 *       comment children that follow it and its parent's comment children that precede it, so where none of
 *       those exist it prints none;
 *   <li>a node carrying JavaParser's line-separator key, which only the root of a parsed source has, because
 *       {@code toString()} changes the printer's end-of-line setting for it.
 * </ul>
 *
 * <p>Nothing it counts contains a line break, so indentation and the end-of-line setting cannot change the
 * total. The rest of the stock text depends on the printer's configuration, which a compilation unit keeps at
 * JavaParser's defaults unless a printer is installed on it; {@code InternalArchitectureTest} keeps the
 * formatter's own code from installing one.
 *
 * <p>One difference remains on purpose. For a node whose parent does not list it among its children, the stock
 * visitor fails with an {@link AssertionError}; this counter counts it.
 */
final class StockSourceWidth {

    /** Answer of {@link #measure} where only the stock printer can give the width. */
    static final int UNSUPPORTED = -1;

    private int width;

    private StockSourceWidth() {}

    /**
     * {@code node.toString().length()} under JavaParser's default printer configuration, plus the characters
     * that escaping the string literals inside {@code node} adds to its source text, or {@link #UNSUPPORTED}.
     */
    static int measure(Node node) {
        if (node.containsData(Node.LINE_SEPARATOR_KEY)) {
            return UNSUPPORTED;
        }
        StockSourceWidth counter = new StockSourceWidth();
        return counter.visit(node) ? counter.width : UNSUPPORTED;
    }

    // The helpers below return whether counting may go on, so that the steps of a visit chain with &&.

    private boolean visit(Node node) {
        // Hottest first: wide lists mostly hold literals and plain names.
        if (node instanceof IntegerLiteralExpr literal) {
            return prelude(node) && count(literal.getValue());
        }
        if (node instanceof StringLiteralExpr literal) {
            return prelude(node)
                    && add(2 + StringLiteralFormatter.escapeUnsafeLiteralCharacters(literal.getValue()).length());
        }
        if (node instanceof NameExpr nameExpr) {
            return prelude(node) && visit(nameExpr.getName());
        }
        if (node instanceof SimpleName name) {
            return prelude(node) && count(name.getIdentifier());
        }
        if (node instanceof LongLiteralExpr literal) {
            return prelude(node) && count(literal.getValue());
        }
        if (node instanceof DoubleLiteralExpr literal) {
            return prelude(node) && count(literal.getValue());
        }
        if (node instanceof BooleanLiteralExpr literal) {
            return prelude(node) && count(String.valueOf(literal.getValue()));
        }
        if (node instanceof NullLiteralExpr) {
            return prelude(node) && count("null");
        }
        if (node instanceof CharLiteralExpr literal) {
            return prelude(node) && add(2 + literal.getValue().length());
        }
        if (node instanceof FieldAccessExpr fieldAccess) {
            return prelude(node) && visit(fieldAccess.getScope()) && count(".") && visit(fieldAccess.getName());
        }
        if (node instanceof Name name) {
            if (!prelude(node)) {
                return false;
            }
            if (name.getQualifier().isPresent() && !(visit(name.getQualifier().get()) && count("."))) {
                return false;
            }
            return count(name.getIdentifier());
        }
        if (node instanceof MethodCallExpr call) {
            if (!prelude(node)) {
                return false;
            }
            if (call.getScope().isPresent() && !(visit(call.getScope().get()) && count("."))) {
                return false;
            }
            return printTypeArguments(call) && visit(call.getName()) && printArguments(call.getArguments());
        }
        if (node instanceof EnclosedExpr enclosed) {
            return prelude(node) && count("(") && visit(enclosed.getInner()) && count(")");
        }
        if (node instanceof UnaryExpr unary) {
            if (!prelude(node)) {
                return false;
            }
            if (unary.getOperator().isPrefix() && !count(unary.getOperator().asString())) {
                return false;
            }
            if (!visit(unary.getExpression())) {
                return false;
            }
            return !unary.getOperator().isPostfix() || count(unary.getOperator().asString());
        }
        if (node instanceof BinaryExpr binary) {
            return prelude(node)
                    && visit(binary.getLeft())
                    && spacedOperator(binary.getOperator().asString())
                    && visit(binary.getRight());
        }
        if (node instanceof AssignExpr assignment) {
            return prelude(node)
                    && visit(assignment.getTarget())
                    && spacedOperator(assignment.getOperator().asString())
                    && visit(assignment.getValue());
        }
        if (node instanceof CastExpr cast) {
            return prelude(node) && count("(") && visit(cast.getType()) && count(") ") && visit(cast.getExpression());
        }
        if (node instanceof ClassExpr classExpr) {
            return prelude(node) && visit(classExpr.getType()) && count(".class");
        }
        if (node instanceof ConditionalExpr conditional) {
            return prelude(node)
                    && visit(conditional.getCondition())
                    && count(" ? ")
                    && visit(conditional.getThenExpr())
                    && count(" : ")
                    && visit(conditional.getElseExpr());
        }
        if (node instanceof ArrayAccessExpr arrayAccess) {
            return prelude(node)
                    && visit(arrayAccess.getName())
                    && count("[")
                    && visit(arrayAccess.getIndex())
                    && count("]");
        }
        if (node instanceof ArrayInitializerExpr initializer) {
            // INDENT_PRINT_ARRAYS_OF_ANNOTATIONS would put an array of annotations on several lines; the
            // default configuration leaves it off.
            if (!prelude(node) || !count("{")) {
                return false;
            }
            if (!initializer.getValues().isEmpty() && !(count(" ") && printSeparated(initializer.getValues(), ", ") && count(" "))) {
                return false;
            }
            return count("}");
        }
        if (node instanceof ArrayCreationExpr creation) {
            if (!prelude(node) || !count("new ") || !visit(creation.getElementType())) {
                return false;
            }
            for (ArrayCreationLevel level : creation.getLevels()) {
                if (!visit(level)) {
                    return false;
                }
            }
            return creation.getInitializer().isEmpty() || (count(" ") && visit(creation.getInitializer().get()));
        }
        if (node instanceof ArrayCreationLevel level) {
            return printAnnotations(level.getAnnotations(), true)
                    && count("[")
                    && (level.getDimension().isEmpty() || visit(level.getDimension().get()))
                    && count("]");
        }
        if (node instanceof ObjectCreationExpr creation) {
            if (!prelude(node)) {
                return false;
            }
            if (creation.getScope().isPresent() && !(visit(creation.getScope().get()) && count("."))) {
                return false;
            }
            if (!count("new ") || !printTypeArguments(creation)) {
                return false;
            }
            if (creation.getTypeArguments().map(arguments -> !arguments.isEmpty()).orElse(false) && !count(" ")) {
                return false;
            }
            if (!visit(creation.getType()) || !printArguments(creation.getArguments())) {
                return false;
            }
            // An anonymous class body always spans lines.
            return creation.getAnonymousClassBody().isEmpty();
        }
        if (node instanceof LambdaExpr lambda) {
            if (!prelude(node)) {
                return false;
            }
            boolean parenthesized = lambda.isEnclosingParameters();
            if (parenthesized && !count("(")) {
                return false;
            }
            if (!printSeparated(lambda.getParameters(), ", ")) {
                return false;
            }
            if (parenthesized && !count(")")) {
                return false;
            }
            if (!count(" -> ")) {
                return false;
            }
            // A block body spans lines. An expression body prints the bare expression, without the statement.
            if (!(lambda.getBody() instanceof ExpressionStmt statement)) {
                return false;
            }
            return visit(statement.getExpression());
        }
        if (node instanceof MethodReferenceExpr reference) {
            return prelude(node)
                    && (reference.getScope() == null || visit(reference.getScope()))
                    && count("::")
                    && printTypeArguments(reference)
                    && (reference.getIdentifier() == null || count(reference.getIdentifier()));
        }
        if (node instanceof TypeExpr typeExpr) {
            return prelude(node) && (typeExpr.getType() == null || visit(typeExpr.getType()));
        }
        if (node instanceof InstanceOfExpr instanceOf) {
            if (!prelude(node) || !visit(instanceOf.getExpression()) || !count(" instanceof ")) {
                return false;
            }
            return instanceOf.getPattern().isPresent()
                    ? visit(instanceOf.getPattern().get())
                    : visit(instanceOf.getType());
        }
        if (node instanceof TypePatternExpr pattern) {
            return printModifiers(pattern.getModifiers())
                    && visit(pattern.getType())
                    && count(" ")
                    && visit(pattern.getName());
        }
        if (node instanceof RecordPatternExpr pattern) {
            return prelude(node) && visit(pattern.getType()) && printArguments(pattern.getPatternList());
        }
        if (node instanceof MatchAllPatternExpr) {
            return prelude(node) && count(MatchAllPatternExpr.UNNAMED_PLACEHOLDER);
        }
        if (node instanceof ThisExpr thisExpr) {
            return prelude(node) && qualifiedThisOrSuper(thisExpr.getTypeName(), "this");
        }
        if (node instanceof SuperExpr superExpr) {
            return prelude(node) && qualifiedThisOrSuper(superExpr.getTypeName(), "super");
        }
        if (node instanceof VariableDeclarationExpr declaration) {
            if (!prelude(node)) {
                return false;
            }
            boolean localStatement =
                    declaration.getParentNode().map(ExpressionStmt.class::isInstance).orElse(false);
            if (localStatement) {
                // Stock ends each annotation of a local declaration with a line break.
                if (!declaration.getAnnotations().isEmpty()) {
                    return false;
                }
            } else if (!printAnnotations(declaration.getAnnotations(), false)) {
                return false;
            }
            if (!printModifiers(declaration.getModifiers())) {
                return false;
            }
            if (!declaration.getVariables().isEmpty()) {
                Optional<Type> commonType = declaration.getMaximumCommonType();
                if (commonType.isPresent() && !visit(commonType.get())) {
                    return false;
                }
            }
            return count(" ") && printSeparated(declaration.getVariables(), ", ");
        }
        if (node instanceof VariableDeclarator declarator) {
            return prelude(node)
                    && visit(declarator.getName())
                    && printExtraArrayLevels(declarator)
                    && (declarator.getInitializer().isEmpty()
                            || (count(" = ") && visit(declarator.getInitializer().get())));
        }
        if (node instanceof Parameter parameter) {
            if (!prelude(node)
                    || !printAnnotations(parameter.getAnnotations(), false)
                    || !printModifiers(parameter.getModifiers())
                    || !visit(parameter.getType())) {
                return false;
            }
            if (parameter.isVarArgs()
                    && !(printAnnotations(parameter.getVarArgsAnnotations(), false) && count("..."))) {
                return false;
            }
            return (parameter.getType().isUnknownType() || count(" ")) && visit(parameter.getName());
        }
        if (node instanceof MarkerAnnotationExpr annotation) {
            return prelude(node) && count("@") && visit(annotation.getName());
        }
        if (node instanceof SingleMemberAnnotationExpr annotation) {
            return prelude(node)
                    && count("@")
                    && visit(annotation.getName())
                    && count("(")
                    && visit(annotation.getMemberValue())
                    && count(")");
        }
        if (node instanceof NormalAnnotationExpr annotation) {
            return prelude(node)
                    && count("@")
                    && visit(annotation.getName())
                    && count("(")
                    && printSeparated(annotation.getPairs(), ", ")
                    && count(")");
        }
        if (node instanceof MemberValuePair pair) {
            return prelude(node) && visit(pair.getName()) && count(" = ") && visit(pair.getValue());
        }
        if (node instanceof ClassOrInterfaceType type) {
            if (!prelude(node)) {
                return false;
            }
            if (type.getScope().isPresent() && !(visit(type.getScope().get()) && count("."))) {
                return false;
            }
            if (!printAnnotations(type.getAnnotations(), false) || !visit(type.getName())) {
                return false;
            }
            return type.isUsingDiamondOperator() ? count("<>") : printTypeArguments(type);
        }
        if (node instanceof PrimitiveType type) {
            return prelude(node) && printAnnotations(type.getAnnotations(), true) && count(type.getType().asString());
        }
        if (node instanceof ArrayType type) {
            return printArrayBrackets(type);
        }
        if (node instanceof VoidType type) {
            return prelude(node) && printAnnotations(type.getAnnotations(), false) && count("void");
        }
        if (node instanceof VarType type) {
            return prelude(node) && printAnnotations(type.getAnnotations(), false) && count("var");
        }
        if (node instanceof WildcardType type) {
            if (!prelude(node) || !printAnnotations(type.getAnnotations(), false) || !count("?")) {
                return false;
            }
            if (type.getExtendedType().isPresent()
                    && !(count(" extends ") && visit(type.getExtendedType().get()))) {
                return false;
            }
            return type.getSuperType().isEmpty() || (count(" super ") && visit(type.getSuperType().get()));
        }
        if (node instanceof IntersectionType type) {
            return prelude(node)
                    && printAnnotations(type.getAnnotations(), false)
                    && printSeparated(type.getElements(), " & ");
        }
        if (node instanceof UnionType type) {
            return prelude(node) && printAnnotations(type.getAnnotations(), true) && printSeparated(type.getElements(), " | ");
        }
        if (node instanceof TypeParameter type) {
            if (!prelude(node)
                    || !printAnnotations(type.getAnnotations(), false)
                    || !visit(type.getName())) {
                return false;
            }
            return type.getTypeBound().isEmpty() || (count(" extends ") && printSeparated(type.getTypeBound(), " & "));
        }
        if (node instanceof UnknownType) {
            return true;
        }
        if (node instanceof ExpressionStmt statement) {
            return prelude(node) && visit(statement.getExpression()) && count(";");
        }
        return false;
    }

    /**
     * Whether the stock visitor prints no comment for {@code node}: it prints a node's own comment, the orphan
     * comments of its parent that precede it and its own trailing orphan comments. A node's comment children
     * are exactly its orphan comments, because JavaParser adds a comment to a node's children only through
     * {@code addOrphanComment}.
     */
    private boolean prelude(Node node) {
        if (node.getComment().isPresent() || !node.getOrphanComments().isEmpty()) {
            return false;
        }
        Optional<Node> parent = node.getParentNode();
        return parent.isEmpty() || parent.get().getOrphanComments().isEmpty();
    }

    private boolean printArrayBrackets(ArrayType arrayType) {
        Type componentType = arrayType.getComponentType();
        // Stock prints the element type first and then one "[]" per level; the level order cannot change a total.
        if (componentType instanceof ArrayType nested) {
            if (!printArrayBrackets(nested)) {
                return false;
            }
        } else if (!visit(componentType)) {
            return false;
        }
        return printAnnotations(arrayType.getAnnotations(), true) && count("[]");
    }

    /**
     * The C-style {@code []} levels that the declaration's shared type leaves to this declarator. Stock looks
     * the shared type up for every declarator, but a lone variable's shared type is its own type, which leaves
     * it none.
     */
    private boolean printExtraArrayLevels(VariableDeclarator declarator) {
        Type type = declarator.getType();
        if (type.getArrayLevel() == 0) {
            return true;
        }
        Optional<Type> sharedType = declarator
                .findAncestor(NodeWithVariables.class)
                .map(ancestor -> (NodeWithVariables<?>) ancestor)
                .filter(ancestor -> ancestor.getVariables().size() > 1)
                .flatMap(NodeWithVariables::getMaximumCommonType);
        if (sharedType.isEmpty()) {
            return true;
        }
        @Nullable ArrayType arrayType = null;
        for (int level = sharedType.get().getArrayLevel(); level < type.getArrayLevel(); level++) {
            if (arrayType == null) {
                arrayType = (ArrayType) type;
            } else {
                arrayType = (ArrayType) arrayType.getComponentType();
            }
            if (!(printAnnotations(arrayType.getAnnotations(), true) && count("[]"))) {
                return false;
            }
        }
        return true;
    }

    private boolean qualifiedThisOrSuper(Optional<Name> typeName, String keyword) {
        if (typeName.isPresent() && !(visit(typeName.get()) && count("."))) {
            return false;
        }
        return count(keyword);
    }

    private boolean spacedOperator(String operator) {
        // JavaParser's default configuration switches SPACE_AROUND_OPERATORS on.
        return count(" ") && count(operator) && count(" ");
    }

    private boolean printArguments(NodeList<? extends Expression> arguments) {
        // COLUMN_ALIGN_PARAMETERS would put the arguments of a call with several on separate lines; the
        // default configuration leaves it off.
        if (!count("(")) {
            return false;
        }
        if (!arguments.isEmpty() && !printSeparated(arguments, ", ")) {
            return false;
        }
        return count(")");
    }

    private boolean printTypeArguments(NodeWithTypeArguments<?> node) {
        Optional<NodeList<Type>> typeArguments = node.getTypeArguments();
        if (typeArguments.isEmpty() || typeArguments.get().isEmpty()) {
            return true;
        }
        return count("<") && printSeparated(typeArguments.get(), ", ") && count(">");
    }

    private boolean printAnnotations(NodeList<AnnotationExpr> annotations, boolean prefixWithASpace) {
        if (annotations.isEmpty()) {
            return true;
        }
        if (prefixWithASpace && !count(" ")) {
            return false;
        }
        for (AnnotationExpr annotation : annotations) {
            if (!(visit(annotation) && count(" "))) {
                return false;
            }
        }
        return true;
    }

    private boolean printModifiers(NodeList<Modifier> modifiers) {
        if (modifiers.isEmpty()) {
            return true;
        }
        for (int i = 0; i < modifiers.size(); i++) {
            if (i > 0 && !count(" ")) {
                return false;
            }
            if (!count(modifiers.get(i).getKeyword().asString())) {
                return false;
            }
        }
        return count(" ");
    }

    private boolean printSeparated(NodeList<? extends Node> nodes, String separator) {
        boolean first = true;
        for (Node node : nodes) {
            if (!first && !count(separator)) {
                return false;
            }
            first = false;
            if (!visit(node)) {
                return false;
            }
        }
        return true;
    }

    private boolean count(String token) {
        width += token.length();
        return true;
    }

    private boolean add(int characters) {
        width += characters;
        return true;
    }
}
