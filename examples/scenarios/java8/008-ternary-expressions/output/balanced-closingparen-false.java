package com.example.showcase;

class Scenario {
    // Scenario 8: Ternary expressions
    public String getDisplayName() {
        String shortTernary = items.isEmpty(/* collection */) ? "none" : "some";
        String longTernary = legacyField != null && !legacyField.isEmpty()
                ? /* preferred */ legacyField.trim().toUpperCase()
                : /* fallback */ items.stream().findFirst().orElse("unknown").toUpperCase();
        return longTernary;
    }
}
