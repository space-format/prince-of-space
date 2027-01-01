package com.example.showcase;

class Scenario {
    // Scenario 77: Enum with abstract method overridden in per-constant body
    enum Scenario77AbstractEnumStrategy {
        EAGER_SCENARIO77_EXTRA_LONG_SYMBOLIC_HANDLE {
            @Override
            public String describe(String inputExtraLongSymbolicHandle) {
                return "eager:"
                        + inputExtraLongSymbolicHandle.toUpperCase(java.util.Locale.ROOT)
                        + ":showroom-scenario77-eager-tail";
            }
        },
        LAZY_SCENARIO77_EXTRA_LONG_SYMBOLIC_HANDLE {
            @Override
            public String describe(String inputExtraLongSymbolicHandle) {
                return inputExtraLongSymbolicHandle == null
                        ? "lazy:absent:showroom-scenario77-lazy-tail"
                        : "lazy:"
                        + inputExtraLongSymbolicHandle.toLowerCase(java.util.Locale.ROOT)
                        + ":showroom-scenario77-lazy-tail";
            }
        };
        public abstract String describe(String inputExtraLongSymbolicHandle);
    }
}
