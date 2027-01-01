package com.example.showcase;

class Scenario {
    // Scenario 4: Method with long parameter list and generics
    public static <T extends Comparable<T>> List<T> filterAndSort(
            List<T> input,
            Predicate<T> predicate,
            java.util.Comparator<T> comparator,
            boolean removeDuplicates,
            int maxResults
    ) {
        java.util.stream.Stream<T> stream = input.stream().filter(predicate).sorted(comparator);
        if (removeDuplicates) {
            stream = stream.distinct();
        }
        return stream.limit(maxResults).collect(Collectors.toList());
    }
}
