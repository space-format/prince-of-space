package com.example.showcase;

class Scenario {
    // Scenario 56: Wrapped call with comments interleaved in argument list
    public String scenario56WrappedCommentsInArgumentList() {
        return mergeSymbolicScenario56Arguments(
                "showroom-scenario-56-arg-alpha-long-symbolic-prefix",
                // Comment between positional arguments anchors ordering across format(format(x)) passes
                "showroom-scenario-56-arg-bravo-long-symbolic-middle",
                "showroom-scenario-56-arg-charlie-long-symbolic-near-tail",
                // Trailing-arg comment anchors the delimiter region before closing paren formatting
                "showroom-scenario-56-arg-delta-long-symbolic-suffix"
                // Closing-list comment remains inside the call
        );
    }

    public String scenario56DistinctLineCommentsOnCallAndArgument(String value, String suffix) {
        return value
            // This comment describes the concat call.
            .concat(
                    // This comment describes its argument.
                    suffix)
            .trim();
    }

    public String scenario56DistinctBlockCommentsOnCallAndArgument(String value, String suffix) {
        return value
            /* This comment describes the concat call. */
            .concat(
                    /* This comment describes its argument. */
                    suffix)
            .trim();
    }

    public String scenario56TrailingLineCommentAfterSoleArgument(String value, String suffix) {
        return value
            .concat(suffix
            // This comment follows the sole argument.
            )
            .trim();
    }

    public String scenario56TrailingBlockCommentAfterSoleArgument(String value, String suffix) {
        return value.concat(suffix /* This comment follows the sole argument. */).trim();
    }

    public long scenario56InlineCommentsInEmptyCalls() {
        return items.stream(/* All items. */).count(/* Count items. */);
    }

    public String scenario56InlineCommentsBetweenTokens() {
        String /* domain */ serviceName = null /* use default */;
        return mergeSymbolicScenario56Arguments(
                null /* serviceName */,
                serviceName /* serviceName */,
                "operation",
                "resource"
        ) /* combined */; /* result */ // Keep this result suffix after the semicolon.
    }

    private String mergeSymbolicScenario56Arguments(String alpha, String bravo, String charlie, String delta) {
        return alpha + bravo + charlie + delta;
    }

    @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
    @java.lang.annotation.Target({java.lang.annotation.ElementType.METHOD})
    private @interface Scenario57Shelf {
        /**
         * Token bucket with long literals that stress-wrap inside annotation parentheses.
         */
        String[] descriptors();
    }
}
