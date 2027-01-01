package com.example.showcase;

class Scenario {
    // Scenario 39: Long assert message
    public void longAssert() {
        assert legacyField != null && items != null && !items.isEmpty() : 
                "legacyField and items must be populated before calling longAssert in production systems "
                + "with strict validation rules enabled";
    }
}
