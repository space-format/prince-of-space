package com.example.showcase;

class Scenario {
    // Scenario 65b: Switch expression branches with long handles
    public String scenario65SwitchExpressionBranches(String scenario65MetricHandle) {
        return switch (scenario65MetricHandle) {
            case "alpha-showroom-scenario65-metric-extra-long-handle" -> "A";
            case "bravo-showroom-scenario65-metric-extra-long-handle" -> "B";
            case "charlie-showroom-scenario65-metric-extra-long-handle" -> "C";
            default -> scenario65MetricHandle == null
                    ? "unknown-showroom-scenario65-default-extra-long-handle"
                    : scenario65MetricHandle.toUpperCase(java.util.Locale.ROOT);
        };
    }
}
