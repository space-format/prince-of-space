package com.example.showcase;

class Scenario {
    // Scenario 62b: Pattern matching instanceof inside long boolean chains (Java 17+ syntax)
    public boolean scenario62PatternInstanceofBooleanChain(Object maybeText, Object maybeNumeric) {
        return maybeText instanceof String text
                && maybeNumeric instanceof Integer count
                && legacyField != null
                && text.regionMatches(0, legacyField, 0, Math.min(legacyField.length(), 9))
                && count > text.length()
                && text.lines().count() >= 1L;
    }
}
