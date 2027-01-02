import java.io.IOException;

class FormatterShowcase {
    // Scenario 95: comments after member braces and before keywords
    static {
        scenario95Load();
    } // After a static initializer.

    FormatterShowcase() {
        scenario95Start();
    } // After a constructor.

    void scenario95Dispatch(int scenario95Kind) throws IOException {
        switch (scenario95Kind) {
            case 1 -> {
                scenario95Open();
            } // After an arrow rule.
            default -> {
            } // After an empty arrow rule.
        } // After a switch.
        try {
            scenario95Read();
        } // Before catch.
        catch (IOException scenario95Error) {
            scenario95Log(scenario95Error);
        } // Before finally.
        finally {
            scenario95Close();
        }
        try {
            scenario95Read();
        }
        // On its own line before catch.
        catch (IOException scenario95Error) {
            scenario95Log(scenario95Error);
        }
        // On its own line before finally.
        finally {
            scenario95Close();
        }
        do {
            scenario95Step();
        } // Before while.
        while (scenario95HasNext());
        do {
            scenario95Step();
        }
        // On its own line before while.
        while (scenario95HasNext());
    } // After a method.

    void scenario95EndOfSwitch(int scenario95Kind) {
        switch (scenario95Kind) {
            // Nothing to handle yet.
        } // After a switch with no cases.
        switch (scenario95Kind) {
            case 1 -> scenario95Open();
                /**
                 * More cases go here.
                 */
        } // After a comment below the last rule.
    }

    enum Scenario95Mode {
        FAST {
            void scenario95Run() {}
        } // After an enum constant body.
    } // After an enum.

    record Scenario95Range(int from, int to) {
        Scenario95Range {
            scenario95Check(from, to);
        } // After a compact constructor.
    } // After a record.

    interface Scenario95Listener {
    } // After an interface.

    @interface Scenario95Tag {
    } // After an annotation type.
}
