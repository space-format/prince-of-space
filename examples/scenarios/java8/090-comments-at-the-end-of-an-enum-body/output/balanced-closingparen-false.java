package com.example.showcase;

class Scenario {
    // Scenario 90: Comments at the end of an enum body
    enum Scenario90Mode {
        READ,
        WRITE
        // Append is not supported yet
    }

    enum Scenario90Region {
        APAC,
        EMEA
        // The Americas move here after the cutover
    }

    enum Scenario90Priority {
        LOW,
        HIGH
        /* The scheduler maps these to queue names */
    }

    enum Scenario90Channel {
        STABLE(443),
        PREVIEW(8443);
        private final int port;

        Scenario90Channel(int port) {
            this.port = port;
        }

        int port() {
            return port;
        }
        // Nightly builds have no channel
        // because they are never published
    }
}
