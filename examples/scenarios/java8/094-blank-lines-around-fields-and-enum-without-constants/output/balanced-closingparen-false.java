package com.example.showcase;

class Scenario {
    // Scenario 94: Blank lines and comments around fields, and comments in an enum without constants
    static class Scenario94Fields {
        private int scenario94First = 1;
        // A comment, then one blank line, then the field below it.

        private int scenario94Second = 2;

        // First comment above a field, split by a blank line.

        // Second comment above the same field.
        private int scenario94Third = 3;
        private int scenario94Fourth = 4;
        /* A block comment that starts beside the previous field
                and spans two lines. */

        private int scenario94Fifth = 5;
        // A line comment that ends in an opening brace {

        private int scenario94Sixth = 6;
        // A line comment beside code that ends in an opening brace {
        private int scenario94Seventh = 7;

        private String scenario94Eighth = "eight";
    }

    enum Scenario94Empty {
        ;
        // A comment above the first field of an enum without constants.
        static final int SCENARIO94 = 94;
    }
}
