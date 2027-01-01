package com.example.showcase;

class Scenario {
    // Scenario 50: Nested lambda call should avoid dangling ')' before ';'
    public void nestedLambdaWarnCallWrapping() {
        cappedLogNoCustomerData(l -> l.warn("Bad thing happened and we have lots of information to tell you in this "
                + "warning payload",
                new IllegalStateException(
                        "Bad thing happened and this diagnostic stack summary is also intentionally very long to force wrapping"
                )
        ));
    }
}
