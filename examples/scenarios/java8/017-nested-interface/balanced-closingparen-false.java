package com.example.showcase;

class Scenario {
    // Scenario 17: Nested interface
    @FunctionalInterface
    interface Transformer<T, R> {
        R transform(T input);
    }
}
