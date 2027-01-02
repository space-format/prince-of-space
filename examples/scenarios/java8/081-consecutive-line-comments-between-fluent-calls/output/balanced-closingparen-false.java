package com.example.showcase;

class Scenario {
    // Scenario 81: Consecutive line comments between fluent calls and blank lines before hoisted comments
    public String scenario81ChainWithConsecutiveLineComments(String input) {
        return input
            .trim()
            // Remove surrounding whitespace before normalising the text.
            // Keep both explanation lines beside the next call.
            .toLowerCase(java.util.Locale.ROOT)
            // Preserve this separate single-line comment too.
            .replace(" ", "-");
    }

    public void scenario81BlankLineBeforeHoistedStatementComment(String input) {
        input.trim();

        // Keep this explanation beside the statement.
        input.toLowerCase();
    }
}
