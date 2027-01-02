package com.example.showcase;

class Scenario {
    // Scenario 89: Field groups separated by source blank lines
    static class Scenario89FieldGroups {
        private static final String ROLE_ADMIN = "admin";
        private static final String ROLE_USER = "user";

        // Limits
        // applied per request
        private static final int MAX_ITEMS = 10;

        /**
         * Display name.
         */
        private final String name = "scenario 89";
        @Deprecated
        private int legacyCount;

        private long total;

        long total() {
            return total;
        }
    }
}
