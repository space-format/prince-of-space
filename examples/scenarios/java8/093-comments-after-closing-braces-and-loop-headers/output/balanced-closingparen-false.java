package com.example.showcase;

class Scenario {
    // Scenario 93: Line comments after the closing brace of a statement, and after wrapped loop headers
    public void scenario93AfterClosingBraces(Path scenario93Source) {
        try {
            read(scenario93Source);
        } catch (IOException scenario93Error) {
            log(scenario93Error);
        }
        // After the catch block.
        try {
            read(scenario93Source);
        } finally {
            close();
        }
        // After the finally block.
        if (scenario93Source == null) {
            return;
        } else {
            write(scenario93Source);
        }
        // After the else block.
        if (scenario93Source == null) {
            return;
        } else if (scenario93Source.isEmpty()) {
            return;
        }
        // After the else if block.
        do {
            step();
        } while (scenario93Source.hasNext());
        // After the closing do-while.
    }

    public void scenario93WrappedLoopHeaders(List<String> scenario93Items) {
        while (scenario93Items.size() > scenario93Limit()
                && scenario93Items.get(0) != null
                && scenario93Items.get(1) != null) {
            scenario93Items.remove(0);
        }
        // After a wrapped while.
        for (int scenario93Index = 0; scenario93Index < scenario93Items.size() && scenario93Index < 10; scenario93Index++) {
            count(scenario93Index);
        }
        // After a wrapped for.
        for (String scenario93Item : scenario93Items.stream().filter(Objects::nonNull).collect(Collectors.toList())) {
            use(scenario93Item);
        }
        // After a wrapped for-each.
        scenario93Done();
    }

    public void scenario93CommentsEndingBlocks(Runnable scenario93Task, int scenario93Count) {
        scenario93Run(() -> {
            if (scenario93Task != null) {
                scenario93Task.run();
            } else {
                scenario93Task.cancel();
            }
            // After the closing line in the lambda body.

            // A comment that ends the lambda body, after one blank line.
        });
        for (int scenario93I = 0; scenario93I < scenario93Count; scenario93I++) {
            step(scenario93I);

            // A comment that ends the block, after one blank line.
        }
    }
}
