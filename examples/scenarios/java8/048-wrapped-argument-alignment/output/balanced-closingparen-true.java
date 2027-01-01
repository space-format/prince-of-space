package com.example.showcase;

class Scenario {
    // Scenario 48: Wrapped argument alignment (continuation indent, not method-name alignment)
    public void wrappedArgumentAlignmentRegression() {
        saveWithVeryLongMethodNameForAlignmentRegression(
                "alpha-alpha-alpha-alpha",
                "beta-beta-beta-beta",
                "gamma-gamma-gamma-gamma",
                "delta-delta-delta-delta"
        );
        new VeryLongArgumentCarrierForAlignmentRegression(
                "first-first-first",
                "second-second-second",
                "third-third-third",
                "fourth-fourth-fourth"
        );
    }
}
