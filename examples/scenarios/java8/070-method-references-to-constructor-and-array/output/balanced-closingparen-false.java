package com.example.showcase;

class Scenario {
    // Scenario 70: Method references to constructor and array constructor in stream chains
    public String[] scenario70MethodReferencesToConstructorAndArrayConstructor() {
        return items
            .stream()
            .filter(java.util.Objects::nonNull)
            .map(StringBuilder::new)
            .map(StringBuilder::toString)
            .map(String::trim)
            .toArray(String[]::new);
    }
}
