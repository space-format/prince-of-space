package io.princeofspace.gradle

/**
 * Renders a collection the way a Python list repr does, `['a', 'b']`: release and CI logs are
 * searched for these exact strings, so both guards keep that shape.
 *
 * Items are rendered in the order given. Where a message needs them sorted, the call site sorts,
 * because one guard reports a required order and the other reports a set.
 */
internal fun pythonStyleList(items: Iterable<String>): String =
    items.joinToString(prefix = "[", postfix = "]", separator = ", ") { "'$it'" }
