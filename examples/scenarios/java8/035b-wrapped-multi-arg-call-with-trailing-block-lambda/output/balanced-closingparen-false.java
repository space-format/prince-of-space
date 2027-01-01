package com.example.showcase;

class Scenario {
    // Scenario 35b: Wrapped multi-arg call with trailing block lambda - TDR-021 (header inline, body wraps)
    public String executeWithFallback() {
        return retryRegistry.executeWithFallbackAndCircuitBreakerOnTimeout(longOperationContextDescriptor, () -> {
            loadData();
            return processData();
        });
    }
}
