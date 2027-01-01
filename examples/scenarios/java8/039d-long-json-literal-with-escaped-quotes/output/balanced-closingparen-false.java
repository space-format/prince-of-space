package com.example.showcase;

class Scenario {
    // Scenario 39d: Long JSON literal with escaped quotes
    public String longEscapedJsonLiteral() {
        return "{\"string\":\"bar\",\"int\":3,\"long\":3456789123,\"float\":3.142,\"double\":3."
                + "141592653589793,\"true\":true,\"false\":false,\"null\":null}";
    }
}
