package com.example.showcase;

class Scenario {
    // Scenario 49: Deeply nested chained calls (2-3 levels)
    public boolean deeplyNestedChainOperations(String query) {
        return items
            .stream()
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(s -> s
                .toLowerCase()
                .chars()
                .mapToObj(ch -> String.valueOf((char) ch))
                .collect(Collectors.joining())
                .trim())
            .filter(s -> s.length() > 3)
            .map(s -> Arrays
                .stream(s.split("-"))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .map(part -> part
                    .toLowerCase()
                    .replace("_", "")
                    .replace(".", "")
                    .substring(0, Math.min(part.length(), 12)))
                .collect(Collectors.joining("-")))
            .map(s -> Arrays
                .stream(s.split(":"))
                .map(segment -> segment.trim().toLowerCase())
                .collect(Collectors.joining(":")))
            .anyMatch(s -> s.contains(query.toLowerCase().trim())
                    && s
                        .chars()
                        .mapToObj(c -> String.valueOf((char) c))
                        .collect(Collectors.joining())
                        .startsWith(query.substring(0, Math.min(query.length(), 3)).toLowerCase()));
    }
}
