package com.example.showcase;

class Scenario {
    // Scenario 91: Comments at the end of an annotation type body
    @interface Scenario91Endpoint {
        String path();

        int timeoutMillis() default 500;
        // Query parameters bind separately
    }

    @interface Scenario91Internal {
        // A marker: it needs no elements
    }
}
