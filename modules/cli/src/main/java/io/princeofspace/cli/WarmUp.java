package io.princeofspace.cli;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;

import java.util.concurrent.Executor;

/**
 * Formats a sample before the first request, so that Java has loaded and compiled the formatter by then.
 *
 * <p>The sample uses the common parts of the language. Code it does not use is loaded on its first real use.
 */
final class WarmUp {
    /** The first round gives most of the gain. Each later one adds less, as Java compiles what runs often. */
    static final int ROUNDS = 5;

    static final String SAMPLE = """
            package sample;

            import java.util.*;
            import static java.util.stream.Collectors.toList;

            /** Javadoc. */
            @SuppressWarnings({"unchecked", "rawtypes"})
            public abstract class Sample<T extends Comparable<T>> extends Base<T> implements Runnable, AutoCloseable {
                private static final Map<String, List<Integer>> VALUES = new HashMap<>();
                private final int[] numbers = {1, 2, 3}, more = new int[4];
                enum Kind { FIRST("a"), SECOND("b") { @Override int size() { return 2; } }; Kind(String name) {} int size() { return 1; } }
                record Point(int x, int y) { Point { if (x < 0) throw new IllegalArgumentException("negative: " + x); } }
                sealed interface Shape permits Circle {}
                static final class Circle implements Shape { double radius = 1.5e3; }
                @interface Marker { String value() default "none"; }

                /* block comment */
                protected Sample(final String firstArgument, final List<? super T> secondArgument, int... remaining) throws java.io.IOException {
                    super(firstArgument); this.total = remaining.length; // trailing comment
                }

                public <R> List<R> convert(Collection<? extends T> input, java.util.function.Function<? super T, ? extends R> mapper) {
                    return input.stream().filter(item -> item != null && !seen.contains(item)).map(mapper).sorted(Comparator.comparing(Object::toString)).collect(toList());
                }

                @Override public void run() {
                    long count = 0L; var text = \"""
                        text block
                        \""";
                    for (int i = 0, j = 10; i < j; i++, j--) { count += (i % 2 == 0) ? i << 1 : -j; }
                    for (String key : VALUES.keySet()) { if (key.isEmpty()) continue; else if (key.length() > 3) break; else count--; }
                    while (count > 0) { do { count /= 2; } while (count > 100); }
                    try (var stream = open("name", 'c', true); reader) { stream.read(); } catch (IllegalStateException | java.io.IOException e) { throw new RuntimeException("A message that is long enough to need wrapping: " + e.getMessage() + ", count " + count, e); } finally { close(); }
                    switch (kind) { case FIRST: count = 1; break; default: return; }
                    int size = switch (kind) { case FIRST -> 1; case SECOND -> { yield 2; } };
                    Object created = new Object() { @Override public String toString() { return (String) super.toString(); } };
                    if (created instanceof Point point && point.x() > 0) synchronized (this) { assert size > 0 : "size"; }
                    Runnable task = () -> { outer: while (true) break outer; };
                    callWithManyArguments(firstArgument, secondArgument.getValue(), new int[]{1, 2}, VALUES.get("key").get(0), this::run, text);
                }
            }
            """;

    private WarmUp() {}

    /** Formats the sample {@code rounds} times; a request that arrives meanwhile waits for one round at most. */
    static void run(Executor executor, int rounds) {
        if (rounds > 0) {
            new Formatter(FormatterConfig.defaults()).formatResult(SAMPLE);
            executor.execute(() -> run(executor, rounds - 1));
        }
    }
}
