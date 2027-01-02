package com.example.showcase;

class Scenario {
    // Scenario 92: Colon-style switch cases with source blank lines and comments
    public int scenario92CaseStatements(int scenario92Code) {
        switch (scenario92Code) {
            case 1:
                int scenario92First = scenario92Code + 1;

                return scenario92First;
            case 2:
                // The blank line below this comment stays.

                return 2;
            case 3:
                // First comment in the gap.

                // Second comment, after one blank line.
                return 3;
            case 4:
                if (scenario92Code > 3) {
                    scenario92Log();
                } // Trailing comment at the end of a nonfinal case.
            case 5:
                if (scenario92Code > 4) {
                    scenario92Log();
                }
            // Fall through to the next label.
            case 6:
                return 6;
            case 7:
                scenario92Log();
                return 7;
            default:
                if (scenario92Code > 7) {
                    scenario92Log();
                } else {
                    scenario92Log();
                }
                // After the closing line of the last case.

                // A comment that ends the last label's statements.
        }
        return 0;
    }

    public int scenario92SwitchEndingWithJavadoc(int scenario92Code) {
        switch (scenario92Code) {
            case 1:
                return 1;
                /**
                 * Javadoc that ends the colon-style switch.
                 */
        }
        return 0;
    }
}
