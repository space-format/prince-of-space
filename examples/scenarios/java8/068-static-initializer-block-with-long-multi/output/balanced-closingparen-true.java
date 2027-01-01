package com.example.showcase;

class Scenario {
    // Scenario 68: Static initializer block with long multi-statement body
    static final class Scenario68StaticInitializerHolder {
        static final java.util.Map<String, java.util.List<String>> SCENARIO68_TABLE =
                new java.util.HashMap<String, java.util.List<String>>();

        static {
            SCENARIO68_TABLE.put(
                    "alpha-showroom-scenario68-extra-long-symbolic-handle",
                    java.util.Arrays.asList(
                            "showroom-scenario68-alpha-payload-extra-long-symbolic-handle-one",
                            "showroom-scenario68-alpha-payload-extra-long-symbolic-handle-two"
                    )
            );
            SCENARIO68_TABLE.put(
                    "bravo-showroom-scenario68-extra-long-symbolic-handle",
                    java.util.Arrays.asList(
                            "showroom-scenario68-bravo-payload-extra-long-symbolic-handle-one",
                            "showroom-scenario68-bravo-payload-extra-long-symbolic-handle-two"
                    )
            );
            if (SCENARIO68_TABLE.size() < 2) {
                throw new IllegalStateException("scenario68-static-init-extra-long-symbolic-handle");
            }
        }
    }
}
