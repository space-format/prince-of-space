package io.princeofspace.cli;

import io.princeofspace.model.FormatResult;
import org.eclipse.lsp4j.Position;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shortens a {@link FormatResult.Failure} to the one line that an editor shows. */
final class FailureLine {
    /** {@code (line 3,col 11) Parse error. ...} or {@code Lexical error at line 3, column 11. ...}. */
    private static final Pattern LINE_AND_COLUMN =
            Pattern.compile("(?:\\(| at )line (\\d+), ?col(?:umn)? (\\d+)(?:\\) ?)?");

    private static final Pattern OFFSET = Pattern.compile(" at source offset (\\d+)");

    /** The start of a problem that has no position, because the parser accepted no token before it. */
    private static final String FIRST_TOKEN_PROBLEM = "Parse error.";

    /** A script's first line, blanks and comments. */
    private static final Pattern BEFORE_FIRST_TOKEN =
            Pattern.compile("(?:#![^\r\n]*)?(?:\\s++|//[^\r\n]*+|/\\*(?s:.*?)\\*/)*+");

    /**
     * The parser ends with every token it would have accepted, often a hundred of them: {@code "class" <IDENTIFIER>}.
     * Matching the whole list keeps a string literal before it that holds the same words.
     */
    private static final Pattern EXPECTED_TOKENS =
            Pattern.compile(", expected one of(?: ++(?:\"(?:\\\\.|[^\"\\\\])*+\"|<[^>]*+>))++$");

    private FailureLine() {}

    /**
     * Returns the first problem as {@code line L, column C: what is wrong}, both counted from 1, without the parser's
     * stack trace.
     *
     * @param source the text that failed to format
     */
    static String of(FormatResult.Failure failure, String source) {
        if (!(failure instanceof FormatResult.ParseFailure parseFailure)
                || parseFailure.problemMessages().isEmpty()) {
            return failure.message();
        }
        String problem = parseFailure.problemMessages().get(0).lines().findFirst().orElse("");
        problem = EXPECTED_TOKENS.matcher(problem).replaceFirst("");
        // This comes first because the problem quotes the token, and a string literal can hold text like a position.
        Matcher beforeFirstToken = BEFORE_FIRST_TOKEN.matcher(source);
        if (problem.startsWith(FIRST_TOKEN_PROBLEM) && beforeFirstToken.lookingAt()) {
            return after(beforeFirstToken.group(), problem);
        }
        Matcher position = LINE_AND_COLUMN.matcher(problem);
        if (position.find()) {
            return at(
                    Integer.parseInt(position.group(1)),
                    Integer.parseInt(position.group(2)),
                    position.replaceFirst(""));
        }
        Matcher offset = OFFSET.matcher(problem);
        if (offset.find()) {
            return after(source.substring(0, Integer.parseInt(offset.group(1))), offset.replaceFirst(""));
        }
        return problem;
    }

    private static String after(String text, String problem) {
        Position end = FormattingLanguageServer.endOf(text);
        return at(end.getLine() + 1, end.getCharacter() + 1, problem);
    }

    private static String at(int line, int column, String problem) {
        return "line " + line + ", column " + column + ": " + problem;
    }
}
