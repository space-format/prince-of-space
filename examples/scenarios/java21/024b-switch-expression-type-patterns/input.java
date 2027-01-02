package com.example.showcase;

class Scenario {
    // Scenario 24b: Switch expression with type patterns
    public double getScaleFactor(Shape shape) {
        return switch (shape) {
            case Shape.Circle c -> c.radius() > 100 ? 0.5 : 1.0;
            case Shape.Rectangle r -> r.width() == r.height() ? 1.0 : 0.75;
            case Shape.Triangle t -> 1.0;
        };
    }
}
