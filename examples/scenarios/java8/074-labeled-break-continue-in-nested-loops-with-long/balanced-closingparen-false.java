package com.example.showcase;

class Scenario {
    // Scenario 74: Labeled break/continue in nested loops with long label identifier
    public int scenario74LabeledBreakContinueInNestedLoops(int[][] dataExtraLongSymbolicHandle) {
        int total = 0;
        showroomScenario74OuterLoopExtraLongLabelHandle: for (
                int outerIndex = 0;
                outerIndex < dataExtraLongSymbolicHandle.length;
                outerIndex++) {
            for (int innerIndex = 0; innerIndex < dataExtraLongSymbolicHandle[outerIndex].length; innerIndex++) {
                if (dataExtraLongSymbolicHandle[outerIndex][innerIndex] < 0) {
                    continue showroomScenario74OuterLoopExtraLongLabelHandle;
                }
                if (dataExtraLongSymbolicHandle[outerIndex][innerIndex] > 1000000) {
                    break showroomScenario74OuterLoopExtraLongLabelHandle;
                }
                total += dataExtraLongSymbolicHandle[outerIndex][innerIndex];
            }
        }
        return total;
    }
}
