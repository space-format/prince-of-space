package com.example.showcase;

class Scenario {
    // Scenario 87: Trailing comments on nested method-chain receivers
    public String scenario87ReceiverComments(String input) {
        return String //
            .valueOf(input)
            .concat(String // retain the suffix
                .valueOf("!")
                .trim())
            .trim();
    }
}
