package io.princeofspace.internal;

import com.github.javaparser.JavaToken;
import com.github.javaparser.Position;
import com.github.javaparser.Range;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.TokenRange;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.comments.LineComment;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.Statement;
import io.princeofspace.ChildReadCountingArray;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.testing.CountingBinaryExpr;
import io.princeofspace.testing.CountingBlockStmt;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("PMD.AvoidDuplicateLiterals")
class CommentUtilsTest {

    @Test
    void hasLineOrBlockComment_trueWhenNodeOwnsLineComment() {
        NameExpr expr = expr("value", 3, 10, 3, 14);
        LineComment comment = lineComment(" owner ", 3, 2, 3, 8);
        expr.setComment(comment);

        assertThat(CommentUtils.hasLineOrBlockComment(expr)).isTrue();
    }

    @Test
    void hasLeadingLineOrBlockComment_trueWhenCommentIsBeforeNodeStart() {
        NameExpr expr = expr("value", 5, 12, 5, 16);
        LineComment comment = lineComment(" lead ", 5, 2, 5, 9);
        expr.setComment(comment);

        assertThat(CommentUtils.hasLeadingLineOrBlockComment(expr)).isTrue();
        assertThat(CommentUtils.hasTrailingLineOrBlockComment(expr)).isFalse();
    }

    @Test
    void hasTrailingLineOrBlockComment_trueWhenCommentSharesLineAfterNode() {
        NameExpr expr = expr("value", 6, 4, 6, 8);
        LineComment comment = lineComment(" trail ", 6, 12, 6, 20);
        expr.setComment(comment);

        assertThat(CommentUtils.hasTrailingLineOrBlockComment(expr)).isTrue();
        assertThat(CommentUtils.hasLeadingLineOrBlockComment(expr)).isFalse();
    }

    @Test
    void firstLineOrBlockCommentPrintedBeforeExpression_returnsOwnedCommentWhenBeforeExpression() {
        NameExpr expr = expr("value", 10, 8, 10, 12);
        LineComment comment = lineComment(" first ", 9, 2, 9, 9);
        expr.setComment(comment);

        assertThat(CommentUtils.firstLineOrBlockCommentPrintedBeforeExpression(expr)).contains(comment);
    }

    @Test
    void firstPrintedAfter_returnsLeadingComment() {
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1;\n\n // keep spacing\n int b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);

        assertThat(CommentUtils.firstPrintedAfter(first, second)).isSameAs(second.getComment().orElseThrow());
    }

    @Test
    void hasAnyLineOrBlockCommentOnLambda_falseForNonLambdaNode() {
        NameExpr expr = expr("value", 2, 1, 2, 5);
        expr.setComment(lineComment(" c ", 1, 1, 1, 4));

        assertThat(CommentUtils.hasAnyLineOrBlockCommentOnLambda(expr)).isFalse();
    }

    @Test
    void hasAnyLineOrBlockCommentOnLambda_trueWhenLambdaOwnsLineComment() {
        LambdaExpr lambda = (LambdaExpr) StaticJavaParser.parseExpression("x -> x + 1");
        lambda.setComment(lineComment(" lambda ", 1, 1, 1, 9));

        assertThat(CommentUtils.hasAnyLineOrBlockCommentOnLambda(lambda)).isTrue();
    }

    @Test
    void hasCommentBetweenNodes_trueWhenSiblingGapContainsComment() {
        ClassOrInterfaceDeclaration type =
                StaticJavaParser.parse("class T {\n  int a;\n  // spacer\n  int b;\n}\n").getClassByName("T").orElseThrow();
        var first = type.getMembers().get(0);
        var second = type.getMembers().get(1);

        assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isTrue();
    }

    @Test
    void hasCommentBetweenNodes_trueWhenBlockCommentBetweenParsedSiblings() {
        ClassOrInterfaceDeclaration type = StaticJavaParser.parse(
                        "class T {\n  int a;\n  /* spacer */\n  int b;\n}\n")
                .getClassByName("T")
                .orElseThrow();
        var first = type.getMembers().get(0);
        var second = type.getMembers().get(1);

        assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isTrue();
    }

    @Test
    void hasCommentBetweenNodes_falseWhenNoCommentInGap() {
        // The trailing comment belongs to the gap after b, not to the a-b pair. The
        // indexed scope makes the covered negative run with an eligible inventory.
        CompilationUnit unit = StaticJavaParser.parse(
                "class T {\n  int a;\n\n  int b;\n  // tail\n  int c;\n}\n");
        ClassOrInterfaceDeclaration type = unit.getClassByName("T").orElseThrow();
        var first = type.getMembers().get(0);
        var second = type.getMembers().get(1);

        assertInIndexedScope(unit, first, second, false);
    }

    @Test
    void hasCommentBetweenNodes_falseWhenParsedSiblingsAdjacent() {
        CompilationUnit unit = StaticJavaParser.parse("class T { int a;int b; }\n");
        ClassOrInterfaceDeclaration type = unit.getClassByName("T").orElseThrow();
        var first = type.getMembers().get(0);
        var second = type.getMembers().get(1);

        assertInIndexedScope(unit, first, second, false);
    }

    @Test
    void hasCommentBetweenNodes_parentScanFindsCommentWhenTokenRangesMissing() {
        // Synthetic statements carry hand-set ranges but no token data (as with range-copying
        // wrappers); the parent-subtree scan must still decide the answer.
        BlockStmt block = StaticJavaParser.parseBlock("{\n  int a = 1;\n  // spacer\n  int b = 2;\n}\n");
        Statement first = stmt("a", 2, 3, 2, 8);
        Statement second = stmt("b", 5, 3, 5, 8);
        block.addStatement(first);
        block.addStatement(second);

        assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isTrue();
    }

    @Test
    void hasCommentBetweenNodes_parentScanReturnsFalseWhenTokenRangesMissingAndGapClear() {
        BlockStmt block = StaticJavaParser.parseBlock("{\n  int a = 1;\n  int b = 2;\n}\n");
        Statement first = stmt("a", 2, 3, 2, 8);
        Statement second = stmt("b", 5, 3, 5, 8);
        block.addStatement(first);
        block.addStatement(second);

        assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isFalse();
    }

    @Test
    void hasCommentBetweenNodes_falseWhenEitherNodeRangeMissing() {
        BlockStmt block = StaticJavaParser.parseBlock("{\n  int a = 1;\n  // spacer\n  int b = 2;\n}\n");
        Statement first = new ExpressionStmt();
        Statement second = stmt("b", 5, 3, 5, 8);
        block.addStatement(first);
        block.addStatement(second);

        assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isFalse();
        assertThat(CommentUtils.hasCommentBetweenNodes(second, first)).isFalse();
    }

    @Test
    void hasCommentBetweenNodes_rejectsCopiedBoundaryWhenNextTokenMisaligns() {
        // Synthetic current with a copied range whose begin sits between two real token
        // positions: the walk cannot land exactly on current's boundary, so it must not
        // claim coverage and must fall back to the parent scan, which still sees the
        // comment node in the gap.
        BlockStmt block = StaticJavaParser.parseBlock("{\n  {\n    int a = 1;\n  }\n}\n");
        Statement first = block.getStatement(0);
        first.addOrphanComment(lineComment(" x ", 4, 4, 4, 4));
        Statement synthetic = stmt("z", 4, 5, 4, 9);
        block.addStatement(synthetic);

        assertInIndexedScope(unitFor(block), first, synthetic, true);
    }

    @Test
    void hasCommentBetweenNodes_rejectsGapTokenClaimingPositionAtOrAfterCurrent() {
        // A gap token whose range claims a position at or past current's begin must not be
        // mistaken for the boundary: the comment node keeps its true range, so the parent
        // scan must still decide.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1;\n /* gap */\n int b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);
        var endToken = first.getTokenRange().orElseThrow().getEnd();
        var commentToken = endToken.getNextToken().orElseThrow().getNextToken().orElseThrow();
        commentToken.setRange(new Range(new Position(9, 9), new Position(9, 12)));

        assertInIndexedScope(unitFor(block), first, second, true);
    }

    @Test
    void hasCommentBetweenNodes_rejectsTokenlessCurrentAtExactRealCoordinate() {
        // A tokenless synthetic current whose copied begin equals a real token's begin must
        // not claim coverage from that coordinate: only current's actual begin token proves
        // the boundary. The parent-visible comment in the gap must still be found.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1;\n}\n");
        Statement first = block.getStatement(0);
        first.addOrphanComment(lineComment(" gap ", 1, 14, 1, 20));
        Statement synthetic = stmt("z", 2, 1, 2, 5);
        block.addStatement(synthetic);

        assertInIndexedScope(unitFor(block), first, synthetic, true);
    }

    @Test
    void hasCommentBetweenNodes_catchesInteriorCommentUnlinkedFromForwardChain()
            throws Exception {
        // Relink the forward chain over the interior comment token, leaving both endpoints
        // (previous's end token and current's first token) untouched. The link and span
        // checks in the forward walk must then deny the covered negative, so the parent
        // scan still finds the comment and the method reports it.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1; /* gap */ int b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);
        JavaToken commentToken = first.getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow();
        while (!commentToken.getCategory().isComment()) {
            commentToken = commentToken.getNextToken().orElseThrow();
        }
        JavaToken rightNeighbor = commentToken.getNextToken().orElseThrow();
        JavaToken leftNeighbor = commentToken.getPreviousToken().orElseThrow();
        var field = JavaToken.class.getDeclaredField("nextToken");
        field.setAccessible(true); // NOPMD AvoidAccessibilityAlteration - simulates a corrupted token stream
        field.set(leftNeighbor, rightNeighbor);

        assertInIndexedScope(unitFor(block), first, second, true);
    }

    @Test
    void hasCommentBetweenNodes_catchesInteriorCommentDeletedThroughPublicApi() {
        // JavaToken.deleteToken() reconnects both neighbors while the AST comment stays in
        // the tree. The removed token leaves a source-span hole between its neighbors, so
        // the pair must go to the parent scan instead of the covered negative.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1; /* gap */ int b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);
        JavaToken commentToken = first.getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow();
        while (!commentToken.getCategory().isComment()) {
            commentToken = commentToken.getNextToken().orElseThrow();
        }
        commentToken.deleteToken();

        assertInIndexedScope(unitFor(block), first, second, true);
    }

    @Test
    void hasCommentBetweenNodes_keepsScanningPastShiftedBeginTokenIdentity() {
        // A shifted node boundary makes the begin token sit before the declared begin:
        // identity must not stop the walk there, or a token-only comment between the two
        // positions escapes the token walk's positive scan. The comment's AST
        // node is detached so only the token stream can find it.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1; int /* gap */ b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);
        var owners = new java.util.ArrayList<Node>();
        owners.add(block);
        owners.add(first);
        owners.add(second);
        owners.addAll(second.findAll(Node.class));
        for (Comment c : new java.util.ArrayList<>(block.getAllContainedComments())) {
            for (Node owner : owners) {
                owner.setComment(null);
                owner.removeOrphanComment(c);
            }
        }
        JavaToken commentToken = second.getTokenRange().orElseThrow().getBegin();
        while (!commentToken.getCategory().isComment()) {
            commentToken = commentToken.getNextToken().orElseThrow();
        }
        JavaToken afterComment = commentToken.getNextToken().orElseThrow();
        second.setRange(new Range(
                afterComment.getRange().orElseThrow().begin,
                second.getRange().orElseThrow().end));

        assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isTrue();
    }

    @Test
    void hasCommentBetweenNodes_rejectsCommentTokenAtOrPastDeclaredBegin() {
        // A token-only comment sitting at or beyond current's declared begin is excluded
        // by the parent-subtree scan, so the walk must stop at the boundary coordinate
        // instead of accepting it as a positive; the negative stays unauthorized because
        // the landing token is not current's begin.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1; /* gap */ int b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);
        var owners = new java.util.ArrayList<Node>();
        owners.add(block);
        owners.add(first);
        owners.add(second);
        owners.addAll(second.findAll(Node.class));
        for (Comment c : new java.util.ArrayList<>(block.getAllContainedComments())) {
            for (Node owner : owners) {
                owner.setComment(null);
                owner.removeOrphanComment(c);
            }
        }
        JavaToken commentToken = first.getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow();
        while (!commentToken.getCategory().isComment()) {
            commentToken = commentToken.getNextToken().orElseThrow();
        }
        second.setRange(new Range(
                commentToken.getRange().orElseThrow().begin,
                second.getRange().orElseThrow().end));

        // Index the original ranged source, so the inventory is eligible and empty: the
        // boundary guard, not a missing inventory, must be what forces the scan.
        CountingBlockStmt parent = countingParent(block);
        assertShortcutDenied(unitFor(block), parent, first, second);
    }

    @Test
    void hasCommentBetweenNodes_rejectsStaleIndexedDestinationOutsidePrintScope() {
        // A destination indexed before an AST-only orphan is added keeps an empty
        // snapshot: outside the printing pass nothing establishes that the snapshot
        // still matches the tree, so the pair must keep the parent-subtree scan, which
        // finds the comment in the gap.
        CompilationUnit source = StaticJavaParser.parse(
                "class A { void m() { int a = 1; int b = 2; } }");
        CompilationUnit target = StaticJavaParser.parse(
                "class B { void m() { int c = 3;\nint d = 4; } }");
        // The destination was indexed before the orphan exists, so its snapshot stays
        // empty even after the parent scan could find the gap comment: the inventory is
        // only trustworthy where the pass controls that timeline.
        CommentUtils.indexSourceCommentStarts(target);
        BlockStmt sourceBlock = source.findAll(BlockStmt.class).get(0);
        Statement moved = sourceBlock.getStatement(1);
        BlockStmt targetBlock = target.findAll(BlockStmt.class).get(0);
        Statement first = targetBlock.getStatement(0);
        Statement second = targetBlock.getStatement(1);
        targetBlock.addStatement(moved);
        JavaToken beginToken = second.getTokenRange().orElseThrow().getBegin();
        moved.setTokenRange(new TokenRange(beginToken, beginToken));
        moved.setRange(new Range(
                beginToken.getRange().orElseThrow().begin,
                beginToken.getRange().orElseThrow().end));
        targetBlock.addOrphanComment(lineComment(" gap ", 1, 33, 1, 38));

        assertThat(CommentUtils.hasCommentBetweenNodes(first, moved)).isTrue();
    }

    @Test
    void hasCommentBetweenNodes_catchesSameSpanReplacedCommentToken() {
        // JavaToken.replaceToken links a synthetic non-comment token of the same span in
        // both directions while the AST comment stays in the tree, so the span checks
        // find no hole. The indexed source-comment inventory vetoes the covered negative
        // here, forcing exactly one parent scan, which finds the comment.
        CompilationUnit unit = StaticJavaParser.parse(
                "class T { void m() { int a = 1; /* gap */ int b = 2; } }");
        BlockStmt parsed = unit.findAll(BlockStmt.class).get(0);
        JavaToken commentToken = parsed.getStatement(0)
                .getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow();
        while (!commentToken.getCategory().isComment()) {
            commentToken = commentToken.getNextToken().orElseThrow();
        }
        // Index while the comment is still attached, so the snapshot has its position.
        CommentUtils.indexSourceCommentStarts(unit);
        List<Comment> comments = new ArrayList<>(parsed.getAllContainedComments());
        CountingBlockStmt parent = countingParent(parsed);
        Statement first = parent.getStatement(0);
        Statement second = parent.getStatement(1);
        // Moving statements drops their comment ownership, so re-attach it to a moved
        // statement: the parent scan enumerates the children of the block it is given.
        for (Comment comment : comments) {
            first.addOrphanComment(comment);
        }
        JavaToken synthetic = new JavaToken(
                commentToken.getRange().orElseThrow(),
                com.github.javaparser.TokenTypes.spaceTokenKind(),
                " ",
                null,
                null);
        commentToken.replaceToken(synthetic);

        // The inventory veto lives in the printing pass's scope; exercise it there.
        CommentUtils.beginSourceUnitScope(unit);
        try {
            assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isTrue();
            assertThat(parent.scans()).isEqualTo(1);
        } finally {
            CommentUtils.endSourceUnitScope();
        }
    }

    @Test
    void hasCommentBetweenNodes_fallsBackToParentScanWhenGapTokenRangeMissing() {
        // Incomplete token data: the gap token lost its range, so the token walk cannot
        // prove it covered the gap; the parent-subtree scan must still report the comment.
        BlockStmt block = StaticJavaParser.parseBlock("{ int a = 1;\n /* gap */\n int b = 2; }");
        Statement first = block.getStatement(0);
        Statement second = block.getStatement(1);
        first.getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow().setRange(null);

        assertInIndexedScope(unitFor(block), first, second, true);
    }

    @Test
    void hasCommentBetweenNodes_fallsBackWhenTokenStreamEndsBeforeCurrent() {
        // Synthetic current far beyond the parsed token stream: the walk runs off the end
        // of the stream without proving coverage, so the parent scan must still decide.
        BlockStmt block = StaticJavaParser.parseBlock("{\n  int a = 1;\n}\n");
        Statement first = block.getStatement(0);
        // Attach to a child of the block so the parent scan finds the comment.
        first.addOrphanComment(lineComment(" late ", 3, 3, 3, 20));
        Statement synthetic = stmt("z", 99, 1, 99, 5);
        block.addStatement(synthetic);

        assertInIndexedScope(unitFor(block), first, synthetic, true);
    }

    @Test
    void hasCommentBetweenNodes_rejectsBrokenPreviousLinkUnderTrustedEmptyInventory()
            throws Exception {
        // A complete, continuous gap with a consistent inventory leaves only the
        // reciprocal link to deny coverage: one token's previous link is pointed at the
        // wrong token while the forward chain and every range stay intact. The gap holds
        // no comment, so the answer is false either way and only the counting parent
        // shows the shortcut was denied.
        CompilationUnit unit = StaticJavaParser.parse(
                "class T { void m() { int a = 1; int b = 2; } }");
        CountingBlockStmt parent = countingParent(unit.findAll(BlockStmt.class).get(0));
        Statement first = parent.getStatement(0);
        Statement second = parent.getStatement(1);
        JavaToken gapToken = first.getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow();
        var field = JavaToken.class.getDeclaredField("previousToken");
        field.setAccessible(true); // NOPMD AvoidAccessibilityAlteration - simulates a corrupted token stream
        field.set(gapToken, second.getTokenRange().orElseThrow().getEnd());

        assertShortcutDenied(unit, parent, first, second);
    }

    @Test
    void hasCommentBetweenNodes_rejectsGapWithDeletedTokenButIntactLinks() {
        // A whitespace token deleted from a comment-free gap leaves the neighbour links
        // reciprocal and every endpoint intact, so only span continuity can deny the
        // shortcut. The gap holds no comment, so the counting parent is what proves it.
        CompilationUnit unit = StaticJavaParser.parse(
                "class T { void m() { int a = 1; int b = 2; } }");
        CountingBlockStmt parent = countingParent(unit.findAll(BlockStmt.class).get(0));
        Statement first = parent.getStatement(0);
        Statement second = parent.getStatement(1);
        JavaToken gapToken = first.getTokenRange().orElseThrow().getEnd().getNextToken().orElseThrow();
        gapToken.deleteToken();

        assertShortcutDenied(unit, parent, first, second);
    }

    @Test
    void hasCommentBetweenNodes_rejectsMismatchedDeclaredEndWithContinuousSpan() {
        // Every visited token stays adjacent and reciprocal, so only the exact endpoint
        // gate can deny the shortcut: previous's declared end no longer coincides with
        // its last token's end.
        CompilationUnit unit = StaticJavaParser.parse(
                "class T { void m() { int a = 1; int b = 2; } }");
        CountingBlockStmt parent = countingParent(unit.findAll(BlockStmt.class).get(0));
        Statement first = parent.getStatement(0);
        Statement second = parent.getStatement(1);
        Range declared = first.getRange().orElseThrow();
        first.setRange(new Range(declared.begin, new Position(declared.end.line, declared.end.column + 1)));

        assertShortcutDenied(unit, parent, first, second);
    }

    @Test
    void hasCommentBetweenNodes_rejectsLookalikeBeginTokenAtMatchingCoordinate() {
        // The walk reaches a token at exactly current's declared begin, with every span
        // continuous and reciprocal, but that token is not current's own begin token: a
        // lookalike built at the same coordinate is. Only the landing identity check can
        // deny the shortcut here.
        CompilationUnit unit = StaticJavaParser.parse(
                "class T { void m() { int a = 1; int b = 2; } }");
        CountingBlockStmt parent = countingParent(unit.findAll(BlockStmt.class).get(0));
        Statement first = parent.getStatement(0);
        Statement second = parent.getStatement(1);
        TokenRange realRange = second.getTokenRange().orElseThrow();
        JavaToken realBegin = realRange.getBegin();
        JavaToken lookalike = new JavaToken(
                realBegin.getRange().orElseThrow(),
                com.github.javaparser.TokenTypes.spaceTokenKind(),
                realBegin.getText(),
                null,
                null);
        second.setTokenRange(new TokenRange(lookalike, realRange.getEnd()));

        assertShortcutDenied(unit, parent, first, second);
    }

    @Test
    void hasCommentBetweenNodes_negativeSkipsParentScanWhenGapProvenUnderIndexedScope() {
        // A consistent inventory over a completely proven, comment-free gap lets the
        // covered negative answer without the parent scan. The outcome alone cannot show
        // which path answered, so the counting parent does: this fixture detects an
        // unnecessary fallback. Weakening a coverage guard is caught by the
        // malformed-gap fixtures, which require exactly one parent scan.
        CompilationUnit unit = StaticJavaParser.parse("class T { void m() { int a = 1; int b = 2; } }");
        CountingBlockStmt parent = countingParent(unit.findAll(BlockStmt.class).get(0));
        Statement first = parent.getStatement(0);
        Statement second = parent.getStatement(1);
        CommentUtils.indexSourceCommentStarts(unit);

        CommentUtils.beginSourceUnitScope(unit);
        try {
            assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isFalse();
            assertThat(parent.scans()).isZero();
        } finally {
            CommentUtils.endSourceUnitScope();
        }
    }

    @Test
    void printerSkipsOperandScanWhenGapProven() {
        PrettyPrinter printer = new PrettyPrinter(FormatterConfig.defaults());
        CompilationUnit unit = StaticJavaParser.parse("class C { int sum() { return a + b; } }");
        BinaryExpr original = unit.findFirst(BinaryExpr.class).orElseThrow();
        CountingBinaryExpr sum = new CountingBinaryExpr(original);
        assertThat(original.replace(sum)).isTrue();
        CommentUtils.indexSourceCommentStarts(unit);

        int beforeProven = sum.scans();
        String output = printer.print(unit);
        int provenScans = sum.scans() - beforeProven;

        // Deny only the gap walk on the right operand while keeping the indexed unit intact,
        // so ancestor enumerations stay equal and only the operand gap fallback adds a scan.
        Expression right = sum.getRight();
        TokenRange rightRange = right.getTokenRange().orElseThrow();
        JavaToken realBegin = rightRange.getBegin();
        JavaToken lookalike = new JavaToken(
                realBegin.getRange().orElseThrow(),
                com.github.javaparser.TokenTypes.spaceTokenKind(),
                realBegin.getText(),
                null,
                null);
        right.setTokenRange(new TokenRange(lookalike, rightRange.getEnd()));

        int beforeControl = sum.scans();
        assertThat(printer.print(unit)).isEqualTo(output);
        assertThat(sum.scans() - beforeControl).isEqualTo(provenScans + 1);
    }

    @Test
    void nestedPrintRestoresOuterSourceScope() {
        CompilationUnit outer = StaticJavaParser.parse("class C { void m() { a(); b(); } }");
        CountingBlockStmt parent = countingParent(outer.findFirst(BlockStmt.class).orElseThrow());
        CommentUtils.indexSourceCommentStarts(outer);
        CommentUtils.beginSourceUnitScope(outer);
        try {
            new PrettyPrinter(FormatterConfig.defaults()).print(StaticJavaParser.parse("class Inner {}"));
            assertThat(CommentUtils.hasCommentBetweenNodes(parent.getStatement(0), parent.getStatement(1))).isFalse();
            assertThat(parent.scans()).isZero();
        } finally {
            CommentUtils.endSourceUnitScope();
        }
        assertThat(CommentUtils.hasCommentBetweenNodes(parent.getStatement(0), parent.getStatement(1))).isFalse();
        assertThat(parent.scans()).isOne();
    }

    @Test
    void hasBlockLambdaArgument_trueWhenAtLeastOneLambdaUsesBlockBody() {
        Expression blockLambda = StaticJavaParser.parseExpression("x -> { return x; }");
        Expression inlineLambda = StaticJavaParser.parseExpression("x -> x + 1");

        assertThat(CommentUtils.hasBlockLambdaArgument(new NodeList<>(inlineLambda, blockLambda))).isTrue();
        assertThat(CommentUtils.hasBlockLambdaArgument(new NodeList<>(inlineLambda))).isFalse();
    }

    @Test
    void removeMirroredCommentOwners_keepsNestedCommentsAndParents() {
        MethodCallExpr expr = (MethodCallExpr) StaticJavaParser.parseExpression("foo(a)");
        BlockComment leading = new BlockComment(" repeated ");
        BlockComment nested = new BlockComment(" repeated ");
        expr.setComment(leading);
        expr.addOrphanComment(new LineComment(" orphan "));
        expr.getArgument(0).setComment(nested);

        CommentUtils.removeMirroredCommentOwners(expr, leading);

        assertThat(expr.getComment()).isEmpty();
        assertThat(expr.getOrphanComments()).hasSize(1);
        assertThat(expr.getArgument(0).getComment()).containsSame(nested);
        assertThat(expr.getArgument(0).getParentNode()).containsSame(expr);
    }

    @Test
    void sourceCommentIndexRetainsReparentedCommentPositions() {
        var unit = StaticJavaParser.parse("class T { void f() { call(1, /* repeated */ 2, /* repeated */ 3); } }");
        MethodCallExpr call = unit.findFirst(MethodCallExpr.class).orElseThrow();
        List<Comment> comments = unit.getAllContainedComments();
        assertThat(comments).hasSize(2);
        CommentUtils.indexSourceCommentStarts(unit);
        for (Comment comment : comments) {
            CommentUtils.removeMirroredCommentOwners(unit, comment);
            call.addOrphanComment(comment);
        }
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < comments.size(); i++) {
                Comment comment = comments.get(i);
                assertThat(CommentUtils.takeExpressionBoundaryComments(call.getArgument(i + 1)))
                        .singleElement().isSameAs(comment);
                call.addOrphanComment(comment);
            }
        }
    }

    /** Issue #185: normalisation moves comments, so a gap lookup must follow a comment to its new owner. */
    @Test
    void sourceCommentIndexFollowsACommentMovedToAnotherCall() {
        var unit = StaticJavaParser.parse("class T { void f() { first(a /* moved */); second(b); } }");
        MethodCallExpr first = call(unit, "first");
        MethodCallExpr second = call(unit, "second");
        Comment comment = unit.getAllContainedComments().get(0);
        CommentUtils.indexSourceCommentStarts(unit);

        CommentUtils.removeMirroredCommentOwners(unit, comment);
        second.addOrphanComment(comment);

        assertThat(CommentUtils.takeEndingArgumentComments(first)).isEmpty();
        assertThat(unit.getAllContainedComments()).containsExactly(comment);

        CommentUtils.removeMirroredCommentOwners(second, comment);
        first.getArgument(0).setComment(comment);

        assertThat(CommentUtils.takeEndingArgumentComments(first)).singleElement().isSameAs(comment);
        assertThat(unit.getAllContainedComments()).isEmpty();
        assertThat(CommentUtils.takeEndingArgumentComments(first)).isEmpty();
    }

    /** Issue #185: the index holds one comment per position, and must not lose a second one. */
    @Test
    void sourceCommentIndexKeepsTwoCommentsAtOnePosition() {
        var unit = StaticJavaParser.parse("class T { void f() { first(a /* one */ /* two */); } }");
        List<Comment> comments = unit.getAllContainedComments();
        assertThat(comments).hasSize(2);
        comments.get(1).setRange(comments.get(0).getRange().orElseThrow());
        CommentUtils.indexSourceCommentStarts(unit);

        assertThat(CommentUtils.takeEndingArgumentComments(call(unit, "first")))
                .containsExactlyInAnyOrderElementsOf(comments);
    }

    /** Issue #185: each commented argument used to add two walks of the whole file. */
    @Test
    void normaliseCallCommentOwners_walksTheTreeNoMoreOftenForMoreCommentedCalls() {
        assertThat(childReadsWhileNormalising(100)).isEqualTo(childReadsWhileNormalising(10));
    }

    /** Reads of the child list that encloses every call; each walk of the whole tree makes at least one. */
    private static int childReadsWhileNormalising(int commentedCalls) {
        var source = new StringBuilder("class T { Object[] rows = {");
        for (int i = 0; i < commentedCalls; i++) {
            source.append("foo(a, /* c").append(i).append(" */ b),\n");
        }
        CompilationUnit unit = StaticJavaParser.parse(source.append("}; }").toString());
        ArrayInitializerExpr parsed = unit.findFirst(ArrayInitializerExpr.class).orElseThrow();
        var rows = new ChildReadCountingArray(parsed.getValues());
        assertThat(parsed.replace(rows)).isTrue();
        CommentUtils.indexSourceCommentStarts(unit);
        int before = rows.reads();

        CommentUtils.normaliseCallCommentOwners(unit);

        int reads = rows.reads() - before;
        assertThat(unit.getAllContainedComments()).hasSize(commentedCalls);
        return reads;
    }

    @Test
    void sourceCommentIndexHandlesCommentFreeUnits() {
        var unit = StaticJavaParser.parse("class T { void f() { call(1, 2, 3); } }");
        String original = unit.toString();
        CommentUtils.indexSourceCommentStarts(unit);
        CommentUtils.normaliseCallCommentOwners(unit);
        assertThat(unit.toString()).isEqualTo(original);
        assertThat(unit.getAllContainedComments()).isEmpty();
    }

    @Test
    void sourceCommentIndexKeepsStrictGapEndpoints() {
        var unit = StaticJavaParser.parse("class T { void f() { call(1, /* start */ /* inside */ /* end */ 2); } }");
        MethodCallExpr call = unit.findFirst(MethodCallExpr.class).orElseThrow();
        List<Comment> comments = unit.getAllContainedComments();
        assertThat(comments).hasSize(3);
        comments.get(0).setRange(new Range(call.getArgument(0).getEnd().orElseThrow(),
                comments.get(0).getEnd().orElseThrow()));
        comments.get(2).setRange(new Range(comments.get(2).getBegin().orElseThrow(),
                call.getArgument(1).getBegin().orElseThrow()));
        CommentUtils.indexSourceCommentStarts(unit);
        for (Comment comment : comments) {
            CommentUtils.removeMirroredCommentOwners(unit, comment);
            call.addOrphanComment(comment);
        }
        assertThat(CommentUtils.takeExpressionBoundaryComments(call.getArgument(1)))
                .singleElement().isSameAs(comments.get(1));
    }

    @Test
    void commentGapLookupSupportsDetachedAndProgrammaticRoots() {
        MethodCallExpr call = (MethodCallExpr) StaticJavaParser.parseExpression("call(1, /* label */ 2)");
        Comment comment = call.getAllContainedComments().get(0);
        CommentUtils.removeMirroredCommentOwners(call, comment);
        call.addOrphanComment(comment);
        assertThat(CommentUtils.takeExpressionBoundaryComments(call.getArgument(1)))
                .singleElement().isSameAs(comment);

        call.addOrphanComment(comment);
        CompilationUnit unit = new CompilationUnit();
        unit.addClass("T").addMethod("f").setBody(new BlockStmt().addStatement(call));
        CommentUtils.indexSourceCommentStarts(unit);
        assertThat(CommentUtils.takeExpressionBoundaryComments(call.getArgument(1)))
                .singleElement().isSameAs(comment);
    }

    @Test
    void hoistableArgumentComment_keepsCommentsInsideMultiArgCall() {
        MethodCallExpr call = (MethodCallExpr) StaticJavaParser.parseExpression("f(a, b)");
        BlockComment emptyBlock = new BlockComment("  ");
        call.getArgument(1).setComment(emptyBlock);

        assertThat(CommentUtils.hoistableArgumentComment(call)).isEmpty();
    }

    @Test
    void hoistableArgumentComment_usesDirectSingleArgumentCommentWhenPresent() {
        MethodCallExpr call = (MethodCallExpr) StaticJavaParser.parseExpression("f(value)");
        LineComment owner = lineComment(" direct ", 1, 1, 1, 9);
        call.getArgument(0).setComment(owner);

        assertThat(CommentUtils.hoistableArgumentComment(call)).contains(owner);
    }

    @Test
    void extractAndDedupeLineCommentsOnTypeNameLine_keepsDistinctContentOnly() {
        ClassOrInterfaceDeclaration type =
                StaticJavaParser.parse("class Sample {\n}\n").getClassByName("Sample").orElseThrow();
        LineComment left = lineComment("dup", 1, 2, 1, 6);
        LineComment right = lineComment("dup", 1, 20, 1, 24);
        LineComment unique = lineComment("unique", 1, 30, 1, 37);
        type.addOrphanComment(left);
        type.addOrphanComment(right);
        type.addOrphanComment(unique);

        List<Comment> comments = CommentUtils.extractAndDedupeLineCommentsOnTypeNameLine(type);

        assertThat(comments).hasSize(2);
        assertThat(comments).extracting(Comment::getContent).containsExactly("dup", "unique");
        assertThat(type.getOrphanComments()).isEmpty();
    }

    /**
     * Guards the premise of {@link CommentUtils#extractAndDedupeLineCommentsOnTypeNameLine}: with
     * {@code extends} or {@code implements}, JavaParser attaches a header line comment once, so the
     * step's dedupe never has a second copy to remove. A parser change that repeats the comment
     * fails here before the step silently changes output.
     */
    @Test
    void headerLineComment_isAttachedOnceAcrossHeaderShapes() {
        List<String> headers = List.of(
                "class Sample extends Base implements Runnable { // note\n}\n",
                "class Sample extends Base<String>\n    implements Runnable, Other { // note\n}\n",
                "class Sample // note\n    extends Base\n    implements Runnable { // note\n}\n",
                "interface Sample extends Base, Other { // note\n}\n",
                "class Sample implements Runnable { // note\n    void run() {}\n}\n");
        for (String source : headers) {
            CompilationUnit unit = StaticJavaParser.parse(source);
            List<Comment> comments = unit.getAllComments();
            long distinctPositions = comments.stream()
                    .map(comment -> comment.getBegin().orElseThrow())
                    .distinct()
                    .count();
            assertThat(distinctPositions)
                    .as("each comment instance, and each source position, appears once in %s", source)
                    .isEqualTo(comments.size());
        }
    }

    private static MethodCallExpr call(CompilationUnit unit, String method) {
        return unit.findFirst(MethodCallExpr.class, call -> call.getNameAsString().equals(method)).orElseThrow();
    }

    private static NameExpr expr(String name, int beginLine, int beginColumn, int endLine, int endColumn) {
        NameExpr expr = new NameExpr(name);
        expr.setRange(new Range(new Position(beginLine, beginColumn), new Position(endLine, endColumn)));
        return expr;
    }

    /** Expression statement whose own range is set (wrappers do not inherit inner ranges). */
    private static ExpressionStmt stmt(String name, int beginLine, int beginColumn, int endLine, int endColumn) {
        ExpressionStmt stmt = new ExpressionStmt(new NameExpr(name));
        stmt.setRange(new Range(new Position(beginLine, beginColumn), new Position(endLine, endColumn)));
        return stmt;
    }

    /**
     * Wraps a parsed block in a unit carrying the block's own range and token range, so
     * the source-comment inventory indexes real parsed positions and every fixture keeps
     * the coordinates it asserts against.
     */
    private static CompilationUnit unitFor(BlockStmt block) {
        CompilationUnit unit = new CompilationUnit();
        ClassOrInterfaceDeclaration type = new ClassOrInterfaceDeclaration();
        type.setName("T");
        unit.addType(type);
        type.addMethod("m").setBody(block);
        block.getRange().ifPresent(unit::setRange);
        block.getTokenRange().ifPresent(unit::setTokenRange);
        return unit;
    }

    /**
     * Moves a parsed block's statements under a block that counts comment enumeration, so
     * a fixture can tell whether the parent scan ran instead of inferring it from the
     * answer alone.
     */
    private static CountingBlockStmt countingParent(BlockStmt parsed) {
        CountingBlockStmt counting = new CountingBlockStmt();
        for (Statement statement : new ArrayList<>(parsed.getStatements())) {
            counting.addStatement(statement);
        }
        return counting;
    }

    /** Asserts the shortcut was denied: no comment in the gap, and the scan ran once. */
    private static void assertShortcutDenied(
            CompilationUnit unit, CountingBlockStmt parent, Node first, Node second) {
        CommentUtils.indexSourceCommentStarts(unit);
        CommentUtils.beginSourceUnitScope(unit);
        try {
            assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isFalse();
            assertThat(parent.scans()).isEqualTo(1);
        } finally {
            CommentUtils.endSourceUnitScope();
        }
    }

    private static void assertInIndexedScope(
            CompilationUnit unit, Node first, Node second, boolean expected) {
        CommentUtils.indexSourceCommentStarts(unit);
        CommentUtils.beginSourceUnitScope(unit);
        try {
            assertThat(CommentUtils.hasCommentBetweenNodes(first, second)).isEqualTo(expected);
        } finally {
            CommentUtils.endSourceUnitScope();
        }
    }

    private static LineComment lineComment(
            String content, int beginLine, int beginColumn, int endLine, int endColumn) {
        LineComment comment = new LineComment(content);
        comment.setRange(new Range(new Position(beginLine, beginColumn), new Position(endLine, endColumn)));
        return comment;
    }
}
