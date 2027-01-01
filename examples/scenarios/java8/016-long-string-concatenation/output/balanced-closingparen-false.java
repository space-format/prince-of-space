package com.example.showcase;

class Scenario {
    // Scenario 16: Long string concatenation
    public String buildMessage() {
        String traditional = "Hello "
                + legacyField
                + ", you have "
                + items.size()
                + " items in your collection. "
                + "Please review them at your earliest convenience. "
                + "If you have any questions, please contact support.";
        return traditional;
    }
}
