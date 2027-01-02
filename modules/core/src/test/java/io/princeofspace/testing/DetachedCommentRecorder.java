package io.princeofspace.testing;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.observer.AstObserverAdapter;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Records the text of each comment as it is detached from its parent, once per detach. It lives
 * outside the internal package because the architecture rule forbids public methods on classes there.
 */
public final class DetachedCommentRecorder extends AstObserverAdapter {
    private final List<String> texts = new ArrayList<>();

    @Override
    public void parentChange(Node node, @Nullable Node previousParent, @Nullable Node newParent) {
        if (node instanceof Comment comment && newParent == null) {
            texts.add(comment.getContent().strip());
        }
    }

    /** Returns the recorded texts in detach order. */
    public List<String> detached() {
        return List.copyOf(texts);
    }
}
