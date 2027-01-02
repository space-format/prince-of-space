package com.example.showcase;

class Scenario {
    // Scenario 76: Lambda returning lambda (curried) with long parameter handles
    public java.util.function.Function<String, java.util.function.Function<String, String>> scenario76CurriedLambdaWithLongHandles() {
        return prefixExtraLongSymbolicHandle -> suffixExtraLongSymbolicHandle -> prefixExtraLongSymbolicHandle
                + ":"
                + suffixExtraLongSymbolicHandle
                + ":showroom-scenario76-curried-lambda-tail";
    }
}
