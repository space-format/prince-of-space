package com.example.showcase;

class Scenario {
    // Scenario 2b: Long field lambda initializer
    private static final java.util.function.Predicate<String> LONG_FIELD_LAMBDA_FILTER =
            value -> value != null && value.trim().length() > 3 && value.startsWith("prefix");
}
