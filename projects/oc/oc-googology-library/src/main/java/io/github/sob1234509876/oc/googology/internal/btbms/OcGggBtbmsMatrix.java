package io.github.sob1234509876.oc.googology.internal.btbms;

import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/*
 * A BTBM matrix: a finite list of top-level columns, each column a finite list of entries, each
 * entry a parent-label value with a recursive height matrix. The shape is the definition's
 * A = A1...An / C = (C1,...,Cm) / E = v^X, and the same recursive carrier the reference
 * implementation uses (Cream-CN/expander2.haskell, Btbm.hs: Expr/Column/Entry).
 *
 * Column labels. The leftmost top-level column has label 0 in the internal, zero-based convention
 * of the reference (the definition's text is one-based and the reader shifts by one); a height
 * matrix's leftmost column takes its external column's label + 1, and a non-leftmost column takes
 * its left neighbour's label + 1. Labels are recomputed from the position on every operation -
 * they are never stored.
 *
 * Legality. of(...) and parse(...) admit a matrix only when, for every column at label L: every
 * entry value is below L, and every column of every entry's height matrix is non-empty with its
 * first entry at value >= L (the definition's two constraints, read zero-based). The record
 * constructor itself does not validate - it is a plain carrier - but every public factory does,
 * and OcGggBtbmsOrdinal.of re-checks, so an illegal matrix cannot reach the ordinal type.
 *
 * Text form. Columns are written "(entry,entry)" and concatenated; an entry is a one-based value
 * optionally followed by "^" and its height matrix written as one or more parenthesized column
 * groups. An empty column is written "(0)" - the trailing zero entries a reader sees are stripped
 * on parse exactly like the reference does (pColumn's dropWhileEndVal), so "(0)" round-trips to
 * the empty column and the empty matrix renders as the empty string.
 */
public record OcGggBtbmsMatrix(@NonNull List<OcGggBtbmsColumn> columns) {

    // The empty matrix, the zero mark.
    public static final OcGggBtbmsMatrix EMPTY = new OcGggBtbmsMatrix(List.of());

    public OcGggBtbmsMatrix {
        columns = List.copyOf(columns);
    }

    // Admits the given top-level columns if the whole tree satisfies the legality constraints.
    public static @NonNull OcGggBtbmsMatrix of(@NonNull OcGggBtbmsColumn... columns) {
        return of(new OcGggBtbmsMatrix(List.of(columns)));
    }

    // Admits an already built matrix as a legal top-level matrix.
    public static @NonNull OcGggBtbmsMatrix of(@NonNull OcGggBtbmsMatrix matrix) {
        Objects.requireNonNull(matrix, "matrix");
        validate(matrix);
        return matrix;
    }

    // The number of top-level columns.
    public int length() {
        return columns.size();
    }

    // Whether this is the empty matrix, the zero mark.
    public boolean isEmpty() {
        return columns.isEmpty();
    }

    // Whether the last top-level column is an empty column; the empty matrix is not a successor.
    public boolean endsWithEmptyColumn() {
        return !columns.isEmpty() && columns.get(columns.size() - 1).items().isEmpty();
    }

    // This matrix without its last top-level column; the empty matrix is returned unchanged. This
    // is the predecessor step of the successor mark.
    public @NonNull OcGggBtbmsMatrix removeLastColumn() {
        if (columns.isEmpty()) {
            return this;
        }
        return new OcGggBtbmsMatrix(columns.subList(0, columns.size() - 1));
    }

    // The textual form; the empty matrix renders as the empty string.
    @Override
    public @NonNull String toString() {
        StringBuilder text = new StringBuilder();
        for (OcGggBtbmsColumn column : columns) {
            text.append(column);
        }
        return text.toString();
    }

    // The definition's two legality constraints, checked top-down with the positional labels. The
    // externalLabel is the zero-based label of the column this matrix hangs in, with -1 for the
    // top level (which has no external column and starts at label 0); a height matrix starts one
    // above its external column's label.
    static void validate(@NonNull OcGggBtbmsMatrix matrix, int externalLabel) {
        int base = externalLabel + 1;
        List<OcGggBtbmsColumn> cols = matrix.columns();
        for (int index = 0; index < cols.size(); index++) {
            int label = base + index;
            for (OcGggBtbmsItem item : cols.get(index).items()) {
                if (item.value() >= label) {
                    throw new IllegalArgumentException("the entry with value " + item.value()
                            + " sits in a column of label " + label + " and violates the constraint that"
                            + " every entry value is below its column label: " + matrix);
                }
                for (OcGggBtbmsColumn heightColumn : item.height().columns()) {
                    if (heightColumn.items().isEmpty()) {
                        throw new IllegalArgumentException("a height matrix of the entry " + item
                                + " has an empty column; the definition requires every height matrix"
                                + " column to be non-empty: " + matrix);
                    }
                    if (heightColumn.items().get(0).value() < label) {
                        throw new IllegalArgumentException("the first entry of a height matrix column has"
                                + " value " + heightColumn.items().get(0).value() + ", below the outer column"
                                + " label " + label + " it must reach: " + matrix);
                    }
                }
                validate(item.height(), label);
            }
        }
    }

    static void validate(@NonNull OcGggBtbmsMatrix matrix) {
        validate(matrix, -1);
    }

    /*
     * Parses the textual notation into a legal matrix. The grammar is the reference's (Btbm.hs,
     * pParse/pExpr/pColumn/pEntry): a matrix is a sequence of "(...)" columns; a column is
     * comma-separated entries and may carry a ":<digits>" index annotation, which is skipped; an
     * entry is a one-based number optionally followed by "^" and its height matrix written as
     * consecutive "(...)" column groups; spaces between tokens are skipped. Trailing zero entries
     * of a column are stripped, so "(0)" is the empty column. The parsed tree is validated before
     * it is returned.
     */
    public static @NonNull OcGggBtbmsMatrix parse(@NonNull String text) {
        Objects.requireNonNull(text, "text");
        Parser parser = new Parser(text);
        parser.skipSpaces();
        List<OcGggBtbmsColumn> columns = parser.parseColumns();
        parser.skipSpaces();
        if (!parser.atEnd()) {
            throw new IllegalArgumentException("unexpected input at index " + parser.index + " of \"" + text
                    + "\"; check for full-width parentheses or commas");
        }
        OcGggBtbmsMatrix matrix = new OcGggBtbmsMatrix(columns);
        validate(matrix);
        return matrix;
    }

    // The recursive-descent reader; a line-by-line port of Btbm.hs's parser combinators.
    private static final class Parser {

        private final String text;
        private int index;

        private Parser(@NonNull String text) {
            this.text = text;
        }

        private boolean atEnd() {
            return index >= text.length();
        }

        private char peek() {
            return atEnd() ? '\0' : text.charAt(index);
        }

        private void expect(char c) {
            if (atEnd() || text.charAt(index) != c) {
                throw new IllegalArgumentException("expected '" + c + "' at index " + index + " of \"" + text + "\"");
            }
            index++;
        }

        private void skipSpaces() {
            while (!atEnd() && text.charAt(index) == ' ') {
                index++;
            }
        }

        // pSkipIndex: the expander's column index annotation ":<digits>" is skipped.
        private void skipIndex() {
            if (peek() == ':') {
                index++;
                skipSpaces();
                while (!atEnd() && isDigit(text.charAt(index))) {
                    index++;
                }
                skipSpaces();
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        // pExpr: zero or more consecutive column groups.
        private @NonNull List<OcGggBtbmsColumn> parseColumns() {
            List<OcGggBtbmsColumn> columns = new ArrayList<>();
            while (true) {
                skipSpaces();
                if (peek() != '(') {
                    return columns;
                }
                columns.add(parseColumn());
            }
        }

        // pColumn: "(entries[:index])" with the trailing zero entries stripped.
        private @NonNull OcGggBtbmsColumn parseColumn() {
            expect('(');
            skipSpaces();
            List<Integer> displayed = new ArrayList<>();
            List<OcGggBtbmsMatrix> heights = new ArrayList<>();
            if (peek() != ')' && peek() != ':') {
                parseEntry(displayed, heights);
                while (true) {
                    skipSpaces();
                    if (peek() != ',') {
                        break;
                    }
                    index++;
                    skipSpaces();
                    if (peek() == ')' || peek() == ':') {
                        break;   // the reference tolerates a trailing comma; the entries just end
                    }
                    parseEntry(displayed, heights);
                }
            }
            skipSpaces();
            skipIndex();
            skipSpaces();
            expect(')');
            return buildColumn(displayed, heights, text);
        }

        // pEntry: a one-based number, then optionally '^' with the height matrix.
        private void parseEntry(@NonNull List<Integer> displayed, @NonNull List<OcGggBtbmsMatrix> heights) {
            displayed.add(parseNumber());
            skipSpaces();
            if (peek() == '^') {
                index++;
                skipSpaces();
                heights.add(new OcGggBtbmsMatrix(parseColumns()));
            } else {
                heights.add(OcGggBtbmsMatrix.EMPTY);
            }
        }

        // pNumber: spaces then digits.
        private int parseNumber() {
            skipSpaces();
            int start = index;
            while (!atEnd() && isDigit(text.charAt(index))) {
                index++;
            }
            if (start == index) {
                throw new IllegalArgumentException("expected a number at index " + index + " of \"" + text + "\"");
            }
            long value = Long.parseLong(text.substring(start, index));
            if (value > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("the entry value " + value + " at index " + start + " of \""
                        + text + "\" exceeds the supported range");
            }
            return (int) value;
        }

        // The parse's value shift and the trailing-zero strip of pColumn: the displayed value v
        // becomes the internal v - 1, and trailing internal -1 entries (displayed zeros) are
        // dropped, which is what makes the rendered "(0)" an empty column.
        private static @NonNull OcGggBtbmsColumn buildColumn(@NonNull List<Integer> displayed,
                @NonNull List<OcGggBtbmsMatrix> heights, @NonNull String text) {
            int end = displayed.size();
            while (end > 0 && displayed.get(end - 1) - 1 == -1) {
                end--;
            }
            List<OcGggBtbmsItem> items = new ArrayList<>(end);
            for (int i = 0; i < end; i++) {
                int value = displayed.get(i) - 1;
                if (value < 0) {
                    throw new IllegalArgumentException("the zero entry at position " + i + " of a column of \""
                            + text + "\" is only allowed as a trailing entry (the rendering of an empty column)");
                }
                items.add(new OcGggBtbmsItem(value, heights.get(i)));
            }
            return new OcGggBtbmsColumn(items);
        }
    }
}
