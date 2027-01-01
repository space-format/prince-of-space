package com.example.showcase;

class Scenario {
    // Scenario 13b: JSpecify type-use annotation on a return type
    @Deprecated
    @SuppressWarnings({"unchecked", "rawtypes"})
    public @org.jspecify.annotations.Nullable String findItem(String query) {
        return items
            .stream()
            .filter(item -> item.contains(query))
            .findFirst()
            .orElse(null);
    }
}
