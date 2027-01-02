package com.example.showcase;

import java.util.concurrent.Executors;

class Scenario {
    // Scenario 28: Virtual threads
    public void processWithVirtualThreads(List<String> urls) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = urls
                .stream()
                .map(url -> executor.submit(() -> fetchAndProcess(url)))
                .toList();
            for (var future : futures) {
                var result = future.get();
                System.out.println("Processed: " + result);
            }
        }
    }
}
