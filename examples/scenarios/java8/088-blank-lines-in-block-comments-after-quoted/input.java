package com.example.showcase;

class Scenario {
    // Scenario 88: Blank lines in block comments after quoted comment markers
    /*
     *
     * Asterisk-only lines remain in block comments.
     *
     *
     */
    private String scenario88QuotedCommentOpener = "/*";
    /*/ The real comment opener overlaps the raw closer found after the quoted marker.


       Whitespace-only lines follow the blank-line rules. */
    private int scenario88BlockCommentWhitespace;
}
