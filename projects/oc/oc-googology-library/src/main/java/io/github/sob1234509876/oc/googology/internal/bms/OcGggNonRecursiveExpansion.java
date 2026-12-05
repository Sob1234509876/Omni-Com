package io.github.sob1234509876.oc.googology.internal.bms;

import lombok.NonNull;

import java.util.List;
import java.util.Objects;

/*
 * The non-recursive expansion of a non-recursive BMS expression, as described by the second reference
 * article (documents/AI/bms/non-recursive-bms-zh.raw.wiki): when the last column has a lowermost
 * non-zero element but that element has no parent, the expression has no bad root, so the article
 * removes the LNZ from the last column, adds one to the rows that remain, and appends an infinite
 * tail of ones.
 *
 * The two worked examples of the article are exactly this shape:
 *
 * (1,1,1)(2,2,1)    becomes   (1,1,1)(2,2)(3,3,1,1,1,1,...)
 * (1,1)(2,2,1)(3,1) becomes  (1,1)(2,2,1)(3)(4,1,1,1,1,...)
 *
 * The truncated last column stays in place - it is part of fixed() - and the infinite column is
 * appended after it. The result is a description, not a finite matrix: its new last column has
 * infinitely many ones, while every column of an OcGggBmsMatrix is finite. It therefore cannot be an
 * OcGggNonRecursiveBms value (and is not one), which is why the non-recursive fundamental sequence
 * reports "no finite element" for this case and this record is what exposes the article's rule. The
 * article does not define a comparison between two such infinite columns, so this record deliberately
 * has no order: it is the rendering of the expansion, not a new ordinal value.
 */
// A record is the CODE STYLE's shape for an inert data carrier; the compact constructor validates and
// freezes the two components.
public record OcGggNonRecursiveExpansion(@NonNull OcGggBmsMatrix fixed, @NonNull List<Integer> column) {

    // Validates and freezes the two components: the column list is copied, so the record stays
    // immutable whatever the caller does with the list it passed in.
    public OcGggNonRecursiveExpansion {
        Objects.requireNonNull(fixed, "fixed");
        Objects.requireNonNull(column, "column");
        column = List.copyOf(column);
    }

    // The article's notation for the infinite expansion, for example (1,1,1)(2,2)(3,3,1,1,1,1,…).
    // The ellipsis stands for the remaining rows of the infinite tail, all of them ones.
    @Override
    public @NonNull String toString() {
        StringBuilder text = new StringBuilder(fixed.toString());
        text.append('(');
        for (int row = 0; row < column.size(); row++) {
            if (row > 0) {
                text.append(',');
            }
            text.append(column.get(row));
        }
        if (!column.isEmpty()) {
            text.append(',');
        }
        text.append("1,1,1,1,…)");
        return text.toString();
    }
}
