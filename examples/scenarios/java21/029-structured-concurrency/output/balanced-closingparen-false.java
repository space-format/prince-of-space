package com.example.showcase;

import java.util.concurrent.StructuredTaskScope;

class Scenario {
    // Scenario 29: Structured concurrency
    record LoadedProfile(String name, List<String> orders, double balance) {}

    public LoadedProfile loadUserProfile(String userId) throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var nameTask = scope.fork(() -> fetchUserName(userId));
            var ordersTask = scope.fork(() -> fetchUserOrders(userId));
            var balanceTask = scope.fork(() -> fetchUserBalance(userId));
            scope.join().throwIfFailed();
            return new LoadedProfile(nameTask.get(), ordersTask.get(), balanceTask.get());
        }
    }
}
