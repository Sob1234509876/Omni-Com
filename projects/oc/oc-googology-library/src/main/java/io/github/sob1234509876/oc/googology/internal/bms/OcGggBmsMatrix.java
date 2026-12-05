package io.github.sob1234509876.oc.googology.internal.bms;

import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/*
 * An immutable Bashicu matrix (BMS): a finite sequence of columns, each column a non-empty finite
 * sequence of natural numbers, written the way the googology community writes it - (0)(1,1)(2,0) -
 * with the columns separated by parentheses and the rows by commas.
 *
 * The trailing-zero convention. A column with a run of zeros at its bottom is the same column with
 * that run removed: (1,0,0) is (1), and (0,0,0) is the zero column (0). This is the notation's
 * standard short form, and it is what makes BMS(0)(1)(2) = BMS(0,0)(1,0)(2,0) = BMS(0,0,0)(1,0,0)(2,0,0).
 * Because the columns no longer need to be the same height, rows() is the tallest column and a short
 * column is understood to be padded with zeros.
 *
 * A column is never dropped, including a column that is entirely zero: appending (0) is the successor
 * step, so (0)(0) is 2 and (0)(1)(0) is omega + 1. The only redundancy this representation has is the
 * trailing zero rows; removing the zero columns themselves would change the ordinal.
 *
 * Two constructors, two contracts. of(...) accepts only a matrix that is already in the canonical
 * short form and rejects a trailing zero, which makes it the right choice when a caller wants to
 * state a form exactly. canonical(...) accepts any matrix, drops the trailing zeros and reports
 * through standard() whether it had to. Equality and hashCode are defined on the canonical form
 * only, so of(...) and canonical(...) of the same form are equal even though standard() may differ.
 *
 * Entries are int. A BMS entry is a row/column index in the notation, not a quantity: the comparison
 * only ever tests two entries for order and equality, and no arithmetic is done on them, so int is
 * the smallest ladder that works. Negative entries are rejected, and an entry beyond int cannot even
 * be passed in.
 *
 * What this type does not do. It does not expand a matrix into a fundamental sequence, and it does
 * not decide the deep BMS standard-form conditions of the reference (first column all zeros,
 * non-increasing columns, row increments of at most one). It only normalises the writing. See
 * OcGggBmsOrdinal for the ordering, the expansion and their scope, and OcGggNonRecursiveBms for the
 * non-recursive variant.
 */
// The constructor is a pure field assignment, so Lombok generates it. Equality and hashCode are
// defined on the canonical form only: the standard flag records a fact about the construction, not
// about equality, so it is excluded and only the columns take part (the class documentation's "two
// constructors, two contracts" paragraph states this contract).
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public final class OcGggBmsMatrix {

    // The empty matrix, (), which BMS reads as the ordinal zero.
    private static final OcGggBmsMatrix EMPTY = new OcGggBmsMatrix(List.of(), true);

    @EqualsAndHashCode.Include
    @NonNull
    private final List<List<Integer>> columns;

    // Whether the input this matrix was built from was already in the canonical short form. It is a
    // fact about the construction, not about equality: concatenating a zero row and dropping it
    // again leaves an "unstandard" matrix that is equal to the standard one.
    // This flag tracks only the trailing-zero convention. It does not claim the deeper BMS
    // standard-form conditions (the reference's first-column, column-shape and row-increment rules);
    // see OcGggBmsOrdinal for what the order assumes.
    private final boolean standard;

    // Reads a matrix whose columns are already written in the canonical short form: every column
    // non-empty, every entry a natural number, and no column ending in a zero unless the column is
    // the single (0). The empty matrix is allowed and denotes zero. A column ending in zero is
    // rejected: use canonical(...) to normalise such input.
    public static @NonNull OcGggBmsMatrix of(@NonNull int[][] columns) {
        Objects.requireNonNull(columns, "columns");
        List<List<Integer>> raw = copy(columns);
        for (List<Integer> column : raw) {
            if (column.size() > 1 && column.get(column.size() - 1) == 0) {
                throw new IllegalArgumentException("column " + column + " ends in 0, so it is not written in the"
                        + " canonical short form; use OcGggBmsMatrix.canonical(...) to drop the trailing zeros");
            }
        }
        return new OcGggBmsMatrix(List.copyOf(raw), true);
    }

    // Normalises any matrix into the canonical short form by dropping the trailing zeros of every
    // column, leaving at least (0) for an all-zero column. The empty matrix is allowed and denotes
    // zero. No column is removed: see the class documentation for why (0)(0) is 2, not 1. The
    // returned matrix's standard() is true exactly when the input was already in the canonical form.
    public static @NonNull OcGggBmsMatrix canonical(@NonNull int[][] columns) {
        Objects.requireNonNull(columns, "columns");
        return canonicalise(copy(columns));
    }

    // Parses the textual notation, for example "(0)(1,1)(2,0)", and normalises the result like
    // canonical(...). Whitespace between columns and around numbers is ignored, and "()" (as well as
    // the empty string) is the empty matrix. The rendering of toString() always parses back to an
    // equal matrix.
    public static @NonNull OcGggBmsMatrix parse(@NonNull String text) {
        Objects.requireNonNull(text, "text");
        String source = text.trim();
        if (source.isEmpty() || source.equals("()")) {
            return EMPTY;
        }
        List<List<Integer>> raw = new ArrayList<>();
        int index = 0;
        while (index < source.length()) {
            char current = source.charAt(index);
            if (Character.isWhitespace(current)) {
                index++;
                continue;
            }
            if (current != '(') {
                throw new IllegalArgumentException("expected '(' at index " + index + " of \"" + text + "\"");
            }
            int close = source.indexOf(')', index);
            if (close < 0) {
                throw new IllegalArgumentException("column opened at index " + index + " is never closed: \"" + text + "\"");
            }
            String body = source.substring(index + 1, close).trim();
            if (body.isEmpty()) {
                throw new IllegalArgumentException("the empty column () is not allowed; () is the whole empty matrix");
            }
            List<Integer> column = new ArrayList<>();
            for (String part : body.split(",", -1)) {
                String number = part.trim();
                if (number.isEmpty()) {
                    throw new IllegalArgumentException("empty row in column " + body + " of \"" + text + "\"");
                }
                int value;
                try {
                    value = Integer.parseInt(number);
                } catch (NumberFormatException error) {
                    throw new IllegalArgumentException("\"" + number + "\" is not a natural number in \"" + text + "\"",
                            error);
                }
                if (value < 0) {
                    throw new IllegalArgumentException("column " + body + " contains " + value
                            + "; BMS entries are natural numbers");
                }
                column.add(value);
            }
            raw.add(List.copyOf(column));
            index = close + 1;
        }
        return canonicalise(raw);
    }

    // A builder for matrices; Builder.build() normalises like canonical(...).
    public static @NonNull Builder builder() {
        return new Builder();
    }

    // This matrix with one more column at the right, normalised like canonical(...). The new column
    // is the successor step in the short form - BMS appends (0) and non-recursive BMS appends (1) -
    // so the method is the shared primitive behind the successor of both ordinal types.
    public @NonNull OcGggBmsMatrix appendColumn(@NonNull int... column) {
        Objects.requireNonNull(column, "column");
        if (column.length == 0) {
            throw new IllegalArgumentException("every column needs at least one row");
        }
        int[][] raw = new int[columns.size() + 1][];
        for (int index = 0; index < columns.size(); index++) {
            raw[index] = toArray(columns.get(index));
        }
        raw[columns.size()] = column.clone();
        return canonical(raw);
    }

    // This matrix without its last column, normalised like canonical(...). The empty matrix is
    // returned unchanged, so this is the predecessor step of the successor (0) of BMS (and, for
    // non-recursive BMS, of the successor (1)).
    public @NonNull OcGggBmsMatrix removeLastColumn() {
        if (columns.isEmpty()) {
            return this;
        }
        int[][] raw = new int[columns.size() - 1][];
        for (int index = 0; index < raw.length; index++) {
            raw[index] = toArray(columns.get(index));
        }
        return canonical(raw);
    }

    // The columns of the canonical form, each an unmodifiable list of rows, top row first. The outer
    // list is unmodifiable as well, so a matrix really is immutable.
    public @NonNull List<List<Integer>> columns() {
        return columns;
    }

    // The number of rows: the height of the tallest column, or zero for the empty matrix.
    public int rows() {
        int rows = 0;
        for (List<Integer> column : columns) {
            rows = Math.max(rows, column.size());
        }
        return rows;
    }

    // The number of columns.
    public int length() {
        return columns.size();
    }

    // Whether this is the empty matrix, which denotes zero.
    public boolean isEmpty() {
        return columns.isEmpty();
    }

    // Whether the input this matrix was built from was already canonical; see the field comment.
    public boolean standard() {
        return standard;
    }

    // The textual notation: (0)(1,1)(2) for a matrix, () for the empty one. The columns are printed
    // in canonical form, so a trailing zero never appears.
    @Override
    public @NonNull String toString() {
        if (columns.isEmpty()) {
            return "()";
        }
        StringBuilder text = new StringBuilder();
        for (List<Integer> column : columns) {
            text.append('(');
            for (int row = 0; row < column.size(); row++) {
                if (row > 0) {
                    text.append(',');
                }
                text.append(column.get(row));
            }
            text.append(')');
        }
        return text.toString();
    }

    private static @NonNull int[] toArray(@NonNull List<Integer> column) {
        int[] values = new int[column.size()];
        for (int index = 0; index < values.length; index++) {
            values[index] = column.get(index);
        }
        return values;
    }

    private static @NonNull List<List<Integer>> copy(@NonNull int[][] columns) {
        List<List<Integer>> raw = new ArrayList<>(columns.length);
        for (int index = 0; index < columns.length; index++) {
            int[] column = columns[index];
            if (column == null) {
                throw new NullPointerException("column " + index + " is null");
            }
            if (column.length == 0) {
                throw new IllegalArgumentException("column " + index + " is empty; every column needs at least one row");
            }
            List<Integer> values = new ArrayList<>(column.length);
            for (int value : column) {
                if (value < 0) {
                    throw new IllegalArgumentException("column " + index + " contains " + value
                            + "; BMS entries are natural numbers");
                }
                values.add(value);
            }
            raw.add(List.copyOf(values));
        }
        return raw;
    }

    private static @NonNull OcGggBmsMatrix canonicalise(@NonNull List<List<Integer>> raw) {
        List<List<Integer>> trimmed = new ArrayList<>(raw.size());
        boolean same = true;
        for (List<Integer> column : raw) {
            List<Integer> canonical = trim(column);
            same &= canonical.size() == column.size();
            trimmed.add(canonical);
        }
        return new OcGggBmsMatrix(List.copyOf(trimmed), same);
    }

    // Drops trailing zeros but always keeps one entry, so an all-zero column becomes (0).
    private static @NonNull List<Integer> trim(@NonNull List<Integer> column) {
        int end = column.size();
        while (end > 1 && column.get(end - 1) == 0) {
            end--;
        }
        return end == column.size() ? column : List.copyOf(column.subList(0, end));
    }

    /*
     * Builds a matrix column by column. Columns may be written with trailing zeros; build() applies
     * the canonical short form, so the result is the same matrix canonical(...) returns.
     *
     * This is the varargs-style constructor. An of(int[]...) overload cannot coexist with
     * of(int[][]), because int[]... and int[][] erase to the same signature, so the variadic
     * convenience lives on column(int...) instead.
     */
    public static final class Builder {

        private final List<List<Integer>> columns = new ArrayList<>();

        private Builder() {
        }

        // Adds one column, top row first.
        public @NonNull Builder column(@NonNull int... values) {
            Objects.requireNonNull(values, "values");
            if (values.length == 0) {
                throw new IllegalArgumentException("every column needs at least one row");
            }
            List<Integer> column = new ArrayList<>(values.length);
            for (int value : values) {
                if (value < 0) {
                    throw new IllegalArgumentException("column value " + value + " is not a natural number");
                }
                column.add(value);
            }
            columns.add(List.copyOf(column));
            return this;
        }

        // Adds every column of more, in order.
        public @NonNull Builder columns(@NonNull int[][] more) {
            Objects.requireNonNull(more, "more");
            for (int[] column : more) {
                column(column);
            }
            return this;
        }

        // The canonical matrix of the columns added so far.
        public @NonNull OcGggBmsMatrix build() {
            return canonicalise(List.copyOf(columns));
        }
    }

}
