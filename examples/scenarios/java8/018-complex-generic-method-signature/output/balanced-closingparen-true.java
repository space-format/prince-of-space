package com.example.showcase;

class Scenario {
    // Scenario 18: Complex generic method signature
    public <T extends Comparable<T> & java.io.Serializable, R extends List<? super T>> R transformAndCollect(
            List<T> source,
            Function<T, R> transformer,
            java.util.function.BinaryOperator<R> combiner
    ) {
        return source
            .stream()
            .map(transformer)
            .reduce(combiner)
            .orElseThrow(() -> new IllegalStateException("Cannot transform empty list"));
    }
}
