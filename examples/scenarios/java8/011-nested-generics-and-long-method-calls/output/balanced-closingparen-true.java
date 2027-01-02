package com.example.showcase;

class Scenario {
    // Scenario 11: Nested generics and long method calls
    public Map<String, List<String>> groupByFirstLetter() {
        return items
            .stream()
            .filter(item -> item != null && !item.isEmpty())
            .collect(Collectors.groupingBy(
                    item -> String.valueOf(item.charAt(0)).toUpperCase(),
                    Collectors.mapping(String::toLowerCase, Collectors.toList())
            ));
    }
}
