package com.example.showcase;

class Scenario {
    // Scenario 71: Method with long throws clause (multiple distinct exception types)
    public void scenario71MethodWithLongThrowsClause(String inputExtraLongSymbolicHandle)
            throws
                    java.io.IOException,
                    java.lang.IllegalStateException,
                    java.lang.IllegalArgumentException,
                    java.lang.UnsupportedOperationException,
                    java.util.concurrent.TimeoutException,
                    java.lang.ClassNotFoundException {
        if (inputExtraLongSymbolicHandle == null) {
            throw new IllegalArgumentException("scenario71-input-extra-long-symbolic-handle");
        }
    }
}
