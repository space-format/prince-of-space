package com.example.showcase;

class Scenario {
    // Scenario 86: Trailing line comments in array initializers print once, after each row's final value
    public static final int[] SCENARIO86_ROWS = {
            1,
            2, // first row
            3,
            4 // second row
    };
    private static final byte[] SCENARIO86_RANGES = {
            (byte) 0x0A,
            0,
            0,
            0,
            /**/ (byte) 0xFF,
            0,
            0,
            0, // 10.0.0.0/8
            (byte) 0xAC,
            (byte) 0x10,
            0,
            0,
            /**/ (byte) 0xFF,
            (byte) 0xF0,
            0,
            0 // 172.16.0.0/12
    };

    public String[] scenario86MixedSeparators() {
        String[] separators = {
                "alpha",
                "beta", /* first */ /* middle */ // second
                "gamma",
                "delta" // third
        };
        return separators;
    }
}
