package com.example.showcase;

class Scenario {
    // Scenario 13: Annotation placement
    @Override
    @SuppressWarnings("unchecked")
    /**
     * Compares showcases by their legacy field.
     */
    public int compareTo(FormatterShowcase other) {
        return this.legacyField.compareTo(other.legacyField);
    }

    public static @Deprecated String annotationBetweenModifiers() {
        return "legacy";
    }

    public @Deprecated String annotationOnFollowingLine() {
        return legacyField;
    }
}
