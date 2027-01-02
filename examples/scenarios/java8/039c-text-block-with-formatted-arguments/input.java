package com.example.showcase;

class Scenario {
    // Scenario 39c: Text block with formatted arguments
    public void textBlockFormattedMessage(String a, String b, String c) {
        throw new IllegalStateException(
                ("Package-private method [%s] declared in class [%s] cannot be advised by "
                                + "CGLIB-proxied handler class [%s], because it is effectively private.")
                        .formatted(a, b, c));
    }
}
