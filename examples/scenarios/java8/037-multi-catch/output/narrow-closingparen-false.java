package com.example.showcase;

class Scenario {
    // Scenario 37: Multi-catch
    public void multiCatch() {
        try {
            copyFile(java.nio.file.Paths.get("a"), java.nio.file.Paths.get("b"));
        } catch (
                java.io.IOException
                        | java.lang.IllegalStateException
                        | java.lang.IllegalArgumentException
                        | java.lang.UnsupportedOperationException e) {
            logError("multi-catch", e);
        }
    }
}
