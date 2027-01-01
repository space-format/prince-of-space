package com.example.showcase;

class Scenario {
    // Scenario 82: Annotation with several long string pairs wraps its pairs before any string literal is split
    @Generated(
            value = "com.amazing.super.awesome.CodeGenerator",
            date = "2026-10-21T02:26:43Z",
            comments = "I've always wanted to be cool"
    )
    static class Scenario82GeneratedAnnotationWrap {
    }

    @SuppressWarnings(
            value = "this particular suppression token is intentionally long to overflow the line limit when "
            + "inline now or wrapped"
    )
    static class Scenario82SinglePairAnnotationWrap {
    }

    @SuppressWarnings(
            "this particular suppression token is intentionally long to overflow the line limit when "
            + "inline now or wrapped"
    )
    static class Scenario82SingleMemberAnnotationWrap {
    }
}
