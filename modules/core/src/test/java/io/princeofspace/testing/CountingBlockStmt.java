package io.princeofspace.testing;

import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.stmt.BlockStmt;

import java.util.List;

/**
 * A block that counts how often its contained comments are enumerated, so a test can
 * tell which path answered a comment-gap check. It lives outside the internal package
 * because the architecture rule forbids public methods on classes there, and the count
 * is per instance so parallel tests cannot pollute each other's assertions.
 */
public class CountingBlockStmt extends BlockStmt {

    private int scanCount;

    /** How many times the parent scan enumerated this block's comments. */
    public int scans() {
        return scanCount;
    }

    @Override
    public List<Comment> getAllContainedComments() {
        scanCount++;
        return super.getAllContainedComments();
    }
}