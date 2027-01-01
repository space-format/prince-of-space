package com.example.showcase;

class Scenario {
    // Scenario 26: Record patterns in switch
    public String serializeShape(Shape shape) {
        return switch (shape) {
            case Shape.Circle(var r) -> "circle:" + r;
            case Shape.Rectangle(var w, var h) -> "rect:" + w + "x" + h;
            case Shape.Triangle(
                    var b,
                    // height above the base
                    var h
            ) -> "tri:" + b + "x" + h;
        };
    }
}
