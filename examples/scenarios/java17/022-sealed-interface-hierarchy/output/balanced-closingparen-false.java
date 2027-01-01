package com.example.showcase;

class Scenario {
    // Scenario 22: Sealed interface hierarchy
    sealed interface Shape permits Shape.Circle, Shape.Rectangle, Shape.Triangle {
        double area();

        record Circle(double radius) implements Shape {
            @Override
            public double area() {
                return Math.PI * radius * radius;
            }
        }

        record Rectangle(double width, double height) implements Shape {
            @Override
            public double area() {
                return width * height;
            }
        }

        record Triangle(double base, double height) implements Shape {
            @Override
            public double area() {
                return 0.5 * base * height;
            }
        }
    }
}
