package com.example.showcase;

class Scenario {
    // Scenario 8b: Ternary expressions with var
    public String getDisplayName() {
        var shortTernary = items.isEmpty(/* collection */) ? "none" : "some";
        var longTernary = legacyField != null && !legacyField.isBlank()
                ? /* preferred */ legacyField.trim().toUpperCase()
                : /* fallback */ items.stream().findFirst().orElse("unknown").toUpperCase();
        return longTernary;
    }
}
