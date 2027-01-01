package com.example.showcase;

class Scenario {
    // Scenario 78: Sealed class with long permits clause and final subclasses
    static sealed class Scenario78SealedHierarchyRoot
            permits Scenario78SealedHierarchyRoot.AlphaExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.BravoExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.CharlieExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.DeltaExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.EchoExtraLongSymbolicHandle
    {
        protected final String tagExtraLongSymbolicHandle;

        Scenario78SealedHierarchyRoot(String tagExtraLongSymbolicHandle) {
            this.tagExtraLongSymbolicHandle = tagExtraLongSymbolicHandle;
        }

        static final class AlphaExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            AlphaExtraLongSymbolicHandle() {
                super("alpha-showroom-scenario78-tail");
            }
        }

        static final class BravoExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            BravoExtraLongSymbolicHandle() {
                super("bravo-showroom-scenario78-tail");
            }
        }

        static final class CharlieExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            CharlieExtraLongSymbolicHandle() {
                super("charlie-showroom-scenario78-tail");
            }
        }

        static final class DeltaExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            DeltaExtraLongSymbolicHandle() {
                super("delta-showroom-scenario78-tail");
            }
        }

        static final class EchoExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            EchoExtraLongSymbolicHandle() {
                super("echo-showroom-scenario78-tail");
            }
        }
    }
}
