package io.github.sob1234509876.oc.googology.internal.btbms;

import lombok.NonNull;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/*
 * One column of a BTBM matrix: a finite list of entries stacked in the column. A column may be
 * empty - the empty column is the definition's successor mark, and a matrix whose every column is
 * empty denotes a finite ordinal.
 *
 * The column itself carries no positional knowledge; the column label that the legality constraints
 * talk about is a function of where the column sits, computed by OcGggBtbmsMatrix.validate and by
 * the expansion's layer navigation.
 */
public record OcGggBtbmsColumn(@NonNull List<OcGggBtbmsItem> items) {

    public OcGggBtbmsColumn {
        items = List.copyOf(items);
    }

    // The column (e1, ..., ek) with the given entries, top first.
    public static @NonNull OcGggBtbmsColumn of(@NonNull OcGggBtbmsItem... items) {
        return new OcGggBtbmsColumn(Arrays.asList(items));
    }

    // The empty column, the successor mark.
    public static @NonNull OcGggBtbmsColumn empty() {
        return new OcGggBtbmsColumn(List.of());
    }

    // This column without its last entry; the empty column is returned unchanged.
    public @NonNull OcGggBtbmsColumn withoutLastItem() {
        int size = items.size();
        if (size == 0) {
            return this;
        }
        return new OcGggBtbmsColumn(items.subList(0, size - 1));
    }

    // The textual form "(e1,e2)". An empty column renders as "(0)": the zero entry is the
    // reference's rendering of the empty column (displayColumn in Cream-CN/expander2.haskell,
    // GPL-3.0, src/OmegaY/Fam/Tree/Btbm.hs), which keeps the successor mark visible in text and
    // parses back to the empty column because the reader strips trailing zero entries.
    @Override
    public @NonNull String toString() {
        if (items.isEmpty()) {
            return "(0)";
        }
        return items.stream().map(Object::toString).collect(Collectors.joining(",", "(", ")"));
    }
}
