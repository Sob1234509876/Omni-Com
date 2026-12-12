package io.github.sob1234509876.oc.googology.internal.btbms;

import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/*
 * A BTBMS matrix in internal (zero-based) form, read as an ordinal over the shared OcGggOrdinal
 * vocabulary.
 *
 * What this type is. BTBMS (Bubby3's Transfinite Bashicu Matrix System) is the strongest of the
 * current extended BMS-family ordinal notations: a matrix is a list of columns, a column is a list
 * of entries, and each entry carries a whole height matrix below it, so the structure is recursive
 * where plain BMS is a flat rectangle. The expansion logic is a port of the community reference
 * implementation Cream-CN/expander2.haskell (GPL-3.0), file src/OmegaY/Fam/Tree/Btbm.hs, which the
 * project pins as the semantic authority; the definition text
 * (documents/AI/btbms/btbms-zh.raw.wiki) serves as the vocabulary and structure reference. The
 * internal entry values are zero-based parent column labels; the textual form carries them
 * one-based, and the bare text "(0)" is the rendering of an empty column, not of a zero entry.
 *
 * Zero and successors. The empty matrix is the ordinal zero. A matrix whose last top-level column
 * is an empty column is a successor; finite ordinals are exactly the matrices all of whose columns
 * are empty, their value being the column count - plain BMS writes them with (0) columns, this
 * notation with the reference's rendering of the empty column, which is the same text "(0)".
 *
 * Expansion. getFsElement ports the reference's fundamental sequence: the stopping column is found
 * by following last column -> last entry -> height matrix until a single-row entry (the
 * right-upper element) is reached; its parent column is the bad root. The one-entry special rule
 * replaces the containing entry by copies of itself with its height matrix's last column removed
 * (the reference adds one extra copy when the entry is alone in its column); the general rule
 * builds the minus-one remainder with a two-cursor relative-key scan and assembles the copies for
 * j = index down to 1 at the stopping column's site. The FS of the empty matrix and of a successor
 * is reported empty, following the library's BMS convention, while the reference's raw fs returns
 * the matrix itself resp. the predecessor there.
 *
 * Honesty. Comparing two matrices of this notation is the exact, total, transitive lexicographic
 * syntax order (entries by value then height, proper prefixes smaller), the same order the
 * reference's plainCmp defines. Against the library's finite ordinals the column count decides;
 * against any other notation the comparison refuses, because cross-notation comparison waits for
 * the register mechanism the roadmap keeps beside the notations - refusing beats guessing.
 *
 * Bad matrices and budgets. The general rule with an empty minus-one remainder (the root column
 * being the last column of its level) is the definition's bad matrix, whose expansion is left
 * undefined; this type throws IllegalArgumentException there, mirroring the reference's crash,
 * which the Lean well-ordering port records as its 'Illegal state' case. A materialised element is
 * also bounded by MAX_EXPANSION_COLUMNS, an implementation budget, not a mathematical claim.
 */
// The constructor is a pure field assignment, so Lombok generates it. Equality is a plain per-field
// comparison over the single matrix field, so Lombok's EqualsAndHashCode is allowed here (CODE STYLE
// section 6).
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode
public final class OcGggBtbmsOrdinal implements OcGggOrdinal {

    // The element a fundamental sequence may materialise would have at most this many columns: an
    // implementation bound, not a mathematical claim.
    public static final int MAX_EXPANSION_COLUMNS = 2048;

    // The matrix (0)(1): the notation's omega under the reference's rendering, the only transfinite
    // node this type names as regular without analysis.
    private static final OcGggBtbmsMatrix OMEGA = OcGggBtbmsMatrix
            .of(OcGggBtbmsColumn.empty(), OcGggBtbmsColumn.of(OcGggBtbmsItem.of(0)));

    @NonNull
    private final OcGggBtbmsMatrix matrix;

    // Reads a matrix as an ordinal. The matrix must be legal, which of(...) factories of
    // OcGggBtbmsMatrix guarantee; a matrix built through the record constructors is re-validated
    // here, so an illegal form cannot become an ordinal.
    public static @NonNull OcGggBtbmsOrdinal of(@NonNull OcGggBtbmsMatrix matrix) {
        Objects.requireNonNull(matrix, "matrix");
        OcGggBtbmsMatrix.validate(matrix);
        return new OcGggBtbmsOrdinal(matrix);
    }

    // The matrix behind this ordinal.
    public @NonNull OcGggBtbmsMatrix matrix() {
        return matrix;
    }

    // The number of top-level columns.
    public int length() {
        return matrix.length();
    }

    // Whether this is the empty matrix, the ordinal zero.
    public boolean isEmpty() {
        return matrix.isEmpty();
    }

    // The empty matrix is the ordinal zero.
    @Override
    public boolean isZero() {
        return matrix.isEmpty();
    }

    // A finite ordinal is a matrix whose every column is an empty column; its value is the column
    // count. Every other matrix is transfinite.
    @Override
    public boolean isFinite() {
        for (OcGggBtbmsColumn column : matrix.columns()) {
            if (!column.items().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    // BTBMS ordinals are countable by construction: a matrix is a finite list of finite columns.
    @Override
    public boolean isCountable() {
        return true;
    }

    // No matrix of this notation names an aleph.
    @Override
    public boolean isAleph() {
        return false;
    }

    // Conservative convention, the BMS one: only the nodes this notation can name without analysis
    // count as regular - the finite ordinal 1 (one empty column; 0 is singular) and omega, the
    // matrix (0)(1). Whether any other matrix denotes a regular ordinal is not decided here.
    @Override
    public boolean isRegular() {
        if (isFinite()) {
            return matrix.length() == 1;
        }
        return matrix.equals(OMEGA);
    }

    // In the reference's form the successor step appends an empty column, rendered "(0)", so a
    // non-empty matrix is a successor exactly when its last column is empty. The empty matrix
    // (zero) is not a successor.
    @Override
    public boolean isSuccessor() {
        return matrix.endsWithEmptyColumn();
    }

    // The beta with beta + 1 = this: the matrix without its last column when the last column is
    // empty. Null for zero and for limit ordinals.
    @Override
    public @Nullable OcGggOrdinal getPredecessor() {
        if (!isSuccessor()) {
            return null;
        }
        return of(matrix.removeLastColumn());
    }

    /*
     * The n-th element of the reference's fundamental sequence, or empty when this ordinal has
     * none. The assembly places index copies (j = index down to 1, each ascended j times) at the
     * stopping column's site; for the notation's omega (0)(1) this reads E[n] = n + 1 empty
     * columns, i.e. omega[n] = n, matching the library's BMS convention.
     *
     * The contract: a negative index is the caller's mistake and throws; zero and successors have
     * no fundamental sequence and report empty; a bad matrix - the general rule with an empty
     * minus-one remainder - is not a standard form, the caller's mistake, and throws; and an
     * element beyond MAX_EXPANSION_COLUMNS is not materialised, which throws as well (the task's
     * explicit budget rule; the BMS ordinal reports its budget excess as empty instead).
     */
    @Override
    public @NonNull Optional<@Nullable OcGggOrdinal> getFsElement(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("the fundamental sequence index must not be negative, but it is "
                    + n);
        }
        if (matrix.isEmpty() || isSuccessor()) {
            return Optional.empty();
        }
        OcGggBtbmsAnalysis analysis = OcGggBtbmsAnalysis.of(matrix);
        OcGggBtbmsMatrix element = analysis.isSpecial()
                ? analysis.expandSpecial(n)
                : analysis.standardCase(n);
        return Optional.of(of(element));
    }

    /*
     * The lexicographic syntax order (see the class documentation). Against the library's finite
     * ordinals the column count decides - a finite matrix is a natural written in empty columns -
     * a transfinite matrix is above every finite ordinal; against any other notation, including
     * the plain BMS ordinal the library also carries, the comparison refuses.
     */
    @Override
    public int compareTo(@NonNull OcGggOrdinal other) {
        if (other instanceof OcGggBtbmsOrdinal that) {
            return OcGggBtbmsOrder.compare(matrix, that.matrix);
        }
        if (other instanceof OcGggDefaultOrdinal finite) {
            return isFinite() ? Long.compare(matrix.length(), finite.value()) : 1;
        }
        throw new UnsupportedOperationException("cannot compare a BTBMS ordinal with " + other.getClass().getName()
                + "; cross-notation comparison waits for the register mechanism");
    }

    // The matrix's rendering; the empty matrix renders as the empty string, an empty column as
    // "(0)", an entry as its one-based value with "^height" when its height matrix is non-empty.
    @Override
    public @NonNull String toString() {
        return matrix.toString();
    }
}
