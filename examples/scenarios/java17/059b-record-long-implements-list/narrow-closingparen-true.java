package com.example.showcase;

class Scenario {
    // Scenario 59b: Record with long implements list
    record Scenario59ShipmentLedger(
            java.util.Optional<String> ledgerKeyPlaceholderExtraLongSymbolicHandle,
            java.time.Instant capturedAtSymbolicInstantHandlePlaceholderExtraTail
    )
            implements
                    Comparable<Scenario59ShipmentLedger>,
                    java.io.Serializable,
                    java.util.function.Supplier<String>,
                    Runnable
    {
        @Override
        public int compareTo(Scenario59ShipmentLedger peer) {
            return ledgerKeyPlaceholderExtraLongSymbolicHandle
                .orElse("")
                .compareTo(peer.ledgerKeyPlaceholderExtraLongSymbolicHandle.orElse(""));
        }

        @Override
        public String get() {
            return ledgerKeyPlaceholderExtraLongSymbolicHandle.orElse("")
                    + capturedAtSymbolicInstantHandlePlaceholderExtraTail.toString();
        }

        @Override
        public void run() {}
    }
}
