package com.example.showcase;

class Scenario {
    // Scenario 4b: Line comment between parameters, printed once
    private static // null if no security check is needed
    Object newInstance(Class<?> caller, java.lang.reflect.Constructor<?> constructor) {
        return create(caller, constructor);
    }
}
