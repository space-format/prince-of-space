package io.princeofspace.internal;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.AnnotationDeclaration;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.ReceiverParameter;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import io.princeofspace.model.FormatterConfig;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import static com.github.javaparser.utils.Utils.isNullOrEmpty;

/**
 * Formats type and member declarations (constructors, methods, records, classes/interfaces, enums,
 * annotation types) with the same layout rules as {@link PrincePrettyPrinterVisitor}, using shared context and
 * clause/argument helpers.
 */
@SuppressWarnings({"UnrecognisedJavadocTag", "VoidUsed"})
final class DeclarationFormatter {
    private static final int JAVA8_RELEASE = 8;

    private final LayoutContext ctx;
    private final FormatterConfig fmt;
    private final ArgumentListFormatter argumentListFormatter;
    private final TypeClauseFormatter typeClauseFormatter;

    DeclarationFormatter(
            LayoutContext ctx,
            FormatterConfig fmt,
            ArgumentListFormatter argumentListFormatter,
            TypeClauseFormatter typeClauseFormatter) {
        this.ctx = ctx;
        this.fmt = fmt;
        this.argumentListFormatter = argumentListFormatter;
        this.typeClauseFormatter = typeClauseFormatter;
    }

    /**
     * Orphan comments that appear before the first member (or enum constant) belong inside the type
     * body. Leaving them for {@link LayoutContext#printOrphanCommentsEnding} places them before the
     * closing brace, which re-parses differently when the source had a {@code // comment} after the brace on the
     * opening line.
     */
    void drainOrphanCommentsBeforeFirstBodyElement(
            Node typeDecl,
            NodeList<BodyDeclaration<?>> members,
            @Nullable NodeList<EnumConstantDeclaration> enumEntriesOrNull,
            Void arg) {
        if (typeDecl.getOrphanComments().isEmpty()) {
            return;
        }
        int firstLine = Integer.MAX_VALUE;
        for (BodyDeclaration<?> m : members) {
            firstLine = Math.min(firstLine, m.getRange().map(r -> r.begin.line).orElse(Integer.MAX_VALUE));
        }
        if (enumEntriesOrNull != null) {
            for (EnumConstantDeclaration e : enumEntriesOrNull) {
                firstLine =
                        Math.min(
                                firstLine,
                                e.getRange().map(r -> r.begin.line).orElse(Integer.MAX_VALUE));
            }
        }
        boolean firstIsField = !members.isEmpty() && members.get(0) instanceof FieldDeclaration;
        // An enum without constants prints ';' before its first field, so comments below it must wait for that field.
        boolean semicolonFirst = firstIsField && enumEntriesOrNull != null && enumEntriesOrNull.isEmpty();
        List<Comment> move = new ArrayList<>();
        for (Comment c : new ArrayList<>(typeDecl.getOrphanComments())) {
            if (c.getRange().isEmpty() || (semicolonFirst && CommentUtils.followsSemicolon(c))) {
                continue;
            }
            if (c.getRange().get().begin.line < firstLine) {
                move.add(c);
            }
        }
        move.sort(
                Comparator.comparingInt((Comment c) -> c.getRange().orElseThrow().begin.line)
                        .thenComparingInt(c -> c.getRange().orElseThrow().begin.column));
        for (int i = 0; i < move.size(); i++) {
            Comment c = move.get(i);
            c.remove();
            ctx.printComment(Optional.of(c), arg);
            // R9: a comment above a field keeps the source blank line below it.
            if (firstIsField && enumEntriesOrNull == null && CommentUtils.hasSourceBlankLineBetween(
                    c, i + 1 < move.size() ? move.get(i + 1) : members.get(0))) {
                ctx.println();
            }
        }
    }

    /** Variant when the type body has only {@link BodyDeclaration}s (no enum constants). */
    void drainOrphanCommentsBeforeFirstBodyElement(Node typeDecl, NodeList<BodyDeclaration<?>> members, Void arg) {
        drainOrphanCommentsBeforeFirstBodyElement(typeDecl, members, null, arg);
    }

    /**
     * Prints formal parameters and closing {@code )} for constructors, methods, and records: optional
     * receiver, wrapped parameter list when needed, optional newline before the closer, then {@code )}.
     */
    private void printFormalParametersAndClosingParen(
            Node declaration, Optional<ReceiverParameter> receiverParameter, NodeList<Parameter> parameters, Void arg) {
        receiverParameter.ifPresent(
                rp -> {
                    ctx.accept(rp, arg);
                    if (!isNullOrEmpty(parameters)) {
                        ctx.print(", ");
                    }
                });
        boolean paramsWrapped = !isNullOrEmpty(parameters) && argumentListFormatter.paramsNeedWrap(parameters);
        try (LayoutContext.SilentCloseable ignored = ctx.wrappedDelimitedListScope(paramsWrapped)) {
            argumentListFormatter.printParametersList(parameters, arg);
        }
        if (fmt.closingParenOnNewLine() && paramsWrapped) {
            ctx.println();
        }
        ctx.printBeforeClosingParenComments(declaration);
        ctx.print(")");
    }

    /** Prints a constructor declaration including receiver, parameters, {@code throws}, and body. */
    void formatConstructor(ConstructorDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        ctx.printMemberAnnotations(n.getAnnotations(), arg);
        ctx.printModifiers(n.getModifiers());
        argumentListFormatter.printTypeParameters(n.getTypeParameters(), arg);
        if (n.isGeneric()) {
            ctx.print(" ");
        }
        ctx.accept(n.getName(), arg);
        ctx.print("(");
        printFormalParametersAndClosingParen(n, n.getReceiverParameter(), n.getParameters(), arg);
        typeClauseFormatter.printThrowsClause(n.getThrownExceptions(), arg);
        ctx.print(" ");
        ctx.accept(n.getBody(), arg);
    }

    /**
     * Prints a method declaration, splitting declaration vs inline return-type annotations and
     * handling abstract vs compact empty bodies.
     */
    void formatMethod(MethodDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        List<AnnotationExpr> inlineReturnAnnotations = new ArrayList<>();
        // Select each annotation once without changing its AST parent through a temporary NodeList.
        for (AnnotationExpr annotation : n.getAnnotations()) {
            if (CommentUtils.isInlineMethodAnnotation(n, annotation)) {
                inlineReturnAnnotations.add(annotation);
            } else {
                ctx.printMemberAnnotations(List.of(annotation), arg);
            }
        }
        ctx.printModifiers(n.getModifiers());
        argumentListFormatter.printTypeParameters(n.getTypeParameters(), arg);
        if (!isNullOrEmpty(n.getTypeParameters())) {
            ctx.print(" ");
        }
        for (AnnotationExpr annotation : inlineReturnAnnotations) {
            ctx.accept(annotation, arg);
            if (ctx.column() == 0) {
                ctx.printCont();
            } else {
                ctx.print(" ");
            }
        }
        ctx.accept(n.getType(), arg);
        ctx.print(" ");
        ctx.accept(n.getName(), arg);
        ctx.print("(");
        printFormalParametersAndClosingParen(n, n.getReceiverParameter(), n.getParameters(), arg);
        typeClauseFormatter.printThrowsClause(n.getThrownExceptions(), arg);
        if (!n.getBody().isPresent()) {
            ctx.print(";");
        } else {
            BlockStmt body = n.getBody().get();
            // At language level 8, keep the traditional expanded empty block (`{` newline `}`) so
            // output matches long-standing goldens and Java 8 showcase expectations; 9+ uses compact `{}`.
            boolean modernCompactEmptyMethod =
                    fmt.javaLanguageLevel().level() != JAVA8_RELEASE
                            && body.getStatements().isEmpty()
                            && body.getComment().isEmpty()
                            && body.getOrphanComments().isEmpty();
            if (modernCompactEmptyMethod) {
                ctx.print(" {}");
                ctx.printClosingBraceComments(body);
            } else {
                ctx.print(" ");
                ctx.accept(body, arg);
            }
        }
    }

    /** Prints a {@code record} declaration with components, optional {@code implements}, and body. */
    void formatRecord(RecordDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        ctx.printMemberAnnotations(n.getAnnotations(), arg);
        ctx.printModifiers(n.getModifiers());
        ctx.print("record ");
        ctx.accept(n.getName(), arg);
        argumentListFormatter.printTypeParameters(n.getTypeParameters(), arg);
        ctx.print("(");
        printFormalParametersAndClosingParen(n, Optional.empty(), n.getParameters(), arg);
        boolean typeClauseWrapped = false;
        if (!n.getImplementedTypes().isEmpty()) {
            typeClauseWrapped = typeClauseFormatter.printImplementsClause(n.getImplementedTypes(), arg);
        }
        if (isNullOrEmpty(n.getMembers())) {
            if (typeClauseWrapped && fmt.closingParenOnNewLine()) {
                ctx.println();
                ctx.print("{}");
            } else {
                ctx.print(" {}");
            }
            return;
        }
        if (typeClauseWrapped && fmt.closingParenOnNewLine()) {
            ctx.println();
            ctx.print("{");
        } else {
            ctx.print(" {");
        }
        ctx.println();
        ctx.indent();
        drainOrphanCommentsBeforeFirstBodyElement(n, n.getMembers(), arg);
        if (!isNullOrEmpty(n.getMembers())) {
            ctx.printMembers(n.getMembers(), arg);
        }
        ctx.printOrphanCommentsEnding(n);
        ctx.unindent();
        ctx.print("}");
    }

    /**
     * Prints a class or interface declaration, including type clauses, permits, compact vs full bodies,
     * and misplaced header comments.
     */
    void formatClassOrInterface(ClassOrInterfaceDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        if (!n.isCompact()) {
            ctx.printMemberAnnotations(n.getAnnotations(), arg);
            ctx.printModifiers(n.getModifiers());
            if (n.isInterface()) {
                ctx.print("interface ");
            } else {
                ctx.print("class ");
            }
            List<Comment> misplacedOpeningLineComments =
                    !n.getExtendedTypes().isEmpty() || !n.getImplementedTypes().isEmpty()
                            ? CommentUtils.extractAndDedupeLineCommentsOnTypeNameLine(n)
                            : CommentUtils.extractLineCommentsMisplacedBeforeTypeName(n);
            ctx.accept(n.getName(), arg);
            argumentListFormatter.printTypeParameters(n.getTypeParameters(), arg);
            boolean typeClauseWrapped = false;
            if (!n.getExtendedTypes().isEmpty()) {
                typeClauseWrapped = typeClauseFormatter.printExtendsClause(n.getExtendedTypes(), arg);
            }
            if (!n.getImplementedTypes().isEmpty()) {
                typeClauseWrapped = typeClauseFormatter.printImplementsClause(n.getImplementedTypes(), arg) || typeClauseWrapped;
            }
            if (!n.getPermittedTypes().isEmpty()) {
                typeClauseWrapped =
                        typeClauseFormatter.printPermitsClause(n.getPermittedTypes(), arg) || typeClauseWrapped;
            }
            if (typeClauseWrapped && fmt.closingParenOnNewLine()) {
                ctx.println();
                ctx.print("{");
                ctx.println();
            } else {
                ctx.print(" {");
                ctx.println();
            }
            ctx.indent();
            for (Comment c : misplacedOpeningLineComments) {
                ctx.printComment(Optional.of(c), arg);
            }
            drainOrphanCommentsBeforeFirstBodyElement(n, n.getMembers(), arg);
        }
        if (!isNullOrEmpty(n.getMembers())) {
            if (n.isCompact()) {
                ctx.printCompactClassMembers(n.getMembers(), arg);
            } else {
                ctx.printMembers(n.getMembers(), arg);
            }
        }
        ctx.printOrphanCommentsEnding(n);
        if (!n.isCompact()) {
            ctx.unindent();
            ctx.print("}");
        }
    }

    /**
     * Prints an {@code enum} declaration. Enum constants are never collapsed: the body always uses a
     * multiline brace block with one constant per line ({@code wrapStyle} does not pack constants).
     */
    void formatEnum(EnumDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        ctx.printMemberAnnotations(n.getAnnotations(), arg);
        ctx.printModifiers(n.getModifiers());
        ctx.print("enum ");
        ctx.accept(n.getName(), arg);
        boolean typeClauseWrapped = false;
        if (!n.getImplementedTypes().isEmpty()) {
            typeClauseWrapped = typeClauseFormatter.printImplementsClause(n.getImplementedTypes(), arg);
        }
        boolean hasMembers = !n.getMembers().isEmpty();
        boolean hasEntries = n.getEntries().isNonEmpty();
        if (!hasMembers && !hasEntries && n.getOrphanComments().isEmpty()) {
            if (typeClauseWrapped && fmt.closingParenOnNewLine()) {
                ctx.println();
                ctx.print("{}");
            } else {
                ctx.print(" {}");
            }
            return;
        }
        if (typeClauseWrapped && fmt.closingParenOnNewLine()) {
            ctx.println();
            ctx.print("{");
        } else {
            ctx.print(" {");
        }
        ctx.println();
        ctx.indent();
        drainOrphanCommentsBeforeFirstBodyElement(n, n.getMembers(), n.getEntries(), arg);
        if (hasEntries) {
            printEnumConstants(n, arg);
        }
        @Nullable EnumConstantDeclaration last = hasEntries ? n.getEntries().get(n.getEntries().size() - 1) : null;
        List<Comment> suffix = last == null ? List.of() : CommentUtils.takeCapturedSemicolonSuffix(last);
        if (hasMembers || !suffix.isEmpty()) {
            // A comment on the ';' line keeps that line, so one after the brace prints first.
            if (last != null && !suffix.isEmpty() && CommentUtils.hasClosingBraceComments(last)) {
                ctx.printClosingBraceComments(last);
                ctx.println();
            }
            ctx.print(";");
            if (last != null) {
                ctx.printClosingBraceComments(last);
            }
            for (Comment comment : suffix) {
                ctx.printInlineComment(comment);
            }
            ctx.println();
            if (hasMembers) {
                ctx.printMembers(n.getMembers(), arg);
            }
        } else if (last != null) {
            ctx.printClosingBraceComments(last);
            ctx.println();
        }
        ctx.printOrphanCommentsEnding(n);
        ctx.unindent();
        ctx.print("}");
    }

    /** Prints an {@code @interface} declaration. JavaParser's stock visitor drops the comments that end its body. */
    void formatAnnotationDeclaration(AnnotationDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        ctx.printMemberAnnotations(n.getAnnotations(), arg);
        ctx.printModifiers(n.getModifiers());
        ctx.print("@interface ");
        ctx.accept(n.getName(), arg);
        ctx.print(" {");
        ctx.println();
        ctx.indent();
        if (!isNullOrEmpty(n.getMembers())) {
            ctx.printMembers(n.getMembers(), arg);
        }
        ctx.printOrphanCommentsEnding(n);
        ctx.unindent();
        ctx.print("}");
    }

    /** Enum constants: always one per line; {@code wrapStyle} does not pack multiple constants onto a line. */
    private void printEnumConstants(EnumDeclaration n, Void arg) {
        for (Iterator<EnumConstantDeclaration> i = n.getEntries().iterator(); i.hasNext(); ) {
            EnumConstantDeclaration entry = i.next();
            if (entry.getClassBody().isEmpty()) {
                ctx.accept(entry, arg);
            } else {
                printEnumConstant(entry, arg);
            }
            if (i.hasNext()) {
                ctx.print(",");
                // After the comma, which the comment would otherwise swallow.
                ctx.printClosingBraceComments(entry);
                ctx.println();
            } else if (fmt.trailingCommas()) {
                ctx.print(",");
            }
        }
    }

    /**
     * JavaParser's stock enum-constant visitor prints class-body constants with a newline after the
     * closing curly brace, which makes the following comma or enum-member semicolon land on its own line.
     * Print the constant body directly so callers can attach separators to the closing brace.
     */
    private void printEnumConstant(EnumConstantDeclaration n, Void arg) {
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        ctx.printMemberAnnotations(n.getAnnotations(), arg);
        ctx.accept(n.getName(), arg);
        if (!n.getArguments().isEmpty()) {
            ctx.printArguments(n.getArguments(), arg);
        }
        ctx.print(" {");
        ctx.println();
        ctx.indent();
        ctx.printMembers(n.getClassBody(), arg);
        ctx.printOrphanCommentsEnding(n);
        ctx.unindent();
        ctx.print("}");
    }
}
