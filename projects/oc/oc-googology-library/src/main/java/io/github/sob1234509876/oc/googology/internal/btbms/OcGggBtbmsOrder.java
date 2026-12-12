package io.github.sob1234509876.oc.googology.internal.btbms;

import lombok.NonNull;

import java.util.List;

/*
 * The notation's plain lexicographic comparison, the port of plainCmp/entryPlainCmp in
 * Cream-CN/expander2.haskell (Btbm.hs): entries compare by value, then by height; columns and
 * matrices compare lexicographically; a proper prefix is the smaller one. The rule is a pure
 * comparison of the internal (zero-based) structures, so it is exact, total and transitive, and it
 * never depends on how the matrices were constructed.
 *
 * This is the syntax order of the paper, not the relative-key order the minus-one scan uses (that
 * one lives in OcGggBtbmsAnalysis as toHeight/heightCmp).
 */
final class OcGggBtbmsOrder {

    private OcGggBtbmsOrder() {
    }

    // The lexicographic order on two matrices.
    static int compare(@NonNull OcGggBtbmsMatrix left, @NonNull OcGggBtbmsMatrix right) {
        List<OcGggBtbmsColumn> leftColumns = left.columns();
        List<OcGggBtbmsColumn> rightColumns = right.columns();
        int shared = Math.min(leftColumns.size(), rightColumns.size());
        for (int index = 0; index < shared; index++) {
            int comparison = compareColumn(leftColumns.get(index), rightColumns.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(leftColumns.size(), rightColumns.size());
    }

    // The lexicographic order on two columns: entries top to bottom, a prefix is smaller.
    private static int compareColumn(@NonNull OcGggBtbmsColumn left, @NonNull OcGggBtbmsColumn right) {
        return compareEntries(left.items(), right.items());
    }

    private static int compareEntries(@NonNull List<OcGggBtbmsItem> left, @NonNull List<OcGggBtbmsItem> right) {
        int shared = Math.min(left.size(), right.size());
        for (int index = 0; index < shared; index++) {
            int comparison = compareEntry(left.get(index), right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    // entryPlainCmp: the value first, then the height.
    private static int compareEntry(@NonNull OcGggBtbmsItem left, @NonNull OcGggBtbmsItem right) {
        int comparison = Integer.compare(left.value(), right.value());
        if (comparison != 0) {
            return comparison;
        }
        return compare(left.height(), right.height());
    }
}
