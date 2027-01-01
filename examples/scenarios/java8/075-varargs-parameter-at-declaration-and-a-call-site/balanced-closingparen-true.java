package com.example.showcase;

class Scenario {
    // Scenario 75: Varargs parameter at declaration and a call site that wraps
    public String scenario75VarargsParameterListAtDeclarationAndCallSite(
            String headExtraLongSymbolicHandle,
            String middleExtraLongSymbolicHandle,
            String... trailingExtraLongSymbolicHandles
    ) {
        return headExtraLongSymbolicHandle
                + middleExtraLongSymbolicHandle
                + java.util.Arrays.toString(trailingExtraLongSymbolicHandles);
    }

    public String scenario75VarargsCallSiteWithLongArguments() {
        return scenario75VarargsParameterListAtDeclarationAndCallSite(
                "alpha-showroom-scenario75-extra-long-symbolic-handle",
                "bravo-showroom-scenario75-extra-long-symbolic-handle",
                "charlie-showroom-scenario75-extra-long-symbolic-handle",
                "delta-showroom-scenario75-extra-long-symbolic-handle",
                "echo-showroom-scenario75-extra-long-symbolic-handle"
        );
    }
}
