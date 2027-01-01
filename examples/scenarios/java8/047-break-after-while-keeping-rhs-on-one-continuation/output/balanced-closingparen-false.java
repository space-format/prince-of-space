package com.example.showcase;

class Scenario {
    // Scenario 47: Break after '=' while keeping RHS on one continuation line
    public void initializerBreakAfterEqualsSingleLineRhs() {
        java.util.function.Function<java.util.Map<String, Integer>, Integer> longNamedMapper =
                map -> map.getOrDefault("ab", 0);
        System.out.println(longNamedMapper.apply(java.util.Collections.<String, Integer>emptyMap()));
    }
}
