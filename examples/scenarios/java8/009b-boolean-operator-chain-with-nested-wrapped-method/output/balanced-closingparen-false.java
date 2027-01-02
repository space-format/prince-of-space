package com.example.showcase;

class Scenario {
    // Scenario 9b: Boolean operator chain with nested wrapped method chain operand
    public boolean hasMatchingItem(String query) {
        return items != null
                && items
                    .stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toLowerCase)
                    .anyMatch(s -> s.contains(query.toLowerCase()));
    }
}
