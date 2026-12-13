package io.princeofspace.gradle

/**
 * Failure messages of the two release guards are searched in release and CI logs, so they keep the
 * wording of the Python scripts they replace, including Python's `repr` of a sorted list.
 */
internal fun pythonStyleList(items: Iterable<String>): String =
    items.sorted().joinToString(prefix = "[", postfix = "]", separator = ", ") { "'$it'" }
