package com.example.showcase;

class Scenario {
    // Scenario 84: Escaped NUL and surrogate escapes in Javadoc, block, and line comments stay printable
    /**
     * Scenario 84 Javadoc: an escaped NUL stays printable: {@code \u0000}
     */
    private int scenario84JavadocEscapedNul;

    /* Scenario 84 block comment: surrogate escape stays escaped: \uD801 and NUL \u0000; legacy star *\u005C\u005Cu002A/ stays inside */
    private int scenario84BlockCommentEscapes;

    // Scenario 84 line comment: NUL \u0000 and low surrogate \uDC01 stay escaped
    private int scenario84LineCommentEscapes;
}
