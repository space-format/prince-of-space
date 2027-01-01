package com.example.showcase;

class Scenario {
    // Scenario 27: Switch with guards (when clauses)
    public String classifyShape(Shape shape) {
        return switch (shape) {
            case Shape.Circle(var r) when r > 100 -> "large circle";
            case Shape.Circle(var r) when r > 10 -> "medium circle";
            case Shape.Circle c -> "small circle";
            case Shape.Rectangle(var w, var h) when w == h -> "square with side " + w;
            case Shape.Rectangle(var w, var h) when w > h * 2 -> "wide rectangle " + w + " by " + h;
            case Shape.Rectangle r -> "rectangle " + r.width() + " by " + r.height();
            case Shape.Triangle(var b, var h) when b * h / 2 > 1000 -> "large triangle";
            case Shape.Triangle t -> "triangle with base " + t.base();
        };
    }
}
