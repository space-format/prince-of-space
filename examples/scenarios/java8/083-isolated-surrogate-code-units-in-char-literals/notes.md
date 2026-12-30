A regression guard for #131: isolated surrogates are re-emitted as printable Unicode escapes, so the output survives a strict UTF-8 round trip instead of degrading to `?`.
