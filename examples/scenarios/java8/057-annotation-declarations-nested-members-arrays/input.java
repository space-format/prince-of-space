package com.example.showcase;

class Scenario {
    // Scenario 57: Annotation declarations, nested members, arrays, mixed comments inside array literals
    @Scenario57Shelf(descriptors =
            {"showroom-scenario57-descriptor-alpha-symbolic-handle",
                    /*
                     * Annotation array element block commentary must stay anchored when lists wrap across lines.
                     */
                    "showroom-scenario57-descriptor-bravo-symbolic-handle" /* descriptor */,
                    "showroom-scenario57-descriptor-charlie-symbolic-handle" /* descriptor */
                    // Closing-array comment remains inside the annotation value
                    }) /* shelf */
    @SuppressWarnings({"deprecation", "unchecked", "rawtypes", "unused"}) // Warning categories.
    public void scenario57AnnotatedMethodWithBuckets() {}
}
