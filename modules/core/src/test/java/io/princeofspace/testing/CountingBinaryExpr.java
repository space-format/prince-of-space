package io.princeofspace.testing;

import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.BinaryExpr;

import java.util.List;

/** Counts every comment enumeration on this node, including those recursing from ancestors. */
public final class CountingBinaryExpr extends BinaryExpr {

    private int scanCount;

    public CountingBinaryExpr(BinaryExpr original) {
        super(original.getTokenRange().orElseThrow(), original.getLeft(), original.getRight(), original.getOperator());
    }

    public int scans() {
        return scanCount;
    }

    @Override
    public List<Comment> getAllContainedComments() {
        scanCount++;
        return super.getAllContainedComments();
    }
}
