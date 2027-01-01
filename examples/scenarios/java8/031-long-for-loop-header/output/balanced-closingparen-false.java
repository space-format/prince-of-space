package com.example.showcase;

class Scenario {
    // Scenario 31: Long for-loop header
    public int sumWithLongForHeader() {
        int sum = 0;
        for (
                int i = 0, j = 0;
                i < items.size() && j < items.size() && legacyField != null && legacyField.length() > 0;
                i++, j++) {
            sum += i + j;
        }
        return sum;
    }
}
