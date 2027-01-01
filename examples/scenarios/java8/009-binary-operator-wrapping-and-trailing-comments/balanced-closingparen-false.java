package com.example.showcase;

class Scenario {
    // Scenario 9: Binary operator wrapping and trailing comments
    public boolean isValid() {
        return legacyField != null
                && !legacyField.isEmpty()
                && items != null
                && !items.isEmpty()
                && items.stream().allMatch(item -> item != null && !item.isEmpty())
                && complexGenericField != null
                && complexGenericField.size() > 0;
    }

    public void updateTagIndex(int[] tagIdxMultipliers, int[][] tagValues, int i) {
        // +1 to account for "no value" (omitted tag)
        tagIdxMultipliers[i] = tagIdxMultipliers[i - 1] * (tagValues[i - 1].length + 1);
    }
}
