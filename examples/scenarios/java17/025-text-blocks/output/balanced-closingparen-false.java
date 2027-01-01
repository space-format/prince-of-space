package com.example.showcase;

class Scenario {
    // Scenario 25: Text blocks
    public String generateReport() {
        return """
                Report for %s
                =============


                {

                Items: %d
                Status: %s

                }
                """
            .formatted(legacyField, items.size(), isValid() ? "valid" : "invalid");
    }
}
