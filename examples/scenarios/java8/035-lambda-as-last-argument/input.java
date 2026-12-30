package com.example.showcase;

class Scenario {
    // Scenario 35: Lambda as last argument (non-chain call)
    public void sortWithComparator() {
        java.util.Collections.sort(
                items, (String a, String b) -> {
                    return a.compareToIgnoreCase(b);
                });
    }
}
