package com.example.showcase;

class Scenario {
    // Scenario 4b: Line comment between parameters, printed once
    private static Object newInstance(Class<?> caller, // null if no security check is needed
            java.lang.reflect.Constructor<?> constructor) {
        return create(caller, constructor);
    }
}
