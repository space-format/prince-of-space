package com.example.showcase;

class Scenario {
    // Scenario 63: Nested lambdas crossing scheduling and per-element iteration
    public void scenario63NestedLambdasFanout() {
        items.forEach(
                outerLine ->
                        executorService.submit(() ->
                                items.stream()
                                        .filter(inner -> inner != null && inner.compareTo(outerLine) != 0)
                                        .forEach(innerLine -> {
                                            Runnable scoped = () ->
                                                    System.out.println(innerLine + outerLine + showroomScenario63Tail());
                                            scoped.run();
                                        })));
    }

    private static String showroomScenario63Tail() {
        return "-showroom-scenario63-nested-tail-extra-long-symbolic-handle";
    }
}
