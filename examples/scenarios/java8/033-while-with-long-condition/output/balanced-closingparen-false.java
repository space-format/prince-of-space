package com.example.showcase;

class Scenario {
    // Scenario 33: While with long condition
    public int drainWhileLong(int start) {
        int i = start;
        while (i < items.size()
                && legacyField != null
                && !legacyField.isEmpty()
                && items.stream().skip(i).findFirst().isPresent()
                && complexGenericField != null) {
            i++;
        }
        return i;
    }
}
