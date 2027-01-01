package com.example.showcase;

class Scenario {
    // Scenario 24: Switch expressions
    public double getScaleFactor(String shapeType) {
        return switch (shapeType) {
            case "circle" -> 1.0;
            case "rectangle" -> 0.75;
            case "triangle" -> 1.0;
            default -> 1.0;
        };
    }
}
