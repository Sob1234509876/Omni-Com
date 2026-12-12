package io.github.sob1234509876.oc.googology.internal.btbms;

import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

/*
 * The expansion machinery behind OcGggBtbmsOrdinal.getFsElement: a line-by-line port of the BTBMS
 * fundamental-sequence logic of Cream-CN/expander2.haskell (GPL-3.0), file
 * src/OmegaY/Fam/Tree/Btbm.hs (the `fs isSpecial expandSpecial` path). The Haskell function each
 * method mirrors is named in its comment:
 *
 *   hasNextLayer/nextLayer/skipLayers  layer navigation along the last-column route
 *   tailLayer                          the depth of the stopping column
 *   tailCol / root / rootLayer         the stopping column's label, the root value, the root site
 *   ascendReplace                      shift values >= r by diff, replacing the route column at the
 *                                      given remaining depth by newTail's columns
 *   toHeight / heightCmp               relative keys of height matrices and their order
 *   rootAppendingStart                 the two-cursor minus-one scan
 *   isSpecial / expandSpecial          the one-entry special rule (with the reference's extra copy
 *                                      when the entry is alone in its column)
 *   standardCase / buildTail           the general rule: the copy chain j = index..1 nested or
 *                                      concatenated at the stopping column's site
 *
 * Differences to the reference that this library keeps deliberately (the task requires them; see
 * also the class comments of OcGggBtbmsOrdinal):
 * - the bad-matrix case (general rule, root in the last column, empty minus-one remainder) throws
 *   IllegalArgumentException; the reference silently expands it and the Lean port records the
 *   reference's crash there;
 * - an honest column budget (MAX_EXPANSION_COLUMNS) guards the materialised element.
 * Everything else follows the reference exactly, including its internal zero-based values.
 */
final class OcGggBtbmsAnalysis {

    // The relative key of a height matrix at a threshold (to_height in Btbm.hs): a parent label p
    // becomes the unmarked value p when p < r and the marked value p - r otherwise, with the same
    // threshold applied at every depth. Only the scan compares these; nothing materialises them
    // back (from_height exists in the reference for the weak variant only, which this port does
    // not carry).
    private record MarkedForest(@NonNull List<List<MarkedEntry>> cols) {
    }

    private record MarkedEntry(boolean mark, int value, @NonNull MarkedForest height) {
    }

    private final OcGggBtbmsMatrix matrix;
    private final int tailLayer;
    private final List<OcGggBtbmsMatrix> route;
    private final int tailLabel;
    private final int rootLabel;
    private final int rootLayer;
    private final int rootIndex;
    private final OcGggBtbmsMatrix exprRoot;
    private final OcGggBtbmsColumn colRoot;
    private final OcGggBtbmsColumn colTail;
    private final int appending;

    private OcGggBtbmsAnalysis(@NonNull OcGggBtbmsMatrix matrix, int tailLayer,
            @NonNull List<OcGggBtbmsMatrix> route, int tailLabel, int rootLabel, int rootLayer, int rootIndex,
            @NonNull OcGggBtbmsMatrix exprRoot, @NonNull OcGggBtbmsColumn colRoot,
            @NonNull OcGggBtbmsColumn colTail, int appending) {
        this.matrix = matrix;
        this.tailLayer = tailLayer;
        this.route = route;
        this.tailLabel = tailLabel;
        this.rootLabel = rootLabel;
        this.rootLayer = rootLayer;
        this.rootIndex = rootIndex;
        this.exprRoot = exprRoot;
        this.colRoot = colRoot;
        this.colTail = colTail;
        this.appending = appending;
    }

    // Locates the stopping column and its root. The matrix must be a limit matrix (non-empty, the
    // last top-level column non-empty), which the ordinal guarantees, so the descent always lands
    // on a single-row stopping entry for a legal matrix.
    static @NonNull OcGggBtbmsAnalysis of(@NonNull OcGggBtbmsMatrix matrix) {
        List<OcGggBtbmsMatrix> route = new ArrayList<>();
        route.add(matrix);
        int tailLayer = -1;
        OcGggBtbmsMatrix current = matrix;
        while (hasNextLayer(current)) {
            tailLayer++;
            current = nextLayer(current);
            route.add(current);
        }
        if (tailLayer < 0) {
            throw new IllegalArgumentException("the matrix " + matrix + " has no non-empty last column, so it"
                    + " has no fundamental sequence");
        }

        int tailLabel = tailCol(matrix, tailLayer);
        int rootLabel = root(matrix, tailLayer);
        int rootLayer = -1;
        int rootIndex = -1;
        int left = 0;
        for (int layer = 0; layer <= tailLayer; layer++) {
            OcGggBtbmsMatrix forest = route.get(layer);
            if (rootLabel < left + forest.length()) {
                rootLayer = layer;
                rootIndex = rootLabel - left;
                break;
            }
            left += forest.length();
        }
        if (rootLayer < 0) {
            throw new IllegalStateException("the root column " + rootLabel + " of " + matrix
                    + " lies beyond the stopping column's route; the matrix is not a legal form");
        }
        OcGggBtbmsMatrix exprRoot = route.get(rootLayer);
        OcGggBtbmsColumn colRoot = exprRoot.columns().get(rootIndex);
        OcGggBtbmsMatrix exprTail = skipLayers(exprRoot, tailLayer - rootLayer);
        OcGggBtbmsColumn colTail = lastColumn(exprTail);
        int appending = rootAppendingStart(colRoot, rootLabel, colTail, tailLabel);
        return new OcGggBtbmsAnalysis(matrix, tailLayer, route, tailLabel, rootLabel, rootLayer, rootIndex,
                exprRoot, colRoot, colTail, appending);
    }

    // Whether the general rule's root column is not the last column of its forest (branch 1) or is
    // (branch 2).
    boolean rootIsLastColumnOfItsForest() {
        return rootIndex == exprRoot.length() - 1;
    }

    // isSpecial (Btbm.hs): the stopping column is a single single-row entry whose value is the
    // label of its forest's direct external column. tLayer == 0 is never special because the top
    // level has no external column.
    boolean isSpecial() {
        if (tailLayer == 0) {
            return false;
        }
        OcGggBtbmsColumn last = lastColumn(route.get(tailLayer));
        int left = 0;
        for (int layer = 0; layer < tailLayer; layer++) {
            left += route.get(layer).length();
        }
        return last.items().size() == 1 && last.items().get(0).singleRow()
                && last.items().get(0).value() == left - 1;
    }

    /*
     * expandSpecial (Btbm.hs): the containing entry is replaced by `index` copies of itself with
     * its height matrix's last column removed - plus one extra copy when nothing precedes it in
     * its column, which is the reference's behaviour (`if null prefix then [base] else []` before
     * `replicate index base`). The definition text says `index` copies unconditionally; this port
     * keeps the reference's extra copy because the coordinator pinned the running implementation
     * as the semantic authority.
     */
    @NonNull OcGggBtbmsMatrix expandSpecial(int index) {
        if (index > OcGggBtbmsOrdinal.MAX_EXPANSION_COLUMNS) {
            throw new IllegalArgumentException("the special-rule expansion of " + matrix + " needs " + index
                    + " copies, beyond the implementation's column budget " + OcGggBtbmsOrdinal.MAX_EXPANSION_COLUMNS);
        }
        return expandSpecial(matrix, tailLayer, index);
    }

    private @NonNull OcGggBtbmsMatrix expandSpecial(@NonNull OcGggBtbmsMatrix matrix, int tLayer, int index) {
        List<OcGggBtbmsColumn> cols = matrix.columns();
        OcGggBtbmsColumn col = cols.get(cols.size() - 1);
        List<OcGggBtbmsItem> prefix = col.items().subList(0, col.items().size() - 1);
        OcGggBtbmsItem entry = col.items().get(col.items().size() - 1);
        List<OcGggBtbmsItem> added = new ArrayList<>();
        if (tLayer > 1) {
            added.add(new OcGggBtbmsItem(entry.value(), expandSpecial(entry.height(), tLayer - 1, index)));
        } else {
            OcGggBtbmsMatrix height = entry.height().removeLastColumn();
            OcGggBtbmsItem base = new OcGggBtbmsItem(entry.value(), height);
            if (prefix.isEmpty()) {
                added.add(base);
            }
            for (int copy = 0; copy < index; copy++) {
                added.add(base);
            }
        }
        List<OcGggBtbmsItem> resultCol = new ArrayList<>(prefix);
        resultCol.addAll(added);
        List<OcGggBtbmsColumn> result = new ArrayList<>(cols.subList(0, cols.size() - 1));
        result.add(new OcGggBtbmsColumn(resultCol));
        return new OcGggBtbmsMatrix(result);
    }

    /*
     * standardCase (Btbm.hs): the general rule. newTail accumulates the copies for j = index down
     * to 1, each copy built by buildTail and hooked at the previous copies' stopping site, and the
     * final accumulator replaces the stopping column through ascendReplace.
     */
    @NonNull OcGggBtbmsMatrix standardCase(int index) {
        int diff = tailLabel - rootLabel;
        boolean rootLast = rootIsLastColumnOfItsForest();
        if (rootLast && index >= 1 && appending == colRoot.items().size()) {
            // The minus-one remainder is empty: the definition leaves the expansion undefined (the
            // bad matrix), so this library throws instead of materialising the tail-less copies.
            throw new IllegalArgumentException("the matrix " + matrix + " is a bad matrix: the minus-one"
                    + " remainder of its general expansion is empty, and the definition does not define"
                    + " its expansion");
        }
        int laterCount = exprRoot.length() - rootIndex - 1;
        long estimate = rootLast
                ? (long) matrix.length() + (long) index
                : (long) matrix.length() + (long) index * (laterCount + 1);
        if (estimate > OcGggBtbmsOrdinal.MAX_EXPANSION_COLUMNS) {
            throw new IllegalArgumentException("the expansion of " + matrix + " at index " + index
                    + " would need about " + estimate + " columns, beyond the implementation's column budget "
                    + OcGggBtbmsOrdinal.MAX_EXPANSION_COLUMNS);
        }
        OcGggBtbmsMatrix newTail = OcGggBtbmsMatrix.EMPTY;
        for (int j = index; j >= 1; j--) {
            newTail = buildTail(newTail, j, diff);
        }
        return ascendReplace(matrix, 0, 0, tailLayer, newTail);
    }

    // One copy step of the assembly loop (buildTail in Btbm.hs).
    private @NonNull OcGggBtbmsMatrix buildTail(@NonNull OcGggBtbmsMatrix nt, int j, int diff) {
        List<OcGggBtbmsItem> tailPrefixItems = colTail.withoutLastItem().items();
        OcGggBtbmsMatrix newCol0 = ascendReplace(new OcGggBtbmsMatrix(List.of(new OcGggBtbmsColumn(tailPrefixItems))),
                rootLabel, (long) (j - 1) * diff, -1, OcGggBtbmsMatrix.EMPTY);
        List<OcGggBtbmsItem> newCol = new ArrayList<>(
                newCol0.columns().isEmpty() ? List.of() : newCol0.columns().get(0).items());
        if (rootIndex != exprRoot.length() - 1) {
            // Branch 1: the root is not the last column of its forest. The columns after the root
            // are shifted by j*diff with the previous copies hooked at the stopping site, and the
            // rebuilt column carries them as siblings.
            OcGggBtbmsMatrix tail1 = new OcGggBtbmsMatrix(exprRoot.columns().subList(rootIndex + 1, exprRoot.length()));
            OcGggBtbmsMatrix shifted = ascendReplace(tail1, rootLabel, (long) j * diff, tailLayer - rootLayer, nt);
            for (int k = appending; k < colRoot.items().size(); k++) {
                OcGggBtbmsItem en = colRoot.items().get(k);
                newCol.add(new OcGggBtbmsItem(en.value(),
                        ascendReplace(en.height(), rootLabel, (long) j * diff, -1, OcGggBtbmsMatrix.EMPTY)));
            }
            List<OcGggBtbmsColumn> combined = new ArrayList<>();
            combined.add(new OcGggBtbmsColumn(newCol));
            combined.addAll(shifted.columns());
            return new OcGggBtbmsMatrix(combined);
        }
        // Branch 2: the root is the last column of its forest, so the stopping column hangs in the
        // last remainder entry's height matrix; only that entry absorbs the previous copies, one
        // level deeper than the root.
        for (int k = appending; k < colRoot.items().size(); k++) {
            OcGggBtbmsItem en = colRoot.items().get(k);
            int depth = k == colRoot.items().size() - 1 ? tailLayer - rootLayer - 1 : -1;
            newCol.add(new OcGggBtbmsItem(en.value(), ascendReplace(en.height(), rootLabel, (long) j * diff, depth, nt)));
        }
        return new OcGggBtbmsMatrix(List.of(new OcGggBtbmsColumn(newCol)));
    }

    // ascendReplace (Btbm.hs): shift every entry value >= r by diff at every depth, except that
    // the route column at remaining depth tl is replaced by newTail's columns (which enter
    // unshifted). tl < 0 encodes the reference's Nothing: no replacement site, the plain shift.
    private static @NonNull OcGggBtbmsMatrix ascendReplace(@NonNull OcGggBtbmsMatrix e, int r, long diff, int tl,
            @NonNull OcGggBtbmsMatrix newTail) {
        List<OcGggBtbmsColumn> cols = e.columns();
        int lastCol = cols.size() - 1;
        List<OcGggBtbmsColumn> out = new ArrayList<>();
        for (int i = 0; i < cols.size(); i++) {
            if (tl == 0 && i == lastCol) {
                out.addAll(newTail.columns());
                continue;
            }
            OcGggBtbmsColumn col = cols.get(i);
            List<OcGggBtbmsItem> built = new ArrayList<>(col.items().size());
            for (int j = 0; j < col.items().size(); j++) {
                OcGggBtbmsItem en = col.items().get(j);
                boolean isLayerTail = tl >= 0 && i == lastCol && j == col.items().size() - 1;
                int newTl = isLayerTail ? tl - 1 : -1;
                built.add(new OcGggBtbmsItem(bump(en.value(), r, diff),
                        ascendReplace(en.height(), r, diff, newTl, newTail)));
            }
            out.add(new OcGggBtbmsColumn(built));
        }
        return new OcGggBtbmsMatrix(out);
    }

    // The value shift of ascendReplace: v + diff when v >= r. The arithmetic is long so that an
    // adversarial label span cannot overflow int silently.
    private static int bump(int value, int r, long diff) {
        if (value < r) {
            return value;
        }
        long bumped = value + diff;
        if (bumped > Integer.MAX_VALUE) {
            throw new ArithmeticException("the ascension of the value " + value + " by " + diff
                    + " exceeds the supported entry range");
        }
        return (int) bumped;
    }

    // rootAppendingStart (Btbm.hs): the two-cursor minus-one scan. It walks the root column's
    // entry heights (relative keys at r) against the stopping column's leftover entry heights
    // (relative keys at t); a smaller or equal source key consumes the root entry, a greater or
    // equal query key consumes the tail entry, and equality consumes both. Returns the number of
    // consumed root entries; the unconsumed suffix is the minus-one remainder.
    private static int rootAppendingStart(@NonNull OcGggBtbmsColumn colRoot, int r, @NonNull OcGggBtbmsColumn colTail,
            int t) {
        List<MarkedForest> heightsRoot = new ArrayList<>();
        for (OcGggBtbmsItem en : colRoot.items()) {
            heightsRoot.add(toHeight(en.height(), r));
        }
        List<MarkedForest> heightsTail = new ArrayList<>();
        for (OcGggBtbmsItem en : colTail.withoutLastItem().items()) {
            heightsTail.add(toHeight(en.height(), t));
        }
        int ir = 0;
        int it = 0;
        while (ir < heightsRoot.size() && it < heightsTail.size()) {
            int c = heightCmp(heightsRoot.get(ir), heightsTail.get(it));
            if (c <= 0) {
                ir++;
            }
            if (c >= 0) {
                it++;
            }
        }
        return ir;
    }

    private static @NonNull MarkedForest toHeight(@NonNull OcGggBtbmsMatrix height, int r) {
        List<List<MarkedEntry>> cols = new ArrayList<>();
        for (OcGggBtbmsColumn col : height.columns()) {
            List<MarkedEntry> entries = new ArrayList<>();
            for (OcGggBtbmsItem en : col.items()) {
                boolean mark = en.value() >= r;
                entries.add(new MarkedEntry(mark, mark ? en.value() - r : en.value(), toHeight(en.height(), r)));
            }
            cols.add(entries);
        }
        return new MarkedForest(cols);
    }

    // heightEntryCmp (Btbm.hs): the marked flag first (the marked, above-threshold side is
    // greater), then the value, then the height.
    private static int heightEntryCmp(@NonNull MarkedEntry a, @NonNull MarkedEntry b) {
        int c = Boolean.compare(a.mark(), b.mark());
        if (c != 0) {
            return c;
        }
        c = Integer.compare(a.value(), b.value());
        if (c != 0) {
            return c;
        }
        return heightCmp(a.height(), b.height());
    }

    // heightCmp (Btbm.hs): columns lexicographically, entries within a column lexicographically,
    // a proper prefix smaller; an equal-length exhausted column continues with the next one.
    private static int heightCmp(@NonNull MarkedForest a, @NonNull MarkedForest b) {
        List<List<MarkedEntry>> ca = a.cols();
        List<List<MarkedEntry>> cb = b.cols();
        int shared = Math.min(ca.size(), cb.size());
        for (int i = 0; i < shared; i++) {
            List<MarkedEntry> ra = ca.get(i);
            List<MarkedEntry> rb = cb.get(i);
            int sharedEntries = Math.min(ra.size(), rb.size());
            for (int j = 0; j < sharedEntries; j++) {
                int c = heightEntryCmp(ra.get(j), rb.get(j));
                if (c != 0) {
                    return c;
                }
            }
            int c = Integer.compare(ra.size(), rb.size());
            if (c != 0) {
                return c;
            }
        }
        return Integer.compare(ca.size(), cb.size());
    }

    // hasNextLayer (Btbm.hs): whether the last column of the current level exists and is non-empty.
    private static boolean hasNextLayer(@NonNull OcGggBtbmsMatrix e) {
        List<OcGggBtbmsColumn> cols = e.columns();
        return !cols.isEmpty() && !cols.get(cols.size() - 1).items().isEmpty();
    }

    // nextLayer (Btbm.hs): the height matrix of the last entry of the last column.
    private static @NonNull OcGggBtbmsMatrix nextLayer(@NonNull OcGggBtbmsMatrix e) {
        return lastColumn(e).items().get(lastColumn(e).items().size() - 1).height();
    }

    // skipLayers (Btbm.hs): follow the route the given number of times.
    private static @NonNull OcGggBtbmsMatrix skipLayers(@NonNull OcGggBtbmsMatrix e, int layers) {
        OcGggBtbmsMatrix current = e;
        for (int i = 0; i < layers; i++) {
            current = nextLayer(current);
        }
        return current;
    }

    private static @NonNull OcGggBtbmsColumn lastColumn(@NonNull OcGggBtbmsMatrix e) {
        return e.columns().get(e.columns().size() - 1);
    }

    // tailCol (Btbm.hs): the zero-based column label of the stopping column, counted along the
    // route - the cumulative column count up to the stopping forest plus its last index.
    private static int tailCol(@NonNull OcGggBtbmsMatrix e, int tLayer) {
        int left = 0;
        OcGggBtbmsMatrix current = e;
        for (int i = 0; i < tLayer; i++) {
            left += current.length();
            current = nextLayer(current);
        }
        return left + current.length() - 1;
    }

    // root (Btbm.hs): the value of the stopping column's last entry, the right-upper element - the
    // zero-based label of its parent column, the bad root.
    private static int root(@NonNull OcGggBtbmsMatrix e, int tLayer) {
        OcGggBtbmsColumn stopping = lastColumn(skipLayers(e, tLayer));
        return stopping.items().get(stopping.items().size() - 1).value();
    }
}
