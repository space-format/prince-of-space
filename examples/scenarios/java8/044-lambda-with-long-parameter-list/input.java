package com.example.showcase;

class Scenario {
    // Scenario 44: Lambda with long parameter list (line length)
    public void longLambdaParameters() {
        java.util.function.BiFunction<
                        java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>>,
                        java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>>,
                        Integer>
                cmp =
                        (
                                        java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> left,
                                        java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> right) ->
                                left.getKey().compareTo(right.getKey());
        cmp.apply(null, null);
    }
}
