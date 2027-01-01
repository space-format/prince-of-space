package com.example.showcase;

class Scenario {
    // Scenario 66: Arrow case block with a line comment after a closing line inside it
    public void scenario66ArrowCaseBlocks(String scenario66Kind) {
        switch (scenario66Kind) {
            case "alpha" -> {
                if (scenario66Ready()) {
                    scenario66Step();
                } else {
                    scenario66Step();
                }
                // After the closing line of the statement in one arrow case block.
            }
            default -> scenario66Step();
        }
    }
}
