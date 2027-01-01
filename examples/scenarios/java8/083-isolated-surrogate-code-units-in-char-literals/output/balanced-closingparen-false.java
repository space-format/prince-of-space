package com.example.showcase;

class Scenario {
    // Scenario 83: Isolated surrogate code units in char literals are re-emitted as Unicode escapes
    private char scenario83HighSurrogate = '\uD801';
    private char scenario83LowSurrogate = '\uDC01';
}
