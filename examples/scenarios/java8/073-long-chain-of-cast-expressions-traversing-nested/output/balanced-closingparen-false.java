package com.example.showcase;

class Scenario {
    // Scenario 73: Long chain of cast expressions traversing nested generic data
    public int scenario73CastChainsAcrossNestedGenerics(Object payloadExtraLongSymbolicHandle) {
        return ((java.lang.Number) ((java.util.Map.Entry<?, ?>) ((java.util.List<?>) payloadExtraLongSymbolicHandle)
                    .get(0))
                    .getValue())
                    .intValue()
                + ((java.lang.CharSequence) ((java.util.Map.Entry<?, ?>) ((java.util.List<?>) payloadExtraLongSymbolicHandle)
                    .get(1))
                    .getKey())
                    .length();
    }
}
