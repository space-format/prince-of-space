package com.example.showcase;

class FormatterShowcase {
    // Scenario 36: Constructor chaining with long argument list
    public FormatterShowcase(String legacyFieldOnly, List<String> itemsOnly, boolean validate) {
        this(
                legacyFieldOnly,
                itemsOnly,
                java.util.Collections.emptyMap(),
                validate,
                "en-US",
                java.util.concurrent.ForkJoinPool.commonPool()
        );
    }
}
