A regression guard for #131: escaped literals are measured at their escaped width, so wrapping never splits an escape sequence.

It also combines a Unicode-escaped backslash with literal backslashes. The compiled value must remain a backslash followed by `n`. A second literal separates isolated high and low surrogates with a backslash; printing the low surrogate's Unicode escape must preserve all three UTF-16 code units. Executable comment-boundary variants are covered by compiler-backed regression tests because some comparison formatters reject those valid inputs.
