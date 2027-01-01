package com.example.showcase;

class Scenario {
    // Scenario 30: Sequenced collections
    public void demonstrateSequencedCollections() {
        var list = List.of("first", "second", "third", "fourth", "fifth");
        var first = list.getFirst();
        var last = list.getLast();
        var reversed = list.reversed();
        System.out.println("First: " + first + ", Last: " + last);
        reversed.forEach(System.out::println);
    }
}
