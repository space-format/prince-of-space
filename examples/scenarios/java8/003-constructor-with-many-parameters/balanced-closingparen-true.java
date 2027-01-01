package com.example.showcase;

class FormatterShowcase {
    // Scenario 3: Constructor with many parameters
    public FormatterShowcase(
            String legacyField,
            List<String> items,
            Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField,
            boolean validateOnConstruction,
            String defaultLocale,
            ExecutorService executorService
    ) {
        this.legacyField = legacyField;
        this.items = items;
        this.complexGenericField = complexGenericField;
        this.executorService = executorService;
        if (validateOnConstruction) {
            validate(defaultLocale);
        }
    }
}
