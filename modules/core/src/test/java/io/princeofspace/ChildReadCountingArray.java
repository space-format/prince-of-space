package io.princeofspace;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.Expression;

import java.util.List;

/**
 * An array initializer that counts how often its list of children is read. It sits outside the internal package
 * because an override of a public method is public, which the architecture rules do not allow there.
 */
public final class ChildReadCountingArray extends ArrayInitializerExpr {
    private int childReads;

    public ChildReadCountingArray(NodeList<Expression> values) {
        super(values);
    }

    @Override
    public List<Node> getChildNodes() {
        childReads++;
        return super.getChildNodes();
    }

    public int reads() {
        return childReads;
    }
}
