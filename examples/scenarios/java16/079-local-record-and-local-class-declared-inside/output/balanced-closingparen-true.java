package com.example.showcase;

class Scenario {
    // Scenario 79: Local record and local class declared inside a method body
    public String scenario79LocalRecordAndLocalClassInsideMethodBody(String inputExtraLongSymbolicHandle) {
        record Scenario79LocalRecordExtraLongSymbolicHandle(
                String tagExtraLongSymbolicHandle,
                int rankExtraLongSymbolicHandle
        ) {
            String describe() {
                return tagExtraLongSymbolicHandle
                        + ":"
                        + rankExtraLongSymbolicHandle
                        + ":showroom-scenario79-local-record-tail";
            }
        }
        class Scenario79LocalClassExtraLongSymbolicHandle {
            String prefixExtraLongSymbolicHandle = "showroom-scenario79-local-class-prefix-extra-long-handle";

            String compose(String suffixExtraLongSymbolicHandle) {
                return prefixExtraLongSymbolicHandle
                        + ":"
                        + suffixExtraLongSymbolicHandle
                        + ":showroom-scenario79-local-class-tail";
            }
        }
        var localRecord = new Scenario79LocalRecordExtraLongSymbolicHandle(
                inputExtraLongSymbolicHandle,
                inputExtraLongSymbolicHandle == null ? 0 : inputExtraLongSymbolicHandle.length()
        );
        var localClass = new Scenario79LocalClassExtraLongSymbolicHandle();
        return localRecord.describe() + "/" + localClass.compose(inputExtraLongSymbolicHandle);
    }
}
