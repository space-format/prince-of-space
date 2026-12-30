package com.example.showcase;

class Scenario {
    // Scenario 45: Switch entry with long guard (line length)
    public String switchLongGuard(Object o) {
        return switch (o) {
            case String s
                    when s.length() > 0
                            && legacyField != null
                            && !legacyField.isBlank()
                            && items != null
                            && !items.isEmpty()
                            && s.contains(legacyField)
                            && s.trim().toLowerCase().startsWith("prefix") -> "string-match";
            default -> "other";
        };
    }
}
