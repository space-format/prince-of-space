package io.princeofspace;

import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Repeatable local harness for the wide-node width-measurement work (core #186).
 *
 * <p>Five modes, selected by the first argument:
 *
 * <ul>
 *   <li>{@code bench [--sizes a,b,c] [--warmup N] [--rounds N] [--cases default|multiline|commented] --out
 *       FILE}: times strict formatting of single-line {@code int[]} inputs in {@code BALANCED} and {@code WIDE},
 *       plus a file of simple methods as a neutral baseline. {@code --cases commented} times {@code int[]} inputs
 *       with a comment after each row and after each element. {@code --cases multiline} times a call with
 *       block-lambda arguments and a call with text-block arguments instead, which the stock printer prints
 *       on several lines.
 *   <li>{@code digest ROOT... --out FILE}: records an output digest and an idempotency flag for every
 *       Java file under the roots, under each wrap style, line length and closing-paren setting.
 *   <li>{@code compare-bench BASELINE CHANGED}: prints per-case timing ratios of two {@code bench} reports and
 *       exits with status 1 when an {@code int-array} case is not faster, another case is slower than the noise
 *       tolerance, an output differs, or the reports are empty or cover different cases.
 *   <li>{@code compare-digest BASELINE CHANGED}: lists differing outputs of two {@code digest} reports and
 *       exits with status 1 when any differ or the reports are empty or cover different configurations or files.
 *   <li>{@code format --style S --line-length N [--closing-paren true|false] --in FILE --out FILE}: writes one
 *       file's formatted output, for capturing the exact text a regression test pins.
 * </ul>
 *
 * <p>Run it with {@code ./gradlew :core:widthMeasurementBenchmark -PwidthBenchmarkArgs="<mode> ..."}. It uses only
 * the public API, so the compiled class also times a build that does not contain it: put that build's classes
 * on the classpath in place of this checkout's.
 * Reports are line-based {@code key=value} records so two runs can be compared without a JSON library.
 * Timings come from one JVM on one computer: they show the direction and size of a change between two
 * runs of this same harness, not absolute performance on other hardware.
 */
@SuppressWarnings({"PMD.AssignmentInOperand", "PMD.AvoidLiteralsInIfCondition", "PMD.AvoidDuplicateLiterals"})
public final class WidthMeasurementBenchmark {
    private static final int[] DEFAULT_SIZES = {500, 1000, 2000, 4000};
    private static final int DEFAULT_WARMUP = 5;
    private static final int DEFAULT_ROUNDS = 8;
    private static final int SIMPLE_METHOD_COUNT = 600;
    private static final int[] DIGEST_LINE_LENGTHS = {80, 120};
    private static final boolean[] DIGEST_CLOSING_PAREN = {true, false};
    private static final JavaLanguageLevel DIGEST_LANGUAGE_LEVEL = JavaLanguageLevel.of(25);
    private static final List<WrapStyle> BENCH_STYLES = List.of(WrapStyle.BALANCED, WrapStyle.WIDE);
    private static final String DEFAULT_CASES = "default";
    private static final String MULTILINE_CASES = "multiline";
    private static final String COMMENTED_CASES = "commented";
    private static final String CASES_OPTION = "--cases";
    private static final String OUT_OPTION = "--out";
    private static final String JAVA_SUFFIX = ".java";
    private static final String BUILD_DIRECTORY_SEGMENT = "/build/";
    private static final String REGRESSION_TOLERANCE = "1.1";

    private WidthMeasurementBenchmark() {}

    public static void main(String[] args) throws IOException {
        int status = run(args);
        if (status != 0) {
            System.exit(status);
        }
    }

    private static int run(String[] args) throws IOException {
        if (args.length == 0) {
            usage();
            return 2;
        }
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        return switch (args[0]) {
            case "bench" -> bench(rest);
            case "digest" -> digest(rest);
            case "compare-bench" -> compareBench(rest);
            case "compare-digest" -> compareDigest(rest);
            case "format" -> format(rest);
            default -> {
                usage();
                yield 2;
            }
        };
    }

    private static void usage() {
        System.err.println("""
                usage: WidthMeasurementBenchmark bench [--sizes 500,1000,2000,4000] [--warmup N] [--rounds N] [--cases default|multiline|commented] --out FILE
                       WidthMeasurementBenchmark digest ROOT... --out FILE
                       WidthMeasurementBenchmark compare-bench BASELINE CHANGED
                       WidthMeasurementBenchmark compare-digest BASELINE CHANGED
                       WidthMeasurementBenchmark format --style STYLE --line-length N [--closing-paren true|false] --in FILE --out FILE""");
    }

    // ---- bench ---------------------------------------------------------------------------------

    private record Case(String name, WrapStyle style, int size, String source) {}

    private record Stats(double minMs, double medianMs, double meanMs) {}

    private record Outcome(String sha256, long outputBytes, boolean idempotent) {}

    private static int bench(String[] args) throws IOException {
        int[] sizes = DEFAULT_SIZES;
        int warmup = DEFAULT_WARMUP;
        int rounds = DEFAULT_ROUNDS;
        String caseSet = DEFAULT_CASES;
        Path out = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--sizes" -> sizes = parseInts(args[++i]);
                case "--warmup" -> warmup = Integer.parseInt(args[++i]);
                case "--rounds" -> rounds = Integer.parseInt(args[++i]);
                case CASES_OPTION -> caseSet = args[++i];
                case OUT_OPTION -> out = Path.of(args[++i]);
                default -> {
                    usage();
                    return 2;
                }
            }
        }
        if (out == null || rounds < 1 || warmup < 0) {
            usage();
            return 2;
        }
        List<Case> cases = new ArrayList<>();
        for (WrapStyle style : BENCH_STYLES) {
            switch (caseSet) {
                case DEFAULT_CASES -> {
                    for (int size : sizes) {
                        cases.add(new Case("int-array", style, size, intArraySource(size)));
                    }
                    cases.add(new Case("simple-methods", style, SIMPLE_METHOD_COUNT, simpleMethodsSource(SIMPLE_METHOD_COUNT)));
                }
                case MULTILINE_CASES -> {
                    for (int size : sizes) {
                        cases.add(new Case("block-lambda-args", style, size, blockLambdaArgsSource(size)));
                        cases.add(new Case("text-block-args", style, size, textBlockArgsSource(size)));
                    }
                }
                case COMMENTED_CASES -> {
                    for (int size : sizes) {
                        cases.add(new Case("int-array-row-comments", style, size, commentedArraySource(size, 16)));
                        cases.add(new Case("int-array-element-comments", style, size, commentedArraySource(size, 1)));
                    }
                }
                default -> {
                    usage();
                    return 2;
                }
            }
        }
        Map<WrapStyle, Formatter> formatters = new EnumMap<>(WrapStyle.class);
        for (WrapStyle style : BENCH_STYLES) {
            formatters.put(style, new Formatter(FormatterConfig.builder().wrapStyle(style).build()));
        }

        for (int i = 0; i < warmup; i++) {
            for (Case c : cases) {
                formatters.get(c.style()).format(c.source());
            }
        }
        // Rounds interleave the cases so drift in CPU frequency or JIT state spreads across all of them.
        Map<Case, List<Double>> samples = new LinkedHashMap<>();
        Map<Case, Outcome> outcomes = new LinkedHashMap<>();
        for (int round = 0; round < rounds; round++) {
            for (Case c : cases) {
                Formatter formatter = formatters.get(c.style());
                long start = System.nanoTime();
                String once = formatter.format(c.source());
                double ms = (System.nanoTime() - start) / 1_000_000.0;
                samples.computeIfAbsent(c, k -> new ArrayList<>()).add(ms);
                if (!outcomes.containsKey(c)) {
                    boolean idempotent = formatter.format(once).equals(once);
                    outcomes.put(c, new Outcome(sha256(once), once.getBytes(StandardCharsets.UTF_8).length, idempotent));
                }
            }
        }

        List<String> report = new ArrayList<>();
        report.add(record("META", "mode=bench", "cases=" + caseSet, "java=" + quote(System.getProperty("java.version")),
                "os=" + quote(System.getProperty("os.name") + " " + System.getProperty("os.arch")),
                "warmup=" + warmup, "rounds=" + rounds, "maxHeap=" + Runtime.getRuntime().maxMemory(),
                "maxConvergencePasses=" + maxConvergencePasses()));
        boolean allIdempotent = true;
        for (Case c : cases) {
            Stats stats = summarize(samples.get(c));
            Outcome outcome = outcomes.get(c);
            allIdempotent &= outcome.idempotent();
            report.add(record("RESULT", "case=" + c.name(), "style=" + c.style(), "size=" + c.size(),
                    "minMs=" + millis(stats.minMs()), "medianMs=" + millis(stats.medianMs()),
                    "meanMs=" + millis(stats.meanMs()), "sha256=" + outcome.sha256(),
                    "outputBytes=" + outcome.outputBytes(), "idempotent=" + outcome.idempotent()));
        }
        write(out, report);
        report.forEach(System.out::println);
        return allIdempotent ? 0 : 1;
    }

    /** One unformatted line holding {@code size} signed decimal literals of one to six digits. */
    static String intArraySource(int size) {
        StringBuilder sb = new StringBuilder(size * 9 + 120);
        sb.append("package bench;\n\nfinal class IntArray")
                .append(size)
                .append(" {\n    private static final int[] DATA = {");
        for (int i = 0; i < size; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append((i * 7919) % 200_000 - 100_000);
        }
        sb.append("};\n\n    private IntArray").append(size).append("() {}\n}\n");
        return sb.toString();
    }

    /** An {@code int[]} of {@code size} literals with a line comment after every {@code perRow} of them. */
    static String commentedArraySource(int size, int perRow) {
        StringBuilder sb = new StringBuilder(size * 24 + 160);
        sb.append("package bench;\n\nfinal class CommentedArray {\n    private static final int[] DATA = {\n       ");
        for (int i = 0; i < size; i++) {
            sb.append(' ').append((i * 7919) % 200_000 - 100_000).append(',');
            if ((i + 1) % perRow == 0 || i == size - 1) {
                sb.append(" // up to ").append(i).append("\n       ");
            }
        }
        sb.append(" };\n}\n");
        return sb.toString();
    }

    /** {@code count} small methods in four repeating shapes, each written on one line. */
    static String simpleMethodsSource(int count) {
        StringBuilder sb = new StringBuilder(count * 110 + 80);
        sb.append("package bench;\n\nfinal class SimpleMethods {\n");
        for (int i = 0; i < count; i++) {
            switch (i % 4) {
                case 0 -> sb.append("    int add").append(i).append("(int a, int b) { return a + b; }\n");
                case 1 -> sb.append("    String label")
                        .append(i)
                        .append("(String name) { return require(name).trim().toLowerCase(Locale.ROOT); }\n");
                case 2 -> sb.append("    long total")
                        .append(i)
                        .append("(long[] values) { long total = 0; for (long value : values) { total += value; } return total; }\n");
                default -> sb.append("    boolean has")
                        .append(i)
                        .append("(java.util.List<String> items, String key) { return items != null && items.contains(key); }\n");
            }
        }
        sb.append("\n    private static String require(String value) { return value; }\n}\n");
        return sb.toString();
    }

    /** One call with {@code size} block-lambda arguments, each written on one line. */
    static String blockLambdaArgsSource(int size) {
        StringBuilder sb = new StringBuilder(size * 40 + 160);
        sb.append("package bench;\n\nfinal class BlockLambdas")
                .append(size)
                .append(" {\n    void register() {\n        handlers(");
        for (int i = 0; i < size; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("x -> { use(x, ").append(i).append("); }");
        }
        sb.append(");\n    }\n}\n");
        return sb.toString();
    }

    /** One call with {@code size} text-block arguments of one line each, written as in their source. */
    static String textBlockArgsSource(int size) {
        StringBuilder sb = new StringBuilder(size * 40 + 160);
        sb.append("package bench;\n\nfinal class TextBlocks")
                .append(size)
                .append(" {\n    Object all() {\n        return java.util.List.of(");
        for (int i = 0; i < size; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("\"\"\"\n            row ").append(i).append("\n            \"\"\"");
        }
        sb.append(");\n    }\n}\n");
        return sb.toString();
    }

    private static Stats summarize(List<Double> samples) {
        List<Double> sorted = new ArrayList<>(samples);
        sorted.sort(Double::compare);
        double mean = sorted.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
        int upperMiddle = sorted.size() / 2;
        double median = (sorted.get((sorted.size() - 1) / 2) + sorted.get(upperMiddle)) / 2;
        return new Stats(sorted.get(0), median, mean);
    }

    // ---- digest --------------------------------------------------------------------------------

    private static int digest(String[] args) throws IOException {
        Path out = null;
        List<Path> roots = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (OUT_OPTION.equals(args[i])) {
                out = Path.of(args[++i]);
            } else {
                roots.add(Path.of(args[i]));
            }
        }
        if (out == null || roots.isEmpty()) {
            usage();
            return 2;
        }
        List<Path> files = new ArrayList<>();
        for (Path root : roots) {
            try (Stream<Path> walk = Files.walk(root)) {
                walk.filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(JAVA_SUFFIX))
                        .filter(path -> !path.toString().contains(BUILD_DIRECTORY_SEGMENT))
                        .forEach(files::add);
            }
        }
        files.sort(Comparator.comparing(Path::toString));
        List<String> report = new ArrayList<>();
        report.add(record("META", "mode=digest", "java=" + quote(System.getProperty("java.version")),
                "files=" + files.size(), "languageLevel=" + DIGEST_LANGUAGE_LEVEL.level()));
        for (WrapStyle style : WrapStyle.values()) {
            for (int lineLength : DIGEST_LINE_LENGTHS) {
                for (boolean closingParenOnNewLine : DIGEST_CLOSING_PAREN) {
                    FormatterConfig config = FormatterConfig.builder()
                            .wrapStyle(style)
                            .lineLength(lineLength)
                            .closingParenOnNewLine(closingParenOnNewLine)
                            .javaLanguageLevel(DIGEST_LANGUAGE_LEVEL)
                            .build();
                    Formatter formatter = new Formatter(config);
                    report.add(record("CONFIG", "style=" + style, "lineLength=" + lineLength,
                            "closingParenOnNewLine=" + closingParenOnNewLine));
                    for (Path file : files) {
                        String source = Files.readString(file, StandardCharsets.UTF_8);
                        report.add(fileRecord(formatter, file, source));
                    }
                }
            }
        }
        write(out, report);
        System.out.println("wrote " + report.size() + " lines for " + files.size() + " files to " + out);
        return 0;
    }

    private static String fileRecord(Formatter formatter, Path file, String source) {
        String path = quote(file.toString());
        FormatResult first = formatter.formatResult(source);
        if (!(first instanceof FormatResult.Success success)) {
            String failure = ((FormatResult.Failure) first).getClass().getSimpleName();
            return record("FILE", "path=" + path, "status=" + failure, "detailSha256=" + sha256(first.toString()));
        }
        String formatted = success.formattedSource();
        boolean idempotent = formatter.format(formatted).equals(formatted);
        return record("FILE", "path=" + path, "status=ok", "sha256=" + sha256(formatted),
                "outputBytes=" + formatted.getBytes(StandardCharsets.UTF_8).length, "idempotent=" + idempotent);
    }

    // ---- format --------------------------------------------------------------------------------

    private static int format(String[] args) throws IOException {
        WrapStyle style = null;
        int lineLength = -1;
        boolean closingParenOnNewLine = false;
        Path in = null;
        Path out = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--style" -> style = WrapStyle.valueOf(args[++i]);
                case "--line-length" -> lineLength = Integer.parseInt(args[++i]);
                case "--closing-paren" -> closingParenOnNewLine = Boolean.parseBoolean(args[++i]);
                case "--in" -> in = Path.of(args[++i]);
                case OUT_OPTION -> out = Path.of(args[++i]);
                default -> {
                    usage();
                    return 2;
                }
            }
        }
        if (style == null || lineLength < 1 || in == null || out == null) {
            usage();
            return 2;
        }
        Formatter formatter = new Formatter(FormatterConfig.builder()
                .wrapStyle(style)
                .lineLength(lineLength)
                .closingParenOnNewLine(closingParenOnNewLine)
                .build());
        FormatResult result = formatter.formatResult(Files.readString(in, StandardCharsets.UTF_8));
        if (!(result instanceof FormatResult.Success success)) {
            System.err.println("format failed: " + result);
            return 1;
        }
        // The exact formatted bytes: joining lines would normalize line separators and add a trailing one.
        Path parent = out.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(out, success.formattedSource(), StandardCharsets.UTF_8);
        System.out.println("formatted " + in + " as " + style + " lineLength=" + lineLength
                + " closingParenOnNewLine=" + closingParenOnNewLine + " -> " + out);
        return 0;
    }

    // ---- compare -------------------------------------------------------------------------------

    private static final class ReportLine {
        private final Map<String, String> fields = new LinkedHashMap<>();
        private String kind = "";
    }

    private static int compareBench(String[] args) throws IOException {
        if (args.length != 2) {
            usage();
            return 2;
        }
        Map<String, Map<String, String>> baseline = benchResults(read(Path.of(args[0])));
        Map<String, Map<String, String>> changed = benchResults(read(Path.of(args[1])));
        System.out.println("case           style     size   base-median  new-median  speedup  base-min  new-min  min-speedup  output");
        List<String> coverage = coverageProblems("case", baseline, changed);
        coverage.forEach(System.out::println);
        boolean flagged = !coverage.isEmpty();
        for (Map.Entry<String, Map<String, String>> entry : baseline.entrySet()) {
            Map<String, String> b = entry.getValue();
            Map<String, String> c = changed.get(entry.getKey());
            if (c == null) {
                continue;
            }
            double baseMedian = Double.parseDouble(b.get("medianMs"));
            double newMedian = Double.parseDouble(c.get("medianMs"));
            double baseMin = Double.parseDouble(b.get("minMs"));
            double newMin = Double.parseDouble(c.get("minMs"));
            String output = b.get("sha256").equals(c.get("sha256")) ? "identical" : "DIFFERENT";
            System.out.printf(Locale.ROOT, "%-14s %-9s %6s %12.3f %12.3f %8.2fx %9.3f %8.3f %11.2fx  %s%n",
                    b.get("case"), b.get("style"), b.get("size"), baseMedian, newMedian, baseMedian / newMedian,
                    baseMin, newMin, baseMin / newMin, output);
            // The wide arrays are what the change speeds up; every other case only has to stay within noise.
            boolean tooSlow = b.get("case").startsWith("int-array")
                    ? newMedian >= baseMedian
                    : newMedian > baseMedian * Double.parseDouble(REGRESSION_TOLERANCE);
            if (!"identical".equals(output) || tooSlow) {
                flagged = true;
            }
        }
        System.out.println(flagged
                ? "FLAGGED: missing cases, a case not fast enough, or different output"
                : "OK: arrays faster, other cases within noise, identical output");
        return flagged ? 1 : 0;
    }

    private static int compareDigest(String[] args) throws IOException {
        if (args.length != 2) {
            usage();
            return 2;
        }
        Map<String, Map<String, Map<String, String>>> baseline = digestResults(read(Path.of(args[0])));
        Map<String, Map<String, Map<String, String>>> changed = digestResults(read(Path.of(args[1])));
        int identical = 0;
        List<String> problems = new ArrayList<>(coverageProblems("configuration", baseline, changed));
        for (Map.Entry<String, Map<String, Map<String, String>>> config : baseline.entrySet()) {
            Map<String, Map<String, String>> newFiles = changed.getOrDefault(config.getKey(), Map.of());
            problems.addAll(coverageProblems(config.getKey() + " file", config.getValue(), newFiles));
            for (Map.Entry<String, Map<String, String>> file : config.getValue().entrySet()) {
                Map<String, String> b = file.getValue();
                Map<String, String> c = newFiles.get(file.getKey());
                if (c == null) {
                    continue;
                }
                if (!b.get("status").equals(c.get("status"))) {
                    problems.add(config.getKey() + ": status " + b.get("status") + " -> " + c.get("status")
                            + " " + file.getKey());
                } else if (!b.getOrDefault("sha256", b.get("detailSha256"))
                        .equals(c.getOrDefault("sha256", c.get("detailSha256")))) {
                    problems.add(config.getKey() + ": output differs " + file.getKey());
                } else {
                    identical++;
                }
                if ("false".equals(c.get("idempotent"))) {
                    problems.add(config.getKey() + ": not idempotent after change " + file.getKey());
                }
            }
        }
        System.out.println("identical outputs: " + identical);
        System.out.println("problems: " + problems.size());
        problems.stream().limit(50).forEach(p -> System.out.println("  " + p));
        return problems.isEmpty() ? 0 : 1;
    }

    /** Two reports are comparable only when both hold something and hold the same keys. */
    private static List<String> coverageProblems(String what, Map<String, ?> baseline, Map<String, ?> changed) {
        List<String> problems = new ArrayList<>();
        if (baseline.isEmpty() || changed.isEmpty()) {
            problems.add("no " + what + " to compare in " + (baseline.isEmpty() ? "baseline" : "changed") + " report");
        }
        baseline.keySet().stream()
                .filter(key -> !changed.containsKey(key))
                .forEach(key -> problems.add(what + " missing in changed report: " + key));
        changed.keySet().stream()
                .filter(key -> !baseline.containsKey(key))
                .forEach(key -> problems.add(what + " missing in baseline report: " + key));
        return problems;
    }

    private static Map<String, Map<String, String>> benchResults(List<ReportLine> lines) {
        Map<String, Map<String, String>> keyed = new LinkedHashMap<>();
        for (ReportLine line : lines) {
            if ("RESULT".equals(line.kind)) {
                keyed.put(line.fields.get("case") + " " + line.fields.get("style") + " " + line.fields.get("size"),
                        line.fields);
            }
        }
        return keyed;
    }

    private static Map<String, Map<String, Map<String, String>>> digestResults(List<ReportLine> lines) {
        Map<String, Map<String, Map<String, String>>> grouped = new LinkedHashMap<>();
        String config = "";
        for (ReportLine line : lines) {
            if ("CONFIG".equals(line.kind)) {
                config = line.fields.toString();
                grouped.put(config, new LinkedHashMap<>());
            } else if ("FILE".equals(line.kind) && !config.isEmpty()) {
                grouped.get(config).put(line.fields.get("path"), line.fields);
            }
        }
        return grouped;
    }

    private static List<ReportLine> read(Path file) throws IOException {
        List<ReportLine> lines = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (!line.isBlank()) {
                lines.add(parse(line));
            }
        }
        return lines;
    }

    private static ReportLine parse(String line) {
        ReportLine reportLine = new ReportLine();
        for (String token : tokens(line)) {
            int eq = token.indexOf('=');
            if (eq < 0) {
                reportLine.kind = token;
            } else {
                reportLine.fields.put(token.substring(0, eq), token.substring(eq + 1));
            }
        }
        return reportLine;
    }

    /** Splits a report line at unquoted spaces; the single quotes {@link #quote} adds are dropped. */
    private static List<String> tokens(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\'') {
                quoted = !quoted;
            } else if (c == ' ' && !quoted) {
                if (token.length() > 0) {
                    tokens.add(token.toString());
                    token.setLength(0);
                }
            } else {
                token.append(c);
            }
        }
        if (token.length() > 0) {
            tokens.add(token.toString());
        }
        return tokens;
    }

    // ---- report helpers ------------------------------------------------------------------------

    private static String record(String kind, String... fields) {
        StringBuilder sb = new StringBuilder(kind);
        for (String field : fields) {
            sb.append(' ').append(field);
        }
        return sb.toString();
    }

    private static String quote(String value) {
        String plain = value.replace("'", "");
        return plain.contains(" ") ? "'" + plain + "'" : plain;
    }

    private static String millis(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String maxConvergencePasses() {
        String raw = System.getProperty("prince.maxConvergencePasses");
        return raw == null || raw.isBlank() ? "default" : raw.strip();
    }

    private static int[] parseInts(String csv) {
        return Arrays.stream(csv.split(",")).map(String::strip).mapToInt(Integer::parseInt).toArray();
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void write(Path out, List<String> lines) throws IOException {
        Path parent = out.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(out, lines, StandardCharsets.UTF_8);
    }
}
