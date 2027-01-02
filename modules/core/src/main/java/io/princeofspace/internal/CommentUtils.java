package io.princeofspace.internal;

import com.github.javaparser.JavaToken;
import com.github.javaparser.Position;
import com.github.javaparser.TokenRange;
import com.github.javaparser.ast.ArrayCreationLevel;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.DataKey;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.PackageDeclaration;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.comments.JavadocComment;
import com.github.javaparser.ast.comments.LineComment;
import com.github.javaparser.ast.comments.MarkdownComment;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.ArrayCreationExpr;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ComponentPatternExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.PatternExpr;
import com.github.javaparser.ast.expr.RecordPatternExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.expr.SwitchExpr;
import com.github.javaparser.ast.modules.ModuleDeclaration;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.github.javaparser.ast.nodeTypes.NodeWithArguments;
import com.github.javaparser.ast.nodeTypes.NodeWithStatements;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ExplicitConstructorInvocationStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.LabeledStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.type.ArrayType;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.Type;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/** Static comment-oriented AST helpers used by visitor delegates. */
final class CommentUtils {

    private static final int SINGLE_ARGUMENT_COUNT = 1;
    private static final char BACKSLASH = '\\';
    private static final HexFormat COMMENT_HEX = HexFormat.of().withUpperCase();
    private static final DataKey<NavigableMap<Position, Comment>> SOURCE_COMMENT_STARTS = new DataKey<>() {};
    private static final DataKey<List<Comment>> SEMICOLON_SUFFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> STATEMENT_ENDING = new DataKey<>() {};
    private static final DataKey<List<Comment>> SHARED_HOST_COMMENTS = new DataKey<>() {};
    private static final DataKey<CaseLabelSuffix> CASE_LABEL_SUFFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> CLOSING_BRACE_SUFFIX = new DataKey<>() {};
    private static final DataKey<KeywordGap> BEFORE_KEYWORD = new DataKey<>() {};
    /** Punctuation that can start the statement or member on the line after a closing brace. */
    private static final Set<String> LINE_STARTING_PUNCTUATION = Set.of("}", "{", "(", "@", "<", "++", "--");
    private static final DataKey<List<Comment>> CHAIN_DOT_PREFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> CHAIN_RECEIVER_TRAILING = new DataKey<>() {};
    private static final DataKey<List<Comment>> CHAIN_DOT_SUFFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> SELECTOR_PREFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> SELECTOR_SUFFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> OPERATOR_SUFFIX = new DataKey<>() {};
    private static final DataKey<List<Comment>> BEFORE_CLOSING_PAREN = new DataKey<>() {};
    private static final DataKey<ElseBranchComments> ELSE_BRANCH_COMMENTS = new DataKey<>() {};
    private static final DataKey<ConditionalComments> CONDITIONAL_COMMENTS = new DataKey<>() {};

    static final class ElseBranchComments {
        final Position keyword;
        final List<Comment> before;
        final List<Comment> after;

        ElseBranchComments(Position keyword, List<Comment> before, List<Comment> after) {
            this.keyword = keyword;
            this.before = before;
            this.after = after;
        }
    }

    /** The comments between a closing brace and the keyword that continues its statement. */
    static final class KeywordGap {
        final Position keyword;
        final List<Comment> comments;

        KeywordGap(Position keyword, List<Comment> comments) {
            this.keyword = keyword;
            this.comments = comments;
        }
    }

    static final class ConditionalComments {
        final List<Comment> beforeQuestion;
        final List<Comment> afterQuestion;
        final List<Comment> beforeColon;
        final List<Comment> afterColon;

        ConditionalComments(List<Comment> beforeQuestion, List<Comment> afterQuestion,
                List<Comment> beforeColon, List<Comment> afterColon) {
            this.beforeQuestion = beforeQuestion;
            this.afterQuestion = afterQuestion;
            this.beforeColon = beforeColon;
            this.afterColon = afterColon;
        }

        boolean isEmpty() {
            return beforeQuestion.isEmpty() && afterQuestion.isEmpty()
                    && beforeColon.isEmpty() && afterColon.isEmpty();
        }
    }

    static final class CaseLabelSuffix {
        final List<Comment> comments;
        final boolean followsLabelComment;

        CaseLabelSuffix(List<Comment> comments, boolean followsLabelComment) {
            this.comments = comments;
            this.followsLabelComment = followsLabelComment;
        }
    }

    private static final String IDENTITY_COMPARISON = "ReferenceEquality";
    private static final String PMD_IDENTITY_COMPARISON = "PMD.CompareObjectsWithEquals";

    private CommentUtils() {}

    /**
     * Indexes parsed comments by source position once; normalisation moves comments between nodes but
     * never creates a new comment position. Two comments at one position leave the unit without an
     * index, so that lookups scan the tree instead of losing one of them.
     */
    static void indexSourceCommentStarts(CompilationUnit unit) {
        unit.removeData(SOURCE_COMMENT_STARTS);
        if (unit.getRange().isEmpty() || unit.getTokenRange().isEmpty()) {
            return;
        }
        List<Comment> comments = new ArrayList<>(unit.getAllContainedComments());
        unit.getComment().ifPresent(comments::add);
        NavigableMap<Position, Comment> starts = new TreeMap<>();
        for (Comment comment : comments) {
            if (comment.getBegin().isEmpty() || starts.put(comment.getBegin().orElseThrow(), comment) != null) {
                return;
            }
        }
        unit.setData(SOURCE_COMMENT_STARTS, Collections.unmodifiableNavigableMap(starts));
    }

    /** Retains source comments that JavaParser did not attach after comparing equal-content orphans. */
    static void restoreUnattachedComments(CompilationUnit unit, Collection<Comment> sourceComments) {
        var attached = Collections.newSetFromMap(new IdentityHashMap<Comment, Boolean>());
        attached.addAll(unit.getAllContainedComments());
        unit.getComment().ifPresent(attached::add);
        // Attaching orphans adds only Comment children, which are never candidates, so one walk serves every comment.
        List<Node> candidates = null;
        for (Comment comment : sourceComments) {
            if (attached.contains(comment) || comment.getRange().isEmpty()) {
                continue;
            }
            if (candidates == null) {
                candidates = unit.findAll(Node.class, candidate -> !(candidate instanceof Comment));
            }
            Node owner = unit;
            for (Node candidate : candidates) {
                if (candidate.getRange().isPresent()
                        && candidate.getRange().orElseThrow().contains(comment.getRange().orElseThrow())
                        && owner.getRange().map(range -> range.contains(candidate.getRange().orElseThrow())).orElse(true)) {
                    owner = candidate;
                }
            }
            owner.addOrphanComment(comment);
            attached.add(comment);
        }
    }

    /**
     * Gives each pattern of a line-commented record pattern or case label list the comments that belong
     * to it by position. The parser can leave them on the pattern's type, on the list or on a neighbour,
     * where they print beside another pattern or not at all.
     */
    static void normalisePatternListComments(CompilationUnit unit) {
        NavigableSet<Position> starts = unit.findData(SOURCE_COMMENT_STARTS)
                .map(NavigableMap::navigableKeySet).orElseGet(Collections::emptyNavigableSet);
        if (starts.isEmpty()) {
            return;
        }
        for (Node list : unit.findAll(Node.class, node -> node instanceof RecordPatternExpr || node instanceof SwitchEntry)) {
            NodeList<? extends Expression> patterns = list instanceof RecordPatternExpr recordPattern
                    ? recordPattern.getPatternList() : ((SwitchEntry) list).getLabels();
            if (!patterns.isEmpty() && patterns.get(0) instanceof ComponentPatternExpr) {
                assignPatternComments(list, patterns, starts);
            }
        }
    }

    private static void assignPatternComments(Node list, NodeList<? extends Expression> patterns,
            NavigableSet<Position> starts) {
        Map<Position, Comment> byPosition = patternListComments(list, patterns);
        List<Comment> comments = List.copyOf(byPosition.values());
        if (comments.stream().noneMatch(LineComment.class::isInstance)) {
            return;
        }
        removeCommentOwnersAtPositions(list, byPosition.keySet());
        int from = 0;
        for (int i = 0; i < patterns.size(); i++) {
            int to = i + 1 == patterns.size() ? comments.size()
                    : endOfPatternComments(comments, from, patterns.get(i), firstToken(patterns.get(i + 1)));
            attachPatternComments(patterns.get(i), comments.subList(from, to), byPosition.keySet(), starts);
            from = to;
        }
    }

    /** Sorted by position, which also keeps a comment that two of these lookups find from printing twice. */
    private static Map<Position, Comment> patternListComments(Node list, NodeList<? extends Expression> patterns) {
        List<Comment> comments = new ArrayList<>(list.getOrphanComments());
        for (Expression pattern : patterns) {
            if (pattern instanceof PatternExpr typed) {
                List<Comment> inside = new ArrayList<>(typed.getType().getAllContainedComments());
                typed.getType().getComment().ifPresent(inside::add);
                pattern.toTypePatternExpr().ifPresent(typePattern -> {
                    inside.addAll(typePattern.getOrphanComments());
                    typePattern.getName().getComment().ifPresent(inside::add);
                });
                // The parser can give the last pattern in a nested list a comment that follows that list.
                Position end = pattern.getEnd().orElseThrow();
                pattern.getAllContainedComments().stream()
                        .filter(comment -> startOf(comment).isAfter(end)).forEach(inside::add);
                inside.stream().flatMap(comment -> commentsSharingHost(comment).stream())
                        .filter(LineComment.class::isInstance).forEach(comments::add);
            }
        }
        // Comments after the last label belong to the guard or the body.
        Position listEnd = (list instanceof SwitchEntry ? patterns.get(patterns.size() - 1) : list).getEnd().orElseThrow();
        comments.removeIf(comment -> startOf(comment).isAfter(listEnd));
        patterns.forEach(pattern -> pattern.getComment().map(CommentUtils::commentsSharingHost).ifPresent(comments::addAll));
        Map<Position, Comment> byPosition = new TreeMap<>();
        comments.forEach(comment -> byPosition.put(startOf(comment), comment));
        return byPosition;
    }

    /**
     * A line comment that ends the pattern's last line belongs to the pattern, with any comments before it.
     * A block comment there moves the end of that line to the line it closes on.
     */
    private static int endOfPatternComments(List<Comment> comments, int from, Node pattern, Position next) {
        Position end = pattern.getEnd().orElseThrow();
        int to = from;
        while (to < comments.size() && startOf(comments.get(to)).isBefore(end)) {
            to++;
        }
        int line = end.line;
        for (int i = to; i < comments.size() && startOf(comments.get(i)).line == line
                && startOf(comments.get(i)).isBefore(next); i++) {
            if (comments.get(i) instanceof LineComment) {
                return i + 1;
            }
            line = comments.get(i).getEnd().orElseThrow().line;
        }
        return to;
    }

    /**
     * Comments go above their pattern. One written inside the pattern that would cross a comment printed
     * there stays before the next part of the pattern.
     */
    private static void attachPatternComments(Expression pattern, List<Comment> comments, Set<Position> moving,
            NavigableSet<Position> starts) {
        if (comments.isEmpty()) {
            return;
        }
        Position end = pattern.getEnd().orElseThrow();
        Optional<Position> firstInside = starts.subSet(firstToken(pattern), end).stream()
                .filter(start -> !moving.contains(start)).findFirst();
        List<Comment> above = new ArrayList<>();
        for (Comment comment : comments) {
            if (startOf(comment).isBefore(end) && firstInside.filter(startOf(comment)::isAfter).isPresent()) {
                attachInSourceOrder(nextPatternPart(pattern, startOf(comment)), List.of(comment));
            } else {
                above.add(comment);
            }
        }
        attachInSourceOrder(pattern, above);
    }

    /** The innermost node that starts next, since an outer one prints its comments before its annotations. */
    private static Node nextPatternPart(Expression pattern, Position start) {
        return pattern.findAll(Node.class, node -> (node instanceof Type || node instanceof SimpleName
                        || node instanceof ComponentPatternExpr) && node.getBegin().orElseThrow().isAfter(start)).stream()
                .reduce((first, node) -> node.getBegin().orElseThrow().isAfter(first.getBegin().orElseThrow()) ? first : node)
                .orElse(pattern);
    }

    /** JavaParser leaves modifiers and annotations out of a pattern's range. */
    private static Position firstToken(Node pattern) {
        return pattern.findAll(Node.class, node -> !(node instanceof Comment)).stream()
                .map(node -> node.getBegin().orElseThrow()).min(Comparator.naturalOrder()).orElseThrow();
    }

    private static Position startOf(Comment comment) {
        return comment.getBegin().orElseThrow();
    }

    /**
     * JavaParser 3.29.0 can give a comment to an array creation level or an array type alone, where
     * the printer drops it. Each such comment moves to a node that is printed. Comments before the
     * node are left where they are.
     */
    static void rehomeUnprintedComments(Node root) {
        for (Node node : root.findAll(Node.class, node -> node instanceof ArrayCreationLevel || node instanceof ArrayType)) {
            Optional<Comment> comment = node.getComment().filter(candidate ->
                    candidate.getBegin().orElseThrow().isAfter(node.getBegin().orElseThrow()));
            Optional<Node> host = comment.flatMap(ignored -> printingHost(node));
            if (host.isEmpty()) {
                continue;
            }
            node.removeComment();
            attachInSourceOrder(host.orElseThrow(), List.of(comment.orElseThrow()));
        }
    }

    private static Optional<Node> printingHost(Node node) {
        if (node instanceof ArrayCreationLevel) {
            return node.getParentNode().map(parent -> ((ArrayCreationExpr) parent).getElementType());
        }
        ArrayType arrayType = (ArrayType) node;
        Optional<Node> parent = node.getParentNode();
        while (parent.filter(ArrayType.class::isInstance).isPresent()) {
            parent = parent.orElseThrow().getParentNode();
        }
        // As a type argument, the enclosing type would print the comment before its own scope and that
        // scope's comments; the element type prints it here, after them.
        if (parent.filter(ClassOrInterfaceType.class::isInstance).isPresent()) {
            return Optional.of(arrayType.getElementType());
        }
        return parent;
    }

    /** A node holds one comment, so further ones ride on it and {@link #commentsSharingHost} lists them all. */
    private static void attachInSourceOrder(Node host, List<Comment> added) {
        if (added.isEmpty()) {
            return;
        }
        List<Comment> comments = new ArrayList<>(host.getComment().map(CommentUtils::commentsSharingHost).orElseGet(List::of));
        comments.addAll(added);
        comments.sort(Comparator.comparing(candidate -> candidate.getBegin().orElseThrow()));
        host.getComment().ifPresent(previous -> previous.removeData(SHARED_HOST_COMMENTS));
        host.setComment(comments.get(0));
        comments.get(0).setData(SHARED_HOST_COMMENTS, comments);
    }

    static List<Comment> commentsSharingHost(Comment carrier) {
        return carrier.containsData(SHARED_HOST_COMMENTS) ? carrier.getData(SHARED_HOST_COMMENTS) : List.of(carrier);
    }

    /** Encodes decoded comment content without making literal backslashes eligible Unicode escapes. */
    static String escapeCommentContent(String content) {
        StringBuilder escaped = new StringBuilder(content.length());
        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == BACKSLASH) {
                int end = i + 1;
                while (end < content.length() && content.charAt(end) == BACKSLASH) {
                    end++;
                }
                boolean protect = end < content.length()
                        && (content.charAt(end) == 'u' || needsCommentEscape(content, end));
                if (protect) {
                    // Legacy block-comment scanning can expose even runs immediately after '*'.
                    escaped.append("\\u005C".repeat(end - i));
                } else {
                    escaped.append(content, i, end);
                }
                i = end - 1;
            } else if (needsCommentEscape(content, i)) {
                escaped.append("\\u").append(COMMENT_HEX.toHexDigits(ch));
            } else {
                escaped.append(ch);
            }
        }
        return escaped.toString();
    }

    private static boolean needsCommentEscape(String content, int index) {
        char ch = content.charAt(index);
        if (ch == 0) {
            return true;
        }
        if (Character.isHighSurrogate(ch)) {
            return index + 1 == content.length() || !Character.isLowSurrogate(content.charAt(index + 1));
        }
        return Character.isLowSurrogate(ch)
                && (index == 0 || !Character.isHighSurrogate(content.charAt(index - 1)));
    }

    /** Detaches the comment from the node that owns it, when that node lies within the subtree. */
    static void removeMirroredCommentOwners(Node root, Comment comment) {
        ownerWithin(root, comment).ifPresent(owner -> {
            if (comment.isOrphan()) {
                removeOrphanCommentByIdentity(owner, comment);
            } else {
                owner.removeComment();
            }
        });
    }

    /**
     * JavaParser attaches a comment to one node, and the formatter detaches it before attaching it
     * elsewhere, so the comment's own link names its only owner and no tree walk is needed.
     */
    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    private static Optional<Node> ownerWithin(Node root, Comment comment) {
        Optional<Node> owner = comment.getCommentedNode().or(comment::getParentNode);
        for (Node node = owner.orElse(null); node != null; node = node.getParentNode().orElse(null)) {
            if (node == root) {
                return owner;
            }
        }
        return Optional.empty();
    }

    /** Detaches captured comments in one walk, from whichever node owns each. */
    static void removeCommentOwnersAtPositions(Node root, Set<Position> positions) {
        if (positions.isEmpty()) {
            return;
        }
        root.walk(node -> {
            node.getComment().filter(comment -> comment.getBegin().map(positions::contains).orElse(false))
                    .ifPresent(comment -> node.removeComment());
            removeOrphanComments(node, orphan -> orphan.getBegin().map(positions::contains).orElse(false));
        });
    }

    /** JavaParser removes orphans by structural equality, so rebuild survivors by identity. */
    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    static void removeOrphanCommentByIdentity(Node owner, Comment comment) {
        removeOrphanComments(owner, orphan -> orphan == comment);
    }

    /** Removes all given comments in one rebuild, by identity like {@link #removeOrphanCommentByIdentity}. */
    static void removeOrphanCommentsByIdentity(Node owner, Collection<Comment> comments) {
        if (comments.isEmpty()) {
            return;
        }
        Set<Comment> removed = Collections.newSetFromMap(new IdentityHashMap<>());
        removed.addAll(comments);
        removeOrphanComments(owner, removed::contains);
    }

    private static void removeOrphanComments(Node owner, Predicate<Comment> matches) {
        if (owner.getOrphanComments().isEmpty()) {
            return;
        }
        List<Comment> survivors = new ArrayList<>(owner.getOrphanComments());
        if (!survivors.removeIf(matches)) {
            return;
        }
        for (Comment orphan : new ArrayList<>(owner.getOrphanComments())) {
            owner.removeOrphanComment(orphan);
        }
        for (Comment survivor : survivors) {
            owner.addOrphanComment(survivor);
        }
    }

    /** Detaches comments after a semicolon before descendants can print them early. */
    static List<Comment> takeTrailingComments(Node node) {
        if (node.containsData(SEMICOLON_SUFFIX)) {
            return takeCapturedSemicolonSuffix(node);
        }
        if (node.getEnd().isEmpty()) {
            return List.of();
        }
        Position end = node.getEnd().orElseThrow();
        return takeCommentsBetween(node, end, new Position(end.line + 1, 1));
    }

    static List<Comment> takeCapturedSemicolonSuffix(Node node) {
        return takeCapturedComments(node, SEMICOLON_SUFFIX);
    }

    static List<Comment> takeStatementEndingComments(Node node) {
        return takeCapturedComments(node, STATEMENT_ENDING);
    }

    private static List<Comment> takeCapturedComments(Node node, DataKey<List<Comment>> key) {
        if (!node.containsData(key)) {
            return List.of();
        }
        List<Comment> comments = node.getData(key);
        node.removeData(key);
        return comments;
    }

    /** Captures comments beside a statement semicolon before descendants can print them. */
    static void collectStatementSemicolonComments(Node root) {
        Map<Position, Comment> byPosition = new HashMap<>();
        for (Comment comment : root.getAllContainedComments()) {
            comment.getBegin().ifPresent(position -> byPosition.put(position, comment));
        }
        for (Node node : root.findAll(Node.class, candidate ->
                candidate instanceof FieldDeclaration || candidate instanceof ExpressionStmt
                        || candidate instanceof ReturnStmt || candidate instanceof ThrowStmt
                        || candidate instanceof ExplicitConstructorInvocationStmt || candidate instanceof EnumConstantDeclaration)) {
            if (node.getTokenRange().isEmpty()) {
                continue;
            }
            JavaToken semicolon = node.getTokenRange().orElseThrow().getEnd();
            if (node instanceof EnumConstantDeclaration) {
                var next = semicolon.getNextToken();
                while (next.isPresent() && next.orElseThrow().getCategory().isWhitespaceOrComment()) {
                    next = next.orElseThrow().getNextToken();
                }
                // A trailing comma may stand between a constant's printed body and the enum's ';'.
                if (!((EnumConstantDeclaration) node).getClassBody().isEmpty()
                        && next.filter(token -> token.getText().equals(",")).isPresent()) {
                    var afterComma = nextCodeToken(next.orElseThrow());
                    // Pass the comma only if the brace keeps every comment before the ';'; others print first.
                    if (afterComma.isPresent() && lineEndingComments(node, semicolon, byPosition, Set.of()).size()
                            == countComments(semicolon)) {
                        next = afterComma;
                    }
                }
                if (next.isEmpty()) {
                    continue;
                }
                semicolon = next.orElseThrow();
            }
            if (!semicolon.getText().equals(";") || semicolon.getRange().isEmpty()) {
                continue;
            }
            collectStatementEndingComments(root, node, semicolon);
            int line = semicolon.getRange().orElseThrow().end.line;
            List<Comment> suffix = new ArrayList<>();
            var token = semicolon.getNextToken();
            while (token.isPresent() && token.orElseThrow().getRange().isPresent()
                    && token.orElseThrow().getRange().orElseThrow().end.line == line) {
                JavaToken next = token.orElseThrow();
                if (!next.getCategory().isWhitespaceOrComment()) {
                    break;
                }
                Comment comment = byPosition.get(next.getRange().orElseThrow().begin);
                if (comment != null && isLineOrBlock(comment)) {
                    suffix.add(comment);
                }
                token = next.getNextToken();
            }
            if (!suffix.isEmpty()) {
                for (Comment comment : suffix) {
                    removeMirroredCommentOwners(root, comment);
                }
                node.setData(SEMICOLON_SUFFIX, suffix);
            }
        }
    }

    /** Counts the comments from {@code brace} to the next code token other than a comma. */
    private static long countComments(JavaToken brace) {
        long count = 0;
        var token = brace.getNextToken();
        while (token.isPresent() && (token.orElseThrow().getCategory().isWhitespaceOrComment()
                || token.orElseThrow().getText().equals(","))) {
            if (token.orElseThrow().getCategory().isComment()) {
                count++;
            }
            token = token.orElseThrow().getNextToken();
        }
        return count;
    }

    private static void collectStatementEndingComments(Node root, Node node, JavaToken semicolon) {
        if (!(node instanceof FieldDeclaration || node instanceof ExpressionStmt
                || node instanceof ReturnStmt || node instanceof ThrowStmt)) {
            return;
        }
        previousCodeToken(semicolon).ifPresent(left -> {
            List<Comment> comments = takeTokenGap(root, left, semicolon,
                    token -> token.getText().startsWith("//"));
            if (comments.isEmpty()) {
                return;
            }
            // The inherited field printer appends ';' after the final declarator.
            Node owner = node instanceof FieldDeclaration field
                    ? field.getVariable(field.getVariables().size() - 1) : node;
            owner.setData(STATEMENT_ENDING, comments);
            Position end = left.getRange().orElseThrow().end;
            Node terminal = node;
            for (Node candidate : node.findAll(Node.class)) {
                if (!(candidate instanceof Comment) && candidate.getEnd().filter(end::equals).isPresent()) {
                    terminal = candidate;
                }
            }
            InlineBlockComments.addRetainedWidths(terminal, end, comments);
        });
    }

    /**
     * Moves a line comment out of a multi-line statement that ends before it on the same line. JavaParser attaches it
     * to a nested node that starts on that line, such as a catch clause. The comment goes to the block or switch entry
     * that holds the statement directly before it.
     */
    static void normaliseStatementSuffixCommentOwners(Node root) {
        for (Statement statement : root.findAll(Statement.class, CommentUtils::isListedStatement)) {
            Position end = statement.getEnd().orElseThrow();
            Position nextLine = new Position(end.line + 1, 1);
            if (!scopedGapMayContainComments(end, nextLine) || !endsInBlockOrDoWhile(statement)) {
                continue;
            }
            Optional<Comment> misplaced = statement.getAllContainedComments().stream()
                    .filter(comment -> isMisplacedStatementSuffix(comment, end)).findFirst();
            if (misplaced.isEmpty()) {
                continue;
            }
            // Later code on the line, such as an enclosing brace, ends the statement that the comment follows.
            Position suffixStart = previousCodeToken(misplaced.orElseThrow().getTokenRange().orElseThrow().getBegin())
                    .orElseThrow().getRange().orElseThrow().end;
            statement.findAncestor(owner -> hasListedStatementEndingAt(owner, suffixStart), Node.class).ifPresent(owner -> {
                // Take the whole suffix, so a block comment before the line comment keeps its place.
                for (Comment comment : takeCommentsBetween(owner, suffixStart, nextLine, comment -> true)) {
                    owner.addOrphanComment(comment);
                }
            });
        }
    }

    private static boolean isListedStatement(Node node) {
        return node instanceof Statement && node.getParentNode().filter(NodeWithStatements.class::isInstance).isPresent();
    }

    private static boolean endsInBlockOrDoWhile(Statement statement) {
        return statement.getTokenRange().orElseThrow().getEnd().getText().equals("}")
                || statement.findFirst(DoStmt.class, loop -> loop.getEnd().equals(statement.getEnd())).isPresent();
    }

    private static boolean hasListedStatementEndingAt(Node owner, Position end) {
        return owner instanceof NodeWithStatements<?> body && body.getStatements().stream()
                .anyMatch(statement -> statement.getEnd().filter(end::equals).isPresent());
    }

    private static boolean isMisplacedStatementSuffix(Comment comment, Position statementEnd) {
        // An unbraced body or labeled statement that fits on the last line keeps its own trailing comment.
        return comment instanceof LineComment && comment.getBegin().filter(statementEnd::isBefore).isPresent()
                && comment.getCommentedNode().filter(node -> node.getEnd().filter(statementEnd::equals).isPresent())
                        .filter(node -> isListedStatement(node) || node.getParentNode().filter(LabeledStmt.class::isInstance).isPresent())
                        .isEmpty();
    }

    /**
     * Captures the comments written before {@code catch}, {@code finally} and a {@code do} loop's
     * {@code while}, so that the keyword prints after them and not inside them.
     */
    static void collectBeforeKeywordComments(Node root) {
        for (TryStmt statement : root.findAll(TryStmt.class)) {
            for (CatchClause clause : statement.getCatchClauses()) {
                clause.getTokenRange().ifPresent(range -> captureBeforeKeyword(statement, clause, range.getBegin()));
            }
            statement.getFinallyBlock().ifPresent(block -> block.getTokenRange()
                    .flatMap(range -> previousCodeToken(range.getBegin()))
                    .ifPresent(keyword -> captureBeforeKeyword(statement, block, keyword)));
        }
        for (DoStmt loop : root.findAll(DoStmt.class)) {
            loop.getCondition().getTokenRange()
                    .flatMap(range -> previousCodeToken(range.getBegin()))
                    .flatMap(CommentUtils::previousCodeToken)
                    .ifPresent(keyword -> captureBeforeKeyword(loop, loop, keyword));
        }
    }

    private static void captureBeforeKeyword(Node statement, Node owner, JavaToken keyword) {
        previousCodeToken(keyword).ifPresent(left -> {
            Position leftEnd = left.getRange().orElseThrow().end;
            // Only a body written without braces ends otherwise, and a comment beside it stays with that statement.
            Position start = left.getText().equals("}") ? leftEnd : new Position(leftEnd.line, Integer.MAX_VALUE);
            Position end = keyword.getRange().orElseThrow().begin;
            keywordGapEnd(left, keyword).ifPresent(limit -> {
                List<Comment> comments = takeCommentsBetween(statement, start, limit, comment -> true);
                if (!comments.isEmpty()) {
                    owner.setData(BEFORE_KEYWORD, new KeywordGap(end, comments));
                }
            });
        });
    }

    /**
     * Returns where the comments that print between a brace and its keyword end. That is the keyword, or the
     * first comment that shares the keyword's line, which stays where it usually prints with any after it.
     * Empty when the keyword, or a comment running past the line, starts on the brace's line.
     */
    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    private static Optional<Position> keywordGapEnd(JavaToken left, JavaToken keyword) {
        int braceLine = left.getRange().orElseThrow().end.line;
        Position keywordBegin = keyword.getRange().orElseThrow().begin;
        if (keywordBegin.line == braceLine) {
            return Optional.empty();
        }
        Position end = keywordBegin;
        for (var token = left.getNextToken().orElseThrow(); token != keyword;
                token = token.getNextToken().orElseThrow()) {
            var range = token.getRange().orElseThrow();
            if (token.getCategory().isComment()) {
                if (range.begin.line == braceLine && range.end.line != braceLine) {
                    return Optional.empty();
                }
                if (range.end.line == keywordBegin.line && range.begin.isBefore(end)) {
                    end = range.begin;
                }
            }
        }
        return Optional.of(end);
    }

    static Optional<KeywordGap> takeBeforeKeywordComments(Node owner) {
        if (!owner.containsData(BEFORE_KEYWORD)) {
            return Optional.empty();
        }
        KeywordGap gap = owner.getData(BEFORE_KEYWORD);
        owner.removeData(BEFORE_KEYWORD);
        return Optional.of(gap);
    }

    /**
     * Captures the comments after a closing brace, or after a {@code do} loop's {@code while (...);},
     * that end its line. They print after that brace, whichever node JavaParser attached them to.
     */
    static void collectClosingBraceComments(CompilationUnit unit) {
        if (unit.findData(SOURCE_COMMENT_STARTS).map(Map::isEmpty).orElse(false)) {
            return;
        }
        Map<Position, Comment> byPosition = new HashMap<>();
        for (Comment comment : unit.getAllContainedComments()) {
            comment.getBegin().ifPresent(begin -> byPosition.put(begin, comment));
        }
        // An array initializer lays out its own elements, and may join the line that its '}' ends.
        Set<Position> arrayEnds = new HashSet<>();
        unit.findAll(ArrayInitializerExpr.class).forEach(array -> array.getEnd().ifPresent(arrayEnds::add));
        Set<Position> captured = new HashSet<>();
        for (Node owner : unit.findAll(Node.class, CommentUtils::printsClosingBrace)) {
            owner.getTokenRange().map(range -> range.getEnd()).ifPresent(closer -> {
                List<Comment> suffix = lineEndingComments(owner, closer, byPosition, arrayEnds);
                if (!suffix.isEmpty()) {
                    owner.setData(CLOSING_BRACE_SUFFIX, suffix);
                    suffix.forEach(comment -> captured.add(startOf(comment)));
                }
            });
        }
        removeCommentOwnersAtPositions(unit, captured);
    }

    private static boolean printsClosingBrace(Node node) {
        if (node instanceof ObjectCreationExpr creation) {
            return creation.getAnonymousClassBody().isPresent();
        }
        if (node instanceof EnumConstantDeclaration constant) {
            // An empty constant body is not printed, so it has no brace to keep a comment beside.
            return !constant.getClassBody().isEmpty();
        }
        if (node instanceof ClassOrInterfaceDeclaration type && type.isCompact()) {
            // A compact source file has no braces; its last brace belongs to its last member.
            return false;
        }
        return node instanceof BlockStmt || node instanceof DoStmt || node instanceof SwitchStmt
                || node instanceof SwitchExpr || node instanceof TypeDeclaration || node instanceof ModuleDeclaration;
    }

    /**
     * Returns the one-line comments after {@code closer} when they end its line and the next code can
     * start a new one. Javadoc at the end of that line stays with the declaration that it documents.
     */
    private static List<Comment> lineEndingComments(Node owner, JavaToken closer,
            Map<Position, Comment> byPosition, Set<Position> arrayEnds) {
        // An enum constant's separators print before the comment; one after it is code that follows on the line.
        Set<String> separators = owner instanceof EnumConstantDeclaration ? Set.of(",", ";") : Set.of();
        List<Comment> comments = new ArrayList<>();
        var token = closer.getNextToken();
        while (token.isPresent() && !token.orElseThrow().getCategory().isEndOfLine()
                && (token.orElseThrow().getCategory().isWhitespaceOrComment()
                        || separators.contains(token.orElseThrow().getText()))) {
            JavaToken next = token.orElseThrow();
            if (!comments.isEmpty() && separators.contains(next.getText())) {
                return List.of();
            }
            if (next.getCategory().isComment()) {
                Comment comment = next.getRange().map(range -> byPosition.get(range.begin)).orElse(null);
                if (comment == null || startOf(comment).line != comment.getEnd().orElseThrow().line) {
                    return List.of();
                }
                comments.add(comment);
            }
            token = next.getNextToken();
        }
        if (token.isPresent() && !token.orElseThrow().getCategory().isWhitespaceOrComment()) {
            return List.of();
        }
        while (token.isPresent() && token.orElseThrow().getCategory().isWhitespaceOrComment()) {
            token = token.orElseThrow().getNextToken();
        }
        if (!comments.isEmpty() && isBlockJavadoc(comments.get(comments.size() - 1))) {
            return List.of();
        }
        return token.map(next -> separators.contains(next.getText())
                ? true : startsLineAfter(owner, next, arrayEnds)).orElse(true) ? comments : List.of();
    }

    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    private static boolean startsLineAfter(Node owner, JavaToken token, Set<Position> arrayEnds) {
        String text = token.getText();
        if (text.isEmpty()) {
            return true;
        }
        Node parent = owner.getParentNode().orElse(null);
        // The braces of a statement that goes on with a keyword leave the gap to that keyword's capture. A
        // brace nested in an unbraced body keeps its comment, as the braces added around it are not in the source.
        if (text.equals("catch") || text.equals("finally")
                || (text.equals("else") && parent instanceof IfStmt branch && branch.getThenStmt() == owner)
                || (text.equals("while") && parent instanceof DoStmt)) {
            return false;
        }
        if (text.equals(";") || text.equals("<")) {
            // An empty statement or a generic member, unless the brace ends an expression that goes on.
            return !(owner instanceof ObjectCreationExpr || owner instanceof SwitchExpr || parent instanceof LambdaExpr);
        }
        if (text.equals("instanceof")
                || token.getRange().map(range -> arrayEnds.contains(range.end)).orElse(false)) {
            return false;
        }
        char first = text.charAt(0);
        return LINE_STARTING_PUNCTUATION.contains(text) || Character.isJavaIdentifierPart(first)
                || first == '"' || first == '\'';
    }

    /** Counts the comments at the start of {@code comments} that follow a closing brace on its line. */
    static int countBesideClosingBrace(List<Comment> comments) {
        var brace = comments.get(0).getTokenRange().flatMap(range -> previousCodeToken(range.getBegin()))
                .filter(token -> token.getText().equals("}")).flatMap(JavaToken::getRange);
        if (brace.isEmpty()) {
            return 0;
        }
        int line = brace.orElseThrow().end.line;
        int count = 0;
        while (count < comments.size() && startOf(comments.get(count)).line == line
                && comments.get(count).getEnd().orElseThrow().line == line && !isBlockJavadoc(comments.get(count))) {
            count++;
        }
        return count;
    }

    /** A Markdown comment is a {@link JavadocComment} too, but at the end of a line it documents nothing. */
    private static boolean isBlockJavadoc(Comment comment) {
        return comment instanceof JavadocComment && !(comment instanceof MarkdownComment);
    }

    static boolean hasClosingBraceComments(Node owner) {
        return owner.containsData(CLOSING_BRACE_SUFFIX);
    }

    static List<Comment> takeClosingBraceComments(Node owner) {
        return takeCapturedComments(owner, CLOSING_BRACE_SUFFIX);
    }

    /** Detaches comments at an argument or initializer boundary before nested expressions can hoist them. */
    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    static List<Comment> takeExpressionBoundaryComments(Node argument) {
        Optional<JavaToken> initializerPrefix = initializerPrefixToken(argument);
        if (initializerPrefix.isPresent()) {
            return takeCommentsBetween(argument.getParentNode().orElseThrow(), initializerPrefix.orElseThrow().getRange().orElseThrow().end,
                    argument.getBegin().orElseThrow());
        }
        Node owner = argument.getParentNode().orElse(null);
        if (!(owner instanceof NodeWithArguments<?> call) || argument.getBegin().isEmpty()) {
            return List.of();
        }
        // With no source comment near the delimiter there is none to take, so the argument's
        // subtree walk and the argument-list scan are skipped.
        if (!boundaryMayContainComments(argument)
                || (owner.getOrphanComments().isEmpty() && !hasAnyLineOrBlockComment(argument))) {
            return List.of();
        }
        Position start = argumentOpening(owner, call).orElse(null);
        for (Expression candidate : call.getArguments()) {
            if (candidate == argument) {
                return start == null ? List.of()
                        : takeCommentsBetween(owner, start, argument.getBegin().orElseThrow());
            }
            start = candidate.getEnd().orElse(null);
        }
        return List.of();
    }

    /**
     * True unless the source proves that no comment starts between the code token before the
     * argument's delimiter and the argument. That lower bound is the previous argument's end
     * after a comma and precedes the '(' for the first argument.
     */
    private static boolean boundaryMayContainComments(Node argument) {
        Optional<Position> lower = argument.getTokenRange()
                .flatMap(range -> previousCodeToken(range.getBegin()))
                .flatMap(CommentUtils::previousCodeToken)
                .flatMap(JavaToken::getRange)
                .map(range -> range.end);
        return lower.isEmpty()
                || scopedGapMayContainComments(lower.orElseThrow(), argument.getBegin().orElseThrow());
    }

    /** Moves initializer-prefix comments onto the declarator or assignment that holds the initializer. */
    static void normaliseInitializerPrefixCommentOwners(Node root) {
        for (Expression expression : root.findAll(Expression.class)) {
            if (!hasInitializerPrefixComments(expression)) {
                continue;
            }
            Position start = initializerPrefixToken(expression).orElseThrow().getRange().orElseThrow().end;
            Node owner = expression.getParentNode().orElseThrow();
            for (Comment comment : takeCommentsBetween(root, start, expression.getBegin().orElseThrow())) {
                owner.addOrphanComment(comment);
            }
        }
    }

    private static boolean hasInitializerPrefixComments(Node expression) {
        Optional<JavaToken> prefix = initializerPrefixToken(expression);
        if (prefix.isEmpty()) {
            return false;
        }
        var token = prefix.orElseThrow().getNextToken();
        while (token.isPresent() && token.orElseThrow().getCategory().isWhitespaceOrComment()) {
            if (token.orElseThrow().getCategory().isComment()) {
                return true;
            }
            token = token.orElseThrow().getNextToken();
        }
        return false;
    }

    static boolean initializerPrefixBreaksLine(Node expression) {
        return hasInitializerPrefixComments(expression)
                && initializerPrefixToken(expression).orElseThrow().getRange().orElseThrow().end.line
                        < expression.getBegin().orElseThrow().line;
    }

    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    private static Optional<JavaToken> initializerPrefixToken(Node expression) {
        Node parent = expression.getParentNode().orElse(null);
        String operator;
        if (parent instanceof VariableDeclarator variable && variable.getInitializer().orElse(null) == expression) {
            operator = "=";
        } else if (parent instanceof AssignExpr assignment && assignment.getValue() == expression) {
            operator = assignment.getOperator().asString();
        } else {
            return Optional.empty();
        }
        var token = expression.getTokenRange().flatMap(range -> range.getBegin().getPreviousToken());
        while (token.isPresent() && token.orElseThrow().getCategory().isWhitespaceOrComment()) {
            token = token.orElseThrow().getPreviousToken();
        }
        return token.filter(candidate -> candidate.getText().equals(operator) && candidate.getRange().isPresent());
    }

    private static List<Comment> takeCommentsBetween(Node root, Position start, Position end) {
        return takeCommentsBetween(root, start, end, CommentUtils::isLineOrBlock);
    }

    private static List<Comment> takeCommentsBetween(Node root, Position start, Position end,
            Predicate<Comment> include) {
        if (!sourceGapMayContainComments(root, start, end)) {
            return List.of();
        }
        List<Comment> comments = gapCandidates(root, start, end);
        comments.removeIf(comment -> !include.test(comment)
                || comment.getBegin().isEmpty() || comment.getEnd().isEmpty()
                || !comment.getBegin().orElseThrow().isAfter(start)
                || !comment.getEnd().orElseThrow().isBefore(end));
        comments.sort(Comparator.comparing(comment -> comment.getBegin().orElseThrow()));
        for (Comment comment : comments) {
            removeMirroredCommentOwners(root, comment);
        }
        return comments;
    }

    /** Comments owned inside {@code root}; a source index narrows them to those that begin in the gap. */
    private static List<Comment> gapCandidates(Node root, Position start, Position end) {
        CompilationUnit unit = root.findCompilationUnit().orElse(null);
        if (unit == null || !unit.containsData(SOURCE_COMMENT_STARTS)) {
            List<Comment> comments = new ArrayList<>(root.getAllContainedComments());
            root.getComment().ifPresent(comments::add);
            return comments;
        }
        List<Comment> comments =
                new ArrayList<>(unit.getData(SOURCE_COMMENT_STARTS).subMap(start, false, end, false).values());
        comments.removeIf(comment -> ownerWithin(root, comment).isEmpty());
        return comments;
    }

    private static boolean sourceGapMayContainComments(Node root, Position start, Position end) {
        return inventoryMayContainComments(root.findCompilationUnit().orElse(null), start, end);
    }

    /**
     * Gap predicate for the token walk. A printing pass establishes ownership: every
     * node it formats, and every detached clone it prints, carries positions parsed
     * from the pass's unit, and the pass controls the timeline between indexing and
     * printing, so its inventory answers without re-deriving it per pair. Outside a
     * pass nothing establishes that a unit's snapshot still matches its tree - nodes
     * and comments can move between units or appear after indexing - so the pair keeps
     * the parent-subtree scan and no inventory is consulted.
     */
    private static boolean scopedGapMayContainComments(Position start, Position end) {
        var units = PRINT_SCOPE_UNITS.get();
        return units == null || inventoryMayContainComments(units.peek(), start, end);
    }

    private static boolean inventoryMayContainComments(@Nullable CompilationUnit unit, Position start, Position end) {
        if (unit == null || !unit.containsData(SOURCE_COMMENT_STARTS)) {
            return true;
        }
        // Detached and reparented comments retain their source positions, so this is a superset.
        Position next = unit.getData(SOURCE_COMMENT_STARTS).higherKey(start);
        return next != null && next.isBefore(end);
    }

    private static final ThreadLocal<ArrayDeque<CompilationUnit>> PRINT_SCOPE_UNITS = new ThreadLocal<>();

    /** Establishes the printing pass's unit as the provenance for per-pair lookups. */
    static void beginSourceUnitScope(CompilationUnit unit) {
        var units = PRINT_SCOPE_UNITS.get();
        if (units == null) {
            units = new ArrayDeque<>();
            PRINT_SCOPE_UNITS.set(units);
        }
        units.push(unit);
    }

    /** Ends the printing pass's provenance scope. */
    static void endSourceUnitScope() {
        var units = Objects.requireNonNull(PRINT_SCOPE_UNITS.get());
        units.pop();
        if (units.isEmpty()) {
            PRINT_SCOPE_UNITS.remove();
        }
    }

    /** Assigns opening and trailing comments to the call boundary that prints them. */
    static void normaliseCallCommentOwners(Node root) {
        for (MethodCallExpr method : root.findAll(MethodCallExpr.class)) {
            method.getScope().filter(scope -> !(scope instanceof NodeWithArguments<?>))
                    .ifPresent(scope -> normaliseReceiverDotComments(root, method, scope));
        }
        for (Node owner : root.findAll(Node.class, node -> node instanceof NodeWithArguments<?>)) {
            NodeWithArguments<?> call = (NodeWithArguments<?>) owner;
            if (owner instanceof MethodCallExpr method) {
                normaliseSelectorComments(root, method);
            }
            normaliseChainSuffixComments(root, owner);
            argumentOpening(owner, call).ifPresent(opening -> {
                Position end = call.getArguments().isEmpty() ? argumentClosing(owner, opening)
                        : call.getArgument(0).getBegin().orElseThrow();
                List<Comment> leading = takeCommentsBetween(root, opening, end);
                for (int i = 0; i < leading.size(); i++) {
                    if (!call.getArguments().isEmpty() && i == leading.size() - 1
                            && call.getArgument(0).getComment().isEmpty()) {
                        call.getArgument(0).setComment(leading.get(i));
                    } else {
                        owner.addOrphanComment(leading.get(i));
                    }
                }
            });
            for (int i = 0; i < call.getArguments().size(); i++) {
                Expression argument = call.getArgument(i);
                Optional<Position> end = i + 1 < call.getArguments().size()
                        ? call.getArgument(i + 1).getBegin() : closingAfterArgument(argument);
                if (argument.getEnd().isPresent() && end.isPresent()) {
                    for (Comment comment : takeCommentsBetween(root, argument.getEnd().orElseThrow(), end.orElseThrow())) {
                        owner.addOrphanComment(comment);
                    }
                }
            }
        }
    }

    static List<Comment> takeEndingArgumentComments(Node owner) {
        if (!(owner instanceof NodeWithArguments<?> call)) {
            return List.of();
        }
        if (call.getArguments().isEmpty()) {
            return argumentOpening(owner, call).map(opening ->
                    takeCommentsBetween(owner, opening, argumentClosing(owner, opening))).orElseGet(List::of);
        }
        Expression last = call.getArgument(call.getArguments().size() - 1);
        return last.getEnd().flatMap(start -> closingAfterArgument(last)
                .map(end -> takeCommentsBetween(owner, start, end))).orElseGet(List::of);
    }

    /** Anonymous-body comments must not be owned by the constructor type or argument nodes. */
    static void normaliseAnonymousBodyCommentOwners(Node root) {
        for (ObjectCreationExpr creation : root.findAll(ObjectCreationExpr.class)) {
            if (creation.getAnonymousClassBody().isEmpty() || creation.getEnd().isEmpty()) {
                continue;
            }
            var members = creation.getAnonymousClassBody().orElseThrow();
            Optional<Position> opening = anonymousBodyOpening(creation);
            if (opening.isEmpty()) {
                continue;
            }
            Position end = members.isEmpty() ? creation.getEnd().orElseThrow() : members.get(0).getBegin().orElseThrow();
            for (Comment comment : takeCommentsBetween(root, opening.orElseThrow(), end)) {
                creation.addOrphanComment(comment);
            }
            if (!members.isEmpty()) {
                Position start = members.get(members.size() - 1).getEnd().orElseThrow();
                for (Comment comment : takeCommentsBetween(root, start, creation.getEnd().orElseThrow())) {
                    creation.addOrphanComment(comment);
                }
            }
        }
    }

    static List<Comment> takeAnonymousBodyEndingComments(ObjectCreationExpr creation) {
        var members = creation.getAnonymousClassBody().orElseThrow();
        Optional<Position> start = members.isEmpty() ? anonymousBodyOpening(creation)
                : members.get(members.size() - 1).getEnd();
        return start.flatMap(begin -> creation.getEnd().map(end -> takeCommentsBetween(creation, begin, end)))
                .orElseGet(List::of);
    }

    private static Optional<Position> anonymousBodyOpening(ObjectCreationExpr creation) {
        Optional<Position> closing = creation.getArguments().isEmpty()
                ? argumentOpening(creation, creation).map(opening -> argumentClosing(creation, opening))
                : closingAfterArgument(creation.getArgument(creation.getArguments().size() - 1));
        if (closing.isPresent() && creation.getTokenRange().isPresent()) {
            for (JavaToken token : creation.getTokenRange().orElseThrow()) {
                if (token.getText().equals("{") && token.getRange().isPresent()
                        && token.getRange().orElseThrow().begin.isAfter(closing.orElseThrow())) {
                    return token.getRange().map(range -> range.end);
                }
            }
        }
        return Optional.empty();
    }

    private static void normaliseReceiverDotComments(Node root, MethodCallExpr call, Expression scope) {
        if (scope.getTokenRange().isEmpty()) {
            return;
        }
        JavaToken last = scope.getTokenRange().orElseThrow().getEnd();
        int line = last.getRange().orElseThrow().end.line;
        nextCodeToken(last).filter(token -> token.getText().equals("."))
                .ifPresent(dot -> {
                    List<Comment> comments = takeTokenGap(call, last, dot,
                            token -> requiresGapCapture(token, line));
                    List<Comment> trailing = new ArrayList<>();
                    List<Comment> leading = new ArrayList<>();
                    boolean sameLine = true;
                    for (Comment comment : comments) {
                        sameLine = sameLine && comment.getBegin().orElseThrow().line == line;
                        if (sameLine) {
                            trailing.add(comment);
                        } else {
                            leading.add(comment);
                        }
                    }
                    if (!trailing.isEmpty()) {
                        call.setData(CHAIN_RECEIVER_TRAILING, trailing);
                    }
                    if (!leading.isEmpty()) {
                        call.setData(CHAIN_DOT_PREFIX, leading);
                    }
                });
    }

    static boolean hasReceiverDotComments(MethodCallExpr call) {
        return call.containsData(CHAIN_RECEIVER_TRAILING) || call.containsData(CHAIN_DOT_PREFIX);
    }

    static List<Comment> takeReceiverTrailingComments(MethodCallExpr call) {
        return takeCapturedComments(call, CHAIN_RECEIVER_TRAILING);
    }

    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    private static void normaliseChainSuffixComments(Node root, Node owner) {
        if (owner.getParentNode().orElse(null) instanceof MethodCallExpr parent
                && parent.getScope().orElse(null) == owner && owner.getTokenRange().isPresent()) {
            JavaToken last = owner.getTokenRange().orElseThrow().getEnd();
            nextCodeToken(last).filter(token -> token.getText().equals("."))
                    .ifPresent(dot -> {
                        List<Comment> before = takeTokenGap(root, last, dot);
                        if (!before.isEmpty()) {
                            parent.setData(CHAIN_DOT_PREFIX, before);
                        }
                        nextCodeToken(dot).ifPresent(next -> {
                            List<Comment> suffix = takeTokenGap(root, dot, next,
                                    token -> token.getText().startsWith("//"));
                            if (!suffix.isEmpty()) {
                                parent.setData(CHAIN_DOT_SUFFIX, suffix);
                            }
                        });
                    });
        }
    }

    static List<Comment> takeChainDotSuffix(MethodCallExpr call) {
        return takeCapturedComments(call, CHAIN_DOT_SUFFIX);
    }

    static List<Comment> takeChainDotPrefix(MethodCallExpr call) {
        return takeCapturedComments(call, CHAIN_DOT_PREFIX);
    }

    private static void normaliseSelectorComments(Node root, MethodCallExpr call) {
        var range = call.getName().getTokenRange().orElseThrow();
        previousCodeToken(range.getBegin()).filter(left ->
                        (left.getText().equals(".") && call.getScope().isPresent())
                                || (left.getText().equals(">") && call.getTypeArguments().isPresent()))
                .ifPresent(left -> {
            List<Comment> comments = takeTokenGap(root, left, range.getBegin(),
                    token -> token.getText().startsWith("//"));
            if (!comments.isEmpty()) {
                call.getName().setData(SELECTOR_PREFIX, comments);
            }
        });
        nextCodeToken(range.getEnd()).filter(right -> right.getText().equals("("))
                .ifPresent(right -> {
                    int nameLine = range.getEnd().getRange().orElseThrow().end.line;
                    List<Comment> comments = takeTokenGap(root, range.getEnd(), right,
                            token -> requiresGapCapture(token, nameLine));
                    if (!comments.isEmpty()) {
                        call.getName().setData(SELECTOR_SUFFIX, comments);
                    }
                });
    }

    static List<Comment> takeSelectorPrefix(Node name) {
        return takeCapturedComments(name, SELECTOR_PREFIX);
    }

    static List<Comment> takeSelectorSuffix(Node name) {
        return takeCapturedComments(name, SELECTOR_SUFFIX);
    }

    private static Optional<Position> argumentOpening(Node owner, NodeWithArguments<?> call) {
        if (!call.getArguments().isEmpty()) {
            return call.getArgument(0).getTokenRange().flatMap(range -> previousCodeToken(range.getBegin()))
                    .filter(token -> token.getText().equals("("))
                    .flatMap(JavaToken::getRange).map(range -> range.end);
        }
        Node callee = owner instanceof MethodCallExpr method ? method.getName()
                : owner instanceof ObjectCreationExpr creation ? creation.getType() : owner;
        return callee.getTokenRange().flatMap(range -> {
            var token = range.getEnd().getNextToken();
            while (token.isPresent() && token.orElseThrow().getCategory().isWhitespaceOrComment()) {
                token = token.orElseThrow().getNextToken();
            }
            return token.filter(t -> t.getText().equals("("))
                    .flatMap(JavaToken::getRange).map(tokenRange -> tokenRange.end);
        });
    }

    private static Position argumentClosing(Node owner, Position opening) {
        for (JavaToken token : owner.getTokenRange().orElseThrow()) {
            if (token.getText().equals(")") && token.getRange().isPresent()
                    && token.getRange().orElseThrow().begin.isAfter(opening)) {
                return token.getRange().orElseThrow().begin;
            }
        }
        return opening;
    }

    private static Optional<Position> closingAfterArgument(Expression argument) {
        return argument.getTokenRange().flatMap(range -> {
            var token = range.getEnd().getNextToken();
            while (token.isPresent() && token.orElseThrow().getCategory().isWhitespaceOrComment()) {
                token = token.orElseThrow().getNextToken();
            }
            return token.filter(next -> next.getText().equals(")"))
                    .flatMap(JavaToken::getRange).map(end -> end.begin);
        });
    }

    static Optional<JavaToken> previousCodeToken(JavaToken token) {
        var previous = token.getPreviousToken();
        while (previous.isPresent() && previous.orElseThrow().getCategory().isWhitespaceOrComment()) {
            previous = previous.orElseThrow().getPreviousToken();
        }
        return previous;
    }

    static boolean followsSemicolon(Comment comment) {
        return comment.getTokenRange().flatMap(range -> previousCodeToken(range.getBegin()))
                .filter(token -> token.getText().equals(";")).isPresent();
    }

    /** Keeps comments at operator and branch boundaries outside the nodes to which JavaParser attaches them. */
    static void normaliseOperatorAndIfCommentOwners(Node root) {
        for (ConditionalExpr expression : root.findAll(ConditionalExpr.class)) {
            if (expression.getThenExpr().getTokenRange().isEmpty()
                    || expression.getElseExpr().getTokenRange().isEmpty()) {
                continue;
            }
            JavaToken question = previousCodeToken(expression.getThenExpr().getTokenRange().orElseThrow().getBegin())
                    .orElseThrow();
            JavaToken colon = previousCodeToken(expression.getElseExpr().getTokenRange().orElseThrow().getBegin())
                    .orElseThrow();
            expression.setData(CONDITIONAL_COMMENTS, new ConditionalComments(
                    takeTokenGap(root, expression.getCondition().getTokenRange().orElseThrow().getEnd(), question),
                    takeTokenGap(root, question, expression.getThenExpr().getTokenRange().orElseThrow().getBegin()),
                    takeTokenGap(root, expression.getThenExpr().getTokenRange().orElseThrow().getEnd(), colon),
                    takeTokenGap(root, colon, expression.getElseExpr().getTokenRange().orElseThrow().getBegin())));
        }
        for (BinaryExpr expression : root.findAll(BinaryExpr.class)) {
            if (expression.getLeft().getTokenRange().isEmpty()) {
                continue;
            }
            JavaToken left = expression.getLeft().getTokenRange().orElseThrow().getEnd();
            JavaToken operator = nextCodeToken(left).orElseThrow();
            List<Comment> comments = takeTokenGap(root, left, operator);
            if (!comments.isEmpty()) {
                expression.setData(OPERATOR_SUFFIX, comments);
                InlineBlockComments.addRetainedWidths(
                        rightmostOperand(expression.getLeft()), left.getRange().orElseThrow().end, comments);
            }
        }
        for (IfStmt statement : root.findAll(IfStmt.class)) {
            var conditionTokens = statement.getCondition().getTokenRange();
            if (conditionTokens.isEmpty()) {
                continue;
            }
            JavaToken conditionEnd = conditionTokens.orElseThrow().getEnd();
            captureBeforeClosingParen(root, statement, rightmostOperand(statement.getCondition()), conditionEnd,
                    token -> token.getCategory().isComment());
            JavaToken closer = nextCodeToken(conditionEnd).orElseThrow();
            List<Comment> comments = takeTokenGap(root, closer, nextCodeToken(closer).orElseThrow());
            if (!comments.isEmpty()) {
                statement.setData(OPERATOR_SUFFIX, comments);
            }
            statement.getElseStmt().ifPresent(branch -> captureElseBranchComments(statement, branch));
        }
    }

    private static void captureElseBranchComments(IfStmt statement, Statement branch) {
        Position thenEnd = statement.getThenStmt().getEnd().orElseThrow();
        Position branchStart = branch.getBegin().orElseThrow();
        // The entire gap is within the if statement's source range. Include every comment to keep their order.
        var comments = takeCommentsBetween(statement, thenEnd, /* end= */ branchStart, comment -> true);
        if (comments.isEmpty()) {
            return;
        }
        // BraceEnforcer gives a synthetic block a range. Its first statement still owns the tokens.
        var branchTokens = branch.getTokenRange().or(() -> branch.asBlockStmt().getStatement(0).getTokenRange());
        var keyword = previousCodeToken(branchTokens.orElseThrow().getBegin()).orElseThrow()
                .getRange().orElseThrow();
        int split = 0;
        while (split < comments.size() && comments.get(split).getEnd().orElseThrow().isBefore(keyword.begin)) {
            split++;
        }
        statement.setData(ELSE_BRANCH_COMMENTS, new ElseBranchComments(keyword.end,
                comments.subList(0, split), comments.subList(split, comments.size())));
    }

    static Optional<ElseBranchComments> takeElseBranchComments(IfStmt statement) {
        if (!statement.containsData(ELSE_BRANCH_COMMENTS)) {
            return Optional.empty();
        }
        var comments = statement.getData(ELSE_BRANCH_COMMENTS);
        statement.removeData(ELSE_BRANCH_COMMENTS);
        return Optional.of(comments);
    }

    private static Expression rightmostOperand(Expression expression) {
        while (expression instanceof BinaryExpr binary) {
            expression = binary.getRight();
        }
        return expression;
    }

    static Optional<JavaToken> nextCodeToken(JavaToken token) {
        var next = token.getNextToken();
        while (next.isPresent() && next.orElseThrow().getCategory().isWhitespaceOrComment()) {
            next = next.orElseThrow().getNextToken();
        }
        return next;
    }

    private static List<Comment> takeTokenGap(Node root, JavaToken left, JavaToken right) {
        return takeTokenGap(root, left, right, token -> token.getCategory().isComment());
    }

    // Same-line block comments use the inline printer unless the gap needs its own layout.
    private static boolean requiresGapCapture(JavaToken token, int leftLine) {
        return token.getCategory().isComment() && (token.getText().startsWith("//")
                || token.getRange().orElseThrow().begin.line != leftLine
                || token.getRange().orElseThrow().end.line != leftLine);
    }

    private static List<Comment> takeTokenGap(Node root, JavaToken left, JavaToken right, Predicate<JavaToken> capture) {
        var token = left.getNextToken();
        while (token.isPresent() && token.orElseThrow().getRange().isPresent()
                && token.orElseThrow().getRange().orElseThrow().begin.isBefore(right.getRange().orElseThrow().begin)) {
            if (capture.test(token.orElseThrow())) {
                return takeCommentsBetween(root, left.getRange().orElseThrow().end, right.getRange().orElseThrow().begin);
            }
            token = token.orElseThrow().getNextToken();
        }
        return List.of();
    }

    static boolean hasOperatorSuffix(Node node) {
        return node.containsData(OPERATOR_SUFFIX);
    }

    static boolean operatorSuffixBreaksLine(Node node) {
        if (!(node instanceof BinaryExpr expression) || !node.containsData(OPERATOR_SUFFIX)) {
            return false;
        }
        int leftLine = expression.getLeft().getEnd().orElseThrow().line;
        return node.getData(OPERATOR_SUFFIX).stream().anyMatch(comment -> comment instanceof LineComment
                || comment.getBegin().orElseThrow().line != leftLine
                || comment.getEnd().orElseThrow().line != leftLine);
    }

    static List<Comment> takeOperatorSuffix(Node node) {
        return takeCapturedComments(node, OPERATOR_SUFFIX);
    }

    static ConditionalComments takeConditionalComments(ConditionalExpr expression) {
        if (!expression.containsData(CONDITIONAL_COMMENTS)) {
            return new ConditionalComments(List.of(), List.of(), List.of(), List.of());
        }
        ConditionalComments comments = expression.getData(CONDITIONAL_COMMENTS);
        expression.removeData(CONDITIONAL_COMMENTS);
        return comments;
    }

    static Optional<Position> commaBeforeArgument(Expression argument) {
        return argument.getTokenRange().flatMap(range -> previousCodeToken(range.getBegin()))
                .filter(token -> token.getText().equals(","))
                .flatMap(JavaToken::getRange).map(range -> range.end);
    }

    static boolean hasCommentInside(Node node) {
        return node.getTokenRange().map(range -> {
            for (JavaToken token : range) {
                if (token.getCategory().isComment()) {
                    return true;
                }
            }
            return false;
        }).orElse(false);
    }

    /** Keeps comments between empty formal parameter delimiters away from the type and name. */
    static void normaliseEmptyFormalParameterComments(Node root) {
        for (var declaration : root.findAll(CallableDeclaration.class)) {
            if (!declaration.getParameters().isEmpty() || declaration.getReceiverParameter().isPresent()
                    || declaration.getName().getTokenRange().isEmpty()) {
                continue;
            }
            nextCodeToken(declaration.getName().getTokenRange().orElseThrow().getEnd())
                    .filter(token -> token.getText().equals("("))
                    .ifPresent(open -> captureBeforeClosingParen(root, declaration, declaration, open,
                            token -> token.getCategory().isComment()));
        }
    }

    static boolean hasBeforeClosingParenComments(Node owner) {
        return owner.containsData(BEFORE_CLOSING_PAREN);
    }

    static List<Comment> takeBeforeClosingParenComments(Node owner) {
        return takeCapturedComments(owner, BEFORE_CLOSING_PAREN);
    }

    private static void captureBeforeClosingParen(Node root, Node owner, Node widthAnchor, JavaToken left,
            Predicate<JavaToken> capture) {
        nextCodeToken(left).filter(right -> right.getText().equals(")")).ifPresent(right -> {
            List<Comment> comments = takeTokenGap(root, left, right, capture);
            if (!comments.isEmpty()) {
                owner.setData(BEFORE_CLOSING_PAREN, comments);
                InlineBlockComments.addRetainedWidths(widthAnchor, left.getRange().orElseThrow().end, comments);
            }
        });
    }

    /** Preserves comments within annotations and between an annotation and the next token. */
    static void normaliseAnnotationCommentOwners(Node root) {
        for (AnnotationExpr annotation : root.findAll(AnnotationExpr.class)) {
            if (annotation instanceof NormalAnnotationExpr normal && !normal.getPairs().isEmpty()) {
                captureAnnotationEnding(root, annotation, normal.getPairs().get(normal.getPairs().size() - 1));
            } else if (annotation instanceof SingleMemberAnnotationExpr single) {
                captureAnnotationEnding(root, annotation, single.getMemberValue());
            }
            Node parent = annotation.getParentNode().orElse(null);
            if (!(parent instanceof NodeWithAnnotations<?>) || annotation.getEnd().isEmpty()) {
                continue;
            }
            for (Comment comment : takeAnnotationSuffixComments(root, parent, annotation)) {
                parent.addOrphanComment(comment);
            }
        }
    }

    private static void captureAnnotationEnding(Node root, AnnotationExpr annotation, Node value) {
        value.getTokenRange().ifPresent(range -> {
            JavaToken valueEnd = range.getEnd();
            int valueLine = valueEnd.getRange().orElseThrow().end.line;
            captureBeforeClosingParen(root, annotation, value, valueEnd,
                    token -> requiresGapCapture(token, valueLine));
        });
    }

    static List<Comment> takeAnnotationSuffixComments(AnnotationExpr annotation) {
        Node parent = annotation.getParentNode().orElse(null);
        if (!(parent instanceof NodeWithAnnotations<?>) || annotation.getEnd().isEmpty()) {
            return List.of();
        }
        return takeAnnotationSuffixComments(parent, parent, annotation);
    }

    private static List<Comment> takeAnnotationSuffixComments(Node root, Node parent, AnnotationExpr annotation) {
        // JavaParser can attach Javadoc in this gap to the declaration's type or name.
        return followingCodePosition(annotation)
                .map(end -> takeCommentsBetween(root, annotation.getEnd().orElseThrow(), end,
                        comment -> isLineOrBlock(comment)
                                || (comment.isJavadocComment() && isDeclarationAnnotation(parent, annotation))))
                .orElseGet(List::of);
    }

    private static boolean isDeclarationAnnotation(Node parent, AnnotationExpr annotation) {
        if (parent instanceof MethodDeclaration method) {
            return !isInlineMethodAnnotation(method, annotation);
        }
        return parent instanceof BodyDeclaration<?> || parent instanceof PackageDeclaration || parent instanceof ModuleDeclaration;
    }

    static boolean isInlineMethodAnnotation(MethodDeclaration method, AnnotationExpr annotation) {
        return method.getModifiers().getFirst().flatMap(Node::getBegin)
                .flatMap(modifier -> annotation.getBegin().map(begin -> begin.isAfter(modifier)))
                .orElse(false);
    }

    private static Optional<Position> followingCodePosition(Node node) {
        if (node.getTokenRange().isEmpty()) {
            return Optional.empty();
        }
        var token = node.getTokenRange().orElseThrow().getEnd().getNextToken();
        while (token.isPresent() && token.orElseThrow().getCategory().isWhitespaceOrComment()) {
            token = token.orElseThrow().getNextToken();
        }
        return token.flatMap(JavaToken::getRange).map(range -> range.begin);
    }

    static List<Comment> takeCommentsBeforeModifier(Node modifier) {
        Node parent = modifier.getParentNode().orElse(null);
        if (!(parent instanceof NodeWithAnnotations<?> annotated) || annotated.getAnnotations().isEmpty()
                || modifier.getBegin().isEmpty()) {
            return List.of();
        }
        return annotated.getAnnotations().stream().filter(annotation -> annotation.getEnd().isPresent()
                        && annotation.getEnd().orElseThrow().isBefore(modifier.getBegin().orElseThrow()))
                .map(annotation -> annotation.getEnd().orElseThrow()).max(Position::compareTo)
                .map(end -> takeCommentsBetween(parent, end, modifier.getBegin().orElseThrow()))
                .orElseGet(List::of);
    }

    /** Keeps case suffixes beside their label or last statement and final comments inside the switch. */
    static void normaliseSwitchEntryComments(Node root) {
        captureCaseSuffixes(root);
        for (SwitchStmt statement : root.findAll(SwitchStmt.class)) {
            normaliseFinalSwitchEntryComments(root, statement, statement.getEntries());
        }
        for (SwitchExpr expression : root.findAll(SwitchExpr.class)) {
            normaliseFinalSwitchEntryComments(root, expression, expression.getEntries());
        }
    }

    private static void normaliseFinalSwitchEntryComments(Node root, Node owner, NodeList<SwitchEntry> entries) {
        if (entries.isEmpty() || owner.getEnd().isEmpty()) {
            return;
        }
        var last = entries.get(entries.size() - 1);
        Optional<Position> start = last.getStatements().isEmpty() ? last.getEnd()
                : last.getStatements().get(last.getStatements().size() - 1).getEnd();
        if (start.isPresent()) {
            for (Comment comment : takeCommentsBetween(root, start.orElseThrow(), owner.getEnd().orElseThrow(),
                    comment -> true)) {
                last.addOrphanComment(comment);
            }
        }
    }

    private static void captureCaseSuffixes(Node root) {
        if (root.findData(SOURCE_COMMENT_STARTS).map(Map::isEmpty).orElse(false)) {
            return;
        }
        List<SwitchEntry> entries = root.findAll(SwitchEntry.class,
                candidate -> candidate.getType() == SwitchEntry.Type.STATEMENT_GROUP);
        if (entries.isEmpty()) {
            return;
        }
        Map<Position, Comment> byPosition = new HashMap<>();
        for (Comment comment : root.getAllContainedComments()) {
            comment.getBegin().ifPresent(begin -> byPosition.put(begin, comment));
        }
        Set<Position> captured = new HashSet<>();
        for (SwitchEntry entry : entries) {
            caseLabelColon(entry).ifPresent(colon -> {
                List<Comment> suffix = sameLineSuffix(colon, byPosition);
                if (!suffix.isEmpty() && suffix.stream().allMatch(CommentUtils::isLineOrBlock)) {
                    Position colonEnd = colon.getRange().orElseThrow().end;
                    boolean followsLabelComment = entry.getBegin()
                            .map(begin -> sourceGapMayContainComments(entry, begin, colonEnd)).orElse(false);
                    entry.setData(CASE_LABEL_SUFFIX, new CaseLabelSuffix(suffix, followsLabelComment));
                    suffix.forEach(comment -> captured.add(comment.getBegin().orElseThrow()));
                }
            });
        }
        // JavaParser can attach these comments to the label expression, a nested node or the next entry.
        removeCommentOwnersAtPositions(root, captured);
    }

    private static Optional<JavaToken> caseLabelColon(SwitchEntry entry) {
        var statements = entry.getStatements();
        var delimiter = statements.isEmpty() ? entry.getTokenRange().map(range -> range.getEnd())
                : statements.get(0).getTokenRange().flatMap(range -> previousCodeToken(range.getBegin()));
        return delimiter.filter(token -> token.getText().equals(":") && token.getRange().isPresent());
    }

    /** Returns the same-line comment group only if it ends in a line comment. */
    private static List<Comment> sameLineSuffix(JavaToken left, Map<Position, Comment> byPosition) {
        int line = left.getRange().orElseThrow().end.line;
        List<Comment> comments = new ArrayList<>();
        var token = left.getNextToken();
        while (token.isPresent()) {
            JavaToken next = token.orElseThrow();
            token = next.getNextToken();
            if (next.getCategory().isWhitespaceButNotEndOfLine()) {
                continue;
            }
            if (!next.getCategory().isComment() || next.getRange().isEmpty()
                    || next.getRange().orElseThrow().end.line != line) {
                break;
            }
            Comment comment = byPosition.get(next.getRange().orElseThrow().begin);
            if (comment == null) {
                break;
            }
            comments.add(comment);
            if (comment instanceof LineComment) {
                return comments;
            }
        }
        return List.of();
    }

    static Optional<CaseLabelSuffix> takeCaseLabelSuffix(SwitchEntry entry) {
        var suffix = entry.findData(CASE_LABEL_SUFFIX);
        entry.removeData(CASE_LABEL_SUFFIX);
        return suffix;
    }

    /** A comment after a grouped operand belongs after its closing parenthesis. */
    static void normaliseEnclosedExpressionSuffixComments(Node root) {
        for (EnclosedExpr enclosed : root.findAll(EnclosedExpr.class)) {
            if (enclosed.getComment().isPresent() || enclosed.getEnd().isEmpty()) {
                continue;
            }
            Position end = enclosed.getEnd().orElseThrow();
            enclosed.getAllContainedComments().stream()
                    .filter(comment -> comment instanceof LineComment && comment.getBegin().isPresent()
                            && comment.getBegin().orElseThrow().line == end.line
                            && comment.getBegin().orElseThrow().isAfter(end))
                    .findFirst().ifPresent(comment -> {
                        removeMirroredCommentOwners(enclosed, comment);
                        enclosed.setComment(comment);
                    });
        }
    }

    /** Returns whether the source has a blank line before {@code node} or, if it has any, its leading comments. */
    static boolean hasSourceBlankLineBefore(Node node, Node previous) {
        // Most neighbours are on adjacent lines, so check that before looking for comments.
        return hasRoomForBlankLine(previous, node)
                && hasSourceBlankLineBetween(previous, firstPrintedAfter(previous, node));
    }

    private static boolean hasRoomForBlankLine(Node left, Node right) {
        return left.getEnd().isPresent() && right.getBegin().isPresent()
                && right.getBegin().orElseThrow().line > left.getEnd().orElseThrow().line + 1;
    }

    /**
     * Returns the leading comment of {@code current} that prints first after {@code previous}, or
     * {@code current} when none does. A comment that {@code previous} has already printed, such as a
     * suffix beside its semicolon, is no longer attached and does not count.
     */
    static Node firstPrintedAfter(Node previous, Node current) {
        Position start = previous.getEnd().orElseThrow();
        Position end = current.getBegin().orElseThrow();
        if (!scopedGapMayContainComments(start, end)) {
            return current;
        }
        List<Comment> leading = new ArrayList<>(
                current.getParentNode().map(Node::getOrphanComments).orElseGet(List::of));
        current.getComment().ifPresent(leading::add);
        return leading.stream()
                .filter(comment -> comment.getBegin()
                        .filter(begin -> begin.isAfter(start) && begin.isBefore(end)).isPresent())
                .min(Comparator.comparing(comment -> comment.getBegin().orElseThrow()))
                .map(Node.class::cast)
                .orElse(current);
    }

    /**
     * Returns whether a source line between two nodes holds only whitespace. The walk reads tokens
     * because a line that holds only a comment or a stray {@code ;} is not blank.
     */
    static boolean hasSourceBlankLineBetween(Node left, Node right) {
        if (!hasRoomForBlankLine(left, right)) {
            return false;
        }
        Position end = right.getBegin().orElseThrow();
        boolean lineIsBlank = false;
        var token = left.getTokenRange().flatMap(range -> range.getEnd().getNextToken());
        while (token.flatMap(JavaToken::getRange).filter(range -> range.begin.isBefore(end)).isPresent()) {
            JavaToken next = token.orElseThrow();
            if (next.getCategory().isEndOfLine()) {
                if (lineIsBlank) {
                    return true;
                }
                lineIsBlank = true;
            } else if (!next.getCategory().isWhitespace()) {
                lineIsBlank = false;
            }
            token = next.getNextToken();
        }
        return false;
    }

    /**
     * Returns true when {@code trailing}, the comments after {@code node}'s semicolon, print before
     * the statement instead of after it: not a switch arrow's statement, nothing else to print
     * inside it, and no block comment among them.
     */
    static boolean printsSemicolonSuffixBeforeStatement(Node node, List<Comment> trailing) {
        boolean arrow = node.getParentNode().filter(SwitchEntry.class::isInstance)
                .map(SwitchEntry.class::cast)
                .map(entry -> entry.getType() != SwitchEntry.Type.STATEMENT_GROUP)
                .orElse(false);
        return !arrow && !hasCommentInside(node) && trailing.stream().noneMatch(BlockComment.class::isInstance);
    }

    /** Returns true when a lambda node owns a line/block comment. */
    static boolean hasAnyLineOrBlockCommentOnLambda(Node node) {
        if (!(node instanceof LambdaExpr)) {
            return false;
        }
        Optional<Comment> c = node.getComment();
        if (c.isEmpty()) {
            return false;
        }
        Comment comment = c.get();
        return comment instanceof LineComment || comment instanceof BlockComment;
    }

    /** Whether a pattern holds a line comment outside the component list of a record pattern. */
    static boolean isLineCommentedPattern(Node node) {
        if (!(node instanceof ComponentPatternExpr)) {
            return false;
        }
        Node head = node instanceof RecordPatternExpr recordPattern ? recordPattern.getType() : node;
        List<Comment> comments = new ArrayList<>(head.getAllContainedComments());
        head.getComment().ifPresent(comments::add);
        node.getComment().ifPresent(comments::add);
        return comments.stream().flatMap(comment -> commentsSharingHost(comment).stream())
                .anyMatch(LineComment.class::isInstance);
    }

    /** Returns true when a node's direct comment is line/block style. */
    static boolean hasLineOrBlockComment(Node node) {
        Optional<Comment> c = node.getComment();
        if (c.isEmpty()) {
            return false;
        }
        Comment comment = c.get();
        return comment instanceof LineComment || comment instanceof BlockComment;
    }

    /** Returns true for line/block comments that contain only whitespace. */
    static boolean isEmptyLineOrBlockComment(Comment comment) {
        return (comment instanceof LineComment || comment instanceof BlockComment)
                && comment.getContent().trim().isEmpty();
    }

    /** Returns first line/block comment that would print before an expression. */
    static Optional<Comment> firstLineOrBlockCommentPrintedBeforeExpression(Expression expression) {
        if (expression.getRange().isEmpty()) {
            return Optional.empty();
        }
        int expressionBeginLine = expression.getRange().get().begin.line;
        int expressionBeginColumn = expression.getRange().get().begin.column;
        List<Comment> comments = new ArrayList<>();
        expression.getComment().ifPresent(comments::add);
        comments.addAll(expression.getAllContainedComments());
        return comments.stream()
                .filter(comment -> isCommentBeforeExpression(comment, expressionBeginLine, expressionBeginColumn))
                .min(
                        Comparator.comparingInt(
                                        (Comment comment) ->
                                                comment.getRange().map(r -> r.begin.line).orElse(Integer.MAX_VALUE))
                                .thenComparingInt(
                                        comment ->
                                                comment.getRange().map(r -> r.begin.column).orElse(Integer.MAX_VALUE)));
    }

    /** Returns true when comment starts before expression source position. */
    private static boolean isCommentBeforeExpression(Comment comment, int expressionBeginLine, int expressionBeginColumn) {
        if (!isLineOrBlock(comment) || comment.getRange().isEmpty()) {
            return false;
        }
        int commentBeginLine = comment.getRange().get().begin.line;
        if (commentBeginLine < expressionBeginLine) {
            return true;
        }
        if (commentBeginLine > expressionBeginLine) {
            return false;
        }
        return comment.getRange().get().end.column < expressionBeginColumn;
    }

    /** Returns true when node or descendants contain a line/block comment. */
    static boolean hasAnyLineOrBlockComment(Node node) {
        // Not getAllContainedComments: it copies every comment once per ancestor before the
        // first one can be looked at.
        if (node.getComment().isPresent() && isLineOrBlock(node.getComment().get())) {
            return true;
        }
        for (Comment orphan : node.getOrphanComments()) {
            if (isLineOrBlock(orphan)) {
                return true;
            }
        }
        for (Node child : node.getChildNodes()) {
            if (hasAnyLineOrBlockComment(child)) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when there is a comment between two sibling nodes by range. */
    static boolean hasCommentBetweenNodes(Node previous, Node current) {
        if (previous.getRange().isEmpty() || current.getRange().isEmpty()) {
            return false;
        }
        Position start = previous.getRange().orElseThrow().end;
        Position end = current.getRange().orElseThrow().begin;
        return switch (walkCommentGap(previous, current, start, end)) {
            case COMMENT_FOUND -> true;
            case GAP_CLEAR -> false;
            case INCONCLUSIVE -> parentHasCommentInGap(current, start, end);
        };
    }

    private enum GapResult {
        COMMENT_FOUND,
        GAP_CLEAR,
        INCONCLUSIVE
    }

    @SuppressWarnings({IDENTITY_COMPARISON, PMD_IDENTITY_COMPARISON})
    private static GapResult walkCommentGap(Node previous, Node current, Position start, Position end) {
        if (previous.getTokenRange().isEmpty()) {
            return GapResult.INCONCLUSIVE;
        }
        JavaToken prior = previous.getTokenRange().orElseThrow().getEnd();
        boolean continuous = prior.getRange().map(range -> range.end.equals(start)).orElse(false);
        Optional<JavaToken> currentBegin = current.getTokenRange().map(TokenRange::getBegin);
        var token = prior.getNextToken();
        while (token.isPresent()) {
            JavaToken next = token.orElseThrow();
            var range = next.getRange();
            if (range.isEmpty()) {
                return GapResult.INCONCLUSIVE;
            }
            // Broken links or spans rule out a clear gap. Keep looking for positive evidence.
            continuous = continuous && next.getPreviousToken().orElse(null) == prior && tokensAdjacent(prior, next);
            Position begin = range.orElseThrow().begin;
            if (!begin.isBefore(end)) {
                // Stop before checking the boundary token. A same-span replacement can hide
                // a source comment, so even an exact landing needs the indexed inventory.
                if (continuous && begin.equals(end) && next == currentBegin.orElse(null)
                        && !scopedGapMayContainComments(start, end)) {
                    return GapResult.GAP_CLEAR;
                }
                return GapResult.INCONCLUSIVE;
            }
            if (next.getCategory().isComment()) {
                return GapResult.COMMENT_FOUND;
            }
            prior = next;
            token = next.getNextToken();
        }
        return GapResult.INCONCLUSIVE;
    }

    private static boolean parentHasCommentInGap(Node current, Position start, Position end) {
        Optional<Node> parent = current.getParentNode();
        if (parent.isEmpty()) {
            return false;
        }
        for (Comment comment : parent.get().getAllContainedComments()) {
            if (comment.getRange().isEmpty()) {
                continue;
            }
            if (comment.getRange().orElseThrow().begin.isAfter(start)
                    && comment.getRange().orElseThrow().end.isBefore(end)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when {@code b} directly follows {@code a} in the source: it starts exactly one
     * character after {@code a} ends on the same line, or starts the next line at column 1
     * when {@code a} is the line terminator. Anything else leaves the span between them
     * unproven - a token missing between them, for example one removed through the public
     * {@code deleteToken} API, or absent, shifted or overlapping coordinates - and only
     * the parent scan can judge it.
     */
    private static boolean tokensAdjacent(JavaToken a, JavaToken b) {
        var aRange = a.getRange();
        var bRange = b.getRange();
        if (aRange.isEmpty() || bRange.isEmpty()) {
            return false;
        }
        Position aEnd = aRange.orElseThrow().end;
        Position bBegin = bRange.orElseThrow().begin;
        if (bBegin.line == aEnd.line) {
            return bBegin.column == aEnd.column + 1;
        }
        return bBegin.line == aEnd.line + 1
                && bBegin.column == 1
                && a.getCategory().isEndOfLine();
    }

    /**
     * Returns true when a node has a line/block comment lexically before its start.
     *
     * <p>Line/block comments on nodes printed immediately after {@code =} or {@code ->} without a line
     * break can be re-attached to a different AST node on the next parse — use a continuation line
     * before printing such nodes.
     */
    static boolean hasLeadingLineOrBlockComment(Node node) {
        Optional<Comment> c = node.getComment();
        if (c.isEmpty() || node.getRange().isEmpty() || c.get().getRange().isEmpty()) {
            return false;
        }
        Comment comment = c.get();
        if (!(comment instanceof LineComment || comment instanceof BlockComment)) {
            return false;
        }
        int commentLine = comment.getRange().get().begin.line;
        int nodeLine = node.getRange().get().begin.line;
        if (commentLine < nodeLine) {
            return true;
        }
        if (commentLine > nodeLine) {
            return false;
        }
        int commentEndColumn = comment.getRange().get().end.column;
        int nodeBeginColumn = node.getRange().get().begin.column;
        return commentEndColumn < nodeBeginColumn;
    }

    /** Returns true when a node has a same-line trailing line/block comment. */
    static boolean hasTrailingLineOrBlockComment(Node node) {
        Optional<Comment> c = node.getComment();
        if (c.isEmpty() || node.getRange().isEmpty() || c.get().getRange().isEmpty()) {
            return false;
        }
        Comment comment = c.get();
        if (!(comment instanceof LineComment || comment instanceof BlockComment)) {
            return false;
        }
        int commentLine = comment.getRange().get().begin.line;
        int nodeLine = node.getRange().get().end.line;
        if (commentLine != nodeLine) {
            return false;
        }
        int commentBeginColumn = comment.getRange().get().begin.column;
        int nodeEndColumn = node.getRange().get().end.column;
        return commentBeginColumn > nodeEndColumn;
    }

    /** Returns true when any operand has a leading line/block comment. */
    static boolean anyOperandHasLeadingLineOrBlockComment(List<Expression> parts) {
        for (Expression p : parts) {
            if (hasLeadingLineOrBlockComment(p)) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when any operand has a trailing line/block comment. */
    static boolean anyOperandHasTrailingLineOrBlockComment(List<Expression> parts) {
        for (Expression p : parts) {
            if (hasTrailingLineOrBlockComment(p)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Extracts misplaced orphan line comments from before a type name token.
     *
     * <p>JavaParser sometimes attaches a line comment that lexically follows {@code extends Type {}}
     * as an orphan <em>before</em> the type's simple name (between {@code class} and the name).
     * Relocate those comments into the type body so they are not printed twice and idempotency holds.
     */
    static List<Comment> extractLineCommentsMisplacedBeforeTypeName(ClassOrInterfaceDeclaration n) {
        if (n.getName().getRange().isEmpty()) {
            return List.of();
        }
        int nameLine = n.getName().getRange().get().begin.line;
        int nameCol = n.getName().getRange().get().begin.column;
        List<Comment> out = new ArrayList<>();
        for (Comment c : new ArrayList<>(n.getOrphanComments())) {
            if (!(c instanceof LineComment)) {
                continue;
            }
            if (c.getRange().isEmpty()) {
                continue;
            }
            int cl = c.getRange().get().begin.line;
            int cc = c.getRange().get().begin.column;
            if (cl == nameLine && cc < nameCol) {
                c.remove();
                out.add(c);
            }
        }
        out.sort(
                Comparator.comparingInt((Comment c) -> c.getRange().orElseThrow().begin.line)
                        .thenComparingInt(c -> c.getRange().orElseThrow().begin.column));
        return out;
    }

    /**
     * Extracts orphan line comments on the type-name line, keeping one copy per distinct comment
     * text (rightmost wins), and strips the whole line's line-comment orphans.
     */
    static List<Comment> extractAndDedupeLineCommentsOnTypeNameLine(ClassOrInterfaceDeclaration n) {
        if (n.getName().getRange().isEmpty()) {
            return List.of();
        }
        int headerLine = n.getName().getRange().get().begin.line;
        List<LineComment> candidates = new ArrayList<>();
        for (Comment c : new ArrayList<>(n.getOrphanComments())) {
            if (c instanceof LineComment lc
                    && c.getRange().isPresent()
                    && c.getRange().get().begin.line == headerLine) {
                c.remove();
                candidates.add(lc);
            }
        }
        candidates.sort(Comparator.comparingInt(c -> c.getRange().orElseThrow().begin.column));
        Map<String, LineComment> uniqueByContent = new LinkedHashMap<>();
        for (LineComment lc : candidates) {
            uniqueByContent.put(lc.getContent(), lc);
        }
        List<Comment> out = new ArrayList<>(uniqueByContent.values());
        out.sort(Comparator.comparingInt(c -> c.getRange().orElseThrow().begin.column));
        return out;
    }

    /** Returns a comment candidate that should be hoisted before wrapped call arguments. */
    static Optional<Comment> hoistableArgumentComment(MethodCallExpr mc) {
        if (mc.getArguments().size() != SINGLE_ARGUMENT_COUNT) {
            return Optional.empty();
        }
        Expression only = mc.getArguments().get(0);
        if (mc.getOrphanComments().stream().anyMatch(comment -> comment.getBegin().isPresent()
                && only.getBegin().isPresent()
                && comment.getBegin().orElseThrow().isBefore(only.getBegin().orElseThrow()))) {
            return Optional.empty();
        }
        if (only instanceof LambdaExpr || hasTrailingLineOrBlockComment(only)) {
            return Optional.empty();
        }
        if (hasLineOrBlockComment(only)) {
            return only.getComment().filter(comment -> isBeforeArgumentOpening(mc, comment));
        }
        return firstLineOrBlockCommentPrintedBeforeExpression(only)
                .filter(comment -> isBeforeArgumentOpening(mc, comment));
    }

    private static boolean isBeforeArgumentOpening(MethodCallExpr call, Comment comment) {
        return comment.getBegin().isEmpty() || argumentOpening(call, call).isEmpty()
                || comment.getBegin().orElseThrow().isBefore(argumentOpening(call, call).orElseThrow());
    }

    /** Returns a base comment suitable for hoisting on wrapped method chains. */
    static Optional<Comment> hoistableWrappedChainBaseComment(Expression base) {
        Optional<Comment> comment = base.getComment();
        if (comment.isPresent() && isEmptyLineOrBlockComment(comment.get())) {
            return comment;
        }
        return Optional.empty();
    }

    /**
     * Returns true when any part of a call chain contains line/block comments. {@code calls} is
     * the chain innermost first, as chainInOrder builds it, and is never empty.
     */
    static boolean chainHasLineOrBlockComments(List<MethodCallExpr> calls) {
        for (MethodCallExpr mc : calls) {
            if (hasReceiverDotComments(mc) || mc.containsData(CHAIN_DOT_SUFFIX)
                    || mc.getName().containsData(SELECTOR_PREFIX) || mc.getName().containsData(SELECTOR_SUFFIX)) {
                return true;
            }
        }
        MethodCallExpr outermost = calls.get(calls.size() - 1);
        CompilationUnit unit = outermost.findCompilationUnit().orElse(null);
        if (unit != null && unit.containsData(SOURCE_COMMENT_STARTS)
                && unit.getData(SOURCE_COMMENT_STARTS).isEmpty()) {
            // The unit index holds every source comment position, so an empty index proves
            // that nothing can be attached anywhere in the chain, wherever normalization
            // moved it. Node.findData only checks the node itself, so go via the unit.
            return false;
        }
        // The outermost call's subtree contains the base, every inner call and every selector
        // name, so one ownership search replaces re-walking each link's ever-growing prefix.
        // A source-position window is not sound: a comment before an enclosing '(' can be
        // attached inside the chain while sitting outside the chain's token span.
        return hasAnyLineOrBlockComment(outermost);
    }

    /** Returns true when any argument is a lambda with a block body. */
    static boolean hasBlockLambdaArgument(NodeList<? extends Expression> args) {
        for (Expression expression : args) {
            if (expression instanceof LambdaExpr lambda && lambda.getBody() instanceof BlockStmt) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when comment is either line or block style. */
    private static boolean isLineOrBlock(Comment comment) {
        return comment instanceof LineComment || comment instanceof BlockComment;
    }
}
