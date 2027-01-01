package com.example.showcase;

class Scenario {
    // Scenario 43: Long return expression
    public String longReturnExpression() {
        return items
            .stream()
            .filter(item -> item != null && !item.isEmpty())
            .map(String::trim)
            .sorted()
            .findFirst()
            .orElse("none")
            .toUpperCase()
            .concat("-")
            .concat(legacyField != null ? legacyField : "x");
    }
}
