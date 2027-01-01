package com.example.showcase;

class Scenario {
    // Scenario 66: Arrow case blocks with a line comment after each closing brace
    public void scenario66ArrowCaseBlocks(String scenario66Kind) {
        switch (scenario66Kind) {
            case "alpha" -> {
                scenario66Step();
            }
            // After the closing brace of the first arrow case block.
            case "bravo" -> {
                scenario66Step();
            }
            // After the closing brace of the second arrow case block.
            default -> scenario66Step();
        }
    }
}
