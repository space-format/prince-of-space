package com.example.showcase;

class Scenario {
    // Scenario 10: If/else without braces
    public String categorize(int value) {
        if (value < 0) {
            return "negative";
        } else if (value == 0) {
            return "zero";
        }
        // Group positive single-digit values together.
        else if (value < 10) {
            return "small";
        } else if (value < 100) {
            return "medium";
        }
        // The remaining values have at least three digits.
        else {
            return "large";
        }
    }
}
