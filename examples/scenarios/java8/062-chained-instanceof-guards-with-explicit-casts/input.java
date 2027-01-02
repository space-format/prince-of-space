package com.example.showcase;

class Scenario {
    // Scenario 62: Chained instanceof guards with explicit casts (scenario 62b has pattern matching)
    public boolean scenario62InstanceofCastBooleanChain(Object maybeText, Number maybeCardinality) {
        return maybeText instanceof String
                && maybeCardinality instanceof Integer
                && legacyField != null
                && ((String) maybeText).startsWith("showroom-scenario62-prefix-extra-long-symbolic-handle")
                && ((Integer) maybeCardinality).intValue() > ((String) maybeText).length()
                && ((String) maybeText).regionMatches(0, legacyField, 0, Math.min(legacyField.length(), 9));
    }
}
