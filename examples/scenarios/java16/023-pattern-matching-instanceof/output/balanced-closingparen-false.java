package com.example.showcase;

class Scenario {
    // Scenario 23: Pattern matching instanceof
    public String describeShape(Shape shape) {
        if (shape instanceof Shape.Circle circle) {
            return "Circle with radius " + circle.radius() + " and area " + String.format("%.2f", circle.area());
        } else if (shape instanceof Shape.Rectangle rect && rect.width() == rect.height()) {
            return "Square with side " + rect.width();
        } else if (shape instanceof Shape.Rectangle rect) {
            return "Rectangle " + rect.width() + " by " + rect.height();
        } else if (shape instanceof Shape.Triangle tri) {
            return "Triangle with base " + tri.base() + " and height " + tri.height();
        } else {
            return "Unknown shape";
        }
    }
}
