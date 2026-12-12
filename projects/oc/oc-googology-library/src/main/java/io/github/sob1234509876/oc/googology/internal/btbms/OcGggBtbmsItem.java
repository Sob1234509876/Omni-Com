package io.github.sob1234509876.oc.googology.internal.btbms;

import lombok.NonNull;

import java.util.Objects;

/*
 * One entry of a BTBM column: the parent-label value together with the height matrix hanging below
 * it, the definition's v^X writing. An empty height matrix is the single-row item.
 *
 * Values follow the reference implementation's internal convention (Cream-CN/expander2.haskell,
 * Btbm.hs): they are the zero-based parent column label, while the textual form carries them
 * one-based - parse subtracts one, toString adds one back. That keeps the displayed values positive
 * integers as the definition's legality wording assumes, and it makes the bare text "(0)" the
 * rendering of an empty column rather than a zero entry.
 *
 * The record enforces the local invariant (non-negative value, present height) only; the two
 * cross-column legality constraints of the definition are positional and are checked by
 * OcGggBtbmsMatrix.validate when a whole matrix is admitted.
 */
public record OcGggBtbmsItem(int value, @NonNull OcGggBtbmsMatrix height) {

    public OcGggBtbmsItem {
        Objects.requireNonNull(height, "height");
        if (value < 0) {
            throw new IllegalArgumentException("a BTBM entry value is a parent column label and must not be"
                    + " negative, but it is " + value);
        }
    }

    // The single-row item v with an empty height matrix.
    public static @NonNull OcGggBtbmsItem of(int value) {
        return new OcGggBtbmsItem(value, OcGggBtbmsMatrix.EMPTY);
    }

    // The item v^X with the given height matrix.
    public static @NonNull OcGggBtbmsItem of(int value, @NonNull OcGggBtbmsMatrix height) {
        return new OcGggBtbmsItem(value, height);
    }

    // Whether the height matrix is empty, the definition's single-row item.
    public boolean singleRow() {
        return height.isEmpty();
    }

    // The textual form: the one-based value, then ^height for a non-single-row item, matching
    // displayEntry in Btbm.hs.
    @Override
    public @NonNull String toString() {
        int displayed = value + 1;
        return singleRow() ? String.valueOf(displayed) : displayed + "^" + height;
    }
}
