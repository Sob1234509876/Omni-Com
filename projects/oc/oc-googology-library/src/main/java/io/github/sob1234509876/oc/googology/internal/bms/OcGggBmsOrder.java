package io.github.sob1234509876.oc.googology.internal.bms;

import lombok.NonNull;

import java.util.List;

/*
 * The notation's lexicographic comparison, shared by OcGggBmsOrdinal and OcGggNonRecursiveBms.
 *
 * Compare the columns from the left; inside a column compare the rows from the top; a column that is
 * a prefix of another is the smaller one; and when every common column is equal, the longer matrix is
 * the larger one. The rule is a pure comparison of two canonical integer sequences, so it is exact,
 * total and transitive, and it never depends on how the matrices were constructed.
 *
 * This class exists only so the two ordinal types cannot drift apart: both compareTo implementations
 * delegate here. It is package private.
 */
final class OcGggBmsOrder {

    private OcGggBmsOrder() {
    }

    // The lexicographic order on two canonical matrices.
    static int compare(@NonNull OcGggBmsMatrix left, @NonNull OcGggBmsMatrix right) {
        List<List<Integer>> leftColumns = left.columns();
        List<List<Integer>> rightColumns = right.columns();
        int shared = Math.min(leftColumns.size(), rightColumns.size());
        for (int column = 0; column < shared; column++) {
            int comparison = compareColumns(leftColumns.get(column), rightColumns.get(column));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(leftColumns.size(), rightColumns.size());
    }

    // The lexicographic order on two columns: rows top to bottom, a prefix is smaller.
    static int compareColumns(@NonNull List<Integer> left, @NonNull List<Integer> right) {
        int shared = Math.min(left.size(), right.size());
        for (int row = 0; row < shared; row++) {
            int comparison = Integer.compare(left.get(row), right.get(row));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }
}
