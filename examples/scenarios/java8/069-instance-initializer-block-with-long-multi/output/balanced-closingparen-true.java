package com.example.showcase;

class Scenario {
    // Scenario 69: Instance initializer block with long multi-statement body
    static final class Scenario69InstanceInitializerHolder {
        final java.util.List<String> scenario69TagsExtraLongSymbolicHandle = new java.util.ArrayList<String>();

        {
            scenario69TagsExtraLongSymbolicHandle.add(
                    "showroom-scenario69-instance-init-extra-long-symbolic-handle-alpha"
            );
            scenario69TagsExtraLongSymbolicHandle.add(
                    "showroom-scenario69-instance-init-extra-long-symbolic-handle-bravo"
            );
            scenario69TagsExtraLongSymbolicHandle.add(
                    "showroom-scenario69-instance-init-extra-long-symbolic-handle-charlie"
            );
            if (scenario69TagsExtraLongSymbolicHandle.isEmpty()) {
                throw new IllegalStateException("scenario69-instance-init-extra-long-symbolic-handle");
            }
        }
    }
}
