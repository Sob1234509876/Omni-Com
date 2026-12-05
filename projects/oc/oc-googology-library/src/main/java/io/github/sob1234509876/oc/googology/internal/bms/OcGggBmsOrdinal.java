package io.github.sob1234509876.oc.googology.internal.bms;

import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/*
 * A Bashicu matrix in standard form, read as an ordinal over the shared OcGggOrdinal vocabulary and
 * ordered by the lexicographic rule of the notation: compare the columns from the left, compare each
 * column row by row from the top, and if every compared column is equal, the longer matrix is the
 * larger one.
 *
 * What the order is claimed to be. On standard forms this lexicographic order coincides with the
 * order of the ordinals the matrices denote: (0)(1) is omega, (0)(1)(1) is omega^2, (0)(1)(2) is
 * omega^omega and (0,0)(1,1) is epsilon_0, so (0,0)(1,1) > (0)(1)(2). Those identifications come
 * from the reference, not from this class: this class does not compute the ordinal of a matrix. For
 * a matrix that is not a standard form the two orders come apart, and construction normalises the
 * trailing-zero writing and rejects a first column that is not all zeros, but it does not decide the
 * deep standard-form conditions (the closure from the reference's limit sequence under predecessor
 * and expansion). Passing a matrix that is not a genuine standard form is the caller's mistake; the
 * order is only promised for the standard ones.
 *
 * Expansion. getFsElement implements the reference's expansion rules: the empty matrix is zero; a
 * matrix whose last column is all zeros is the successor of the matrix without that column;
 * otherwise the LNZ (lowermost non-zero) element of the last column determines the parent chain, the
 * bad root, the good part G, the bad part B, the ascension offset vector delta and the copies B_m,
 * and S[n] = G ~ B_0 ~ ... ~ B_{n-1} with B_0 = B. The copies add m*delta only at elements whose
 * ancestor chain passes through the bad root, which is the reference's ancestor exception.
 *
 * Honesty. The comparison between two matrices of this notation is exact, total and transitive.
 * Against a finite ordinal the column count decides; against another notation the comparison either
 * delegates or refuses - cross-notation comparison waits for the register mechanism the roadmap
 * keeps beside the notations, and refusing beats guessing.
 */
// The constructor is a pure field assignment, so Lombok generates it. Equality is a plain per-field
// comparison over the single matrix field, so Lombok's EqualsAndHashCode is allowed here (CODE STYLE
// section 6).
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode
public final class OcGggBmsOrdinal implements OcGggOrdinal {

    // The element a fundamental sequence may materialise would have at most this many columns: an
    // implementation bound, not a mathematical claim.
    public static final int MAX_EXPANSION_COLUMNS = 2048;

    @NonNull
    private final OcGggBmsMatrix matrix;

    // Reads a matrix as an ordinal, normalising it first: trailing zeros are dropped and the empty
    // matrix is the ordinal zero. The first column must be all zeros (after normalisation, (0)),
    // because that is where a BMS form starts; a first column that is not all zeros is rejected.
    public static @NonNull OcGggBmsOrdinal of(@NonNull int[][] columns) {
        return of(OcGggBmsMatrix.canonical(columns));
    }

    // Reads an already canonical matrix as an ordinal. The matrix is not re-normalised (it cannot
    // need it), but its first column must be all zeros. The empty matrix is the ordinal zero.
    public static @NonNull OcGggBmsOrdinal of(@NonNull OcGggBmsMatrix matrix) {
        Objects.requireNonNull(matrix, "matrix");
        requireZeroBase(matrix);
        return new OcGggBmsOrdinal(matrix);
    }

    // The canonical matrix behind this ordinal.
    public @NonNull OcGggBmsMatrix matrix() {
        return matrix;
    }

    // The number of rows of the matrix.
    public int rows() {
        return matrix.rows();
    }

    // The number of columns of the matrix.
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

    // Every column the single zero column: the BMS writing of a finite ordinal, whose value is the
    // column count (n columns of (0) is n; the empty matrix is 0). Every other matrix is transfinite.
    @Override
    public boolean isFinite() {
        for (List<Integer> column : matrix.columns()) {
            if (column.size() != 1 || column.get(0) != 0) {
                return false;
            }
        }
        return true;
    }

    // BMS ordinals are countable by construction: a matrix is a finite sequence of finite columns.
    @Override
    public boolean isCountable() {
        return true;
    }

    // No matrix of this notation names an aleph.
    @Override
    public boolean isAleph() {
        return false;
    }

    // Conservative convention: only the nodes this notation can name without analysis count as
    // regular - the finite ordinal 1 (one (0) column; 0 is singular) and omega, the matrix (0)(1).
    // Whether any other matrix denotes a regular ordinal is not decided here.
    @Override
    public boolean isRegular() {
        if (isFinite()) {
            return matrix.length() == 1;
        }
        return matrix.columns().equals(List.of(List.of(0), List.of(1)));
    }

    // In the canonical short form the successor step appends a (0) column, so a non-empty matrix is
    // a successor exactly when its last column is (0) (a canonical column ending in zero is the
    // single (0)). The empty matrix (zero) is not a successor. Note that a last column of a single
    // (1) is NOT a successor in plain BMS: it is the omega limit, handled by the bad-root expansion.
    // The single-(1) successor rule is the non-recursive variant's; see OcGggNonRecursiveBms.
    @Override
    public boolean isSuccessor() {
        return !matrix.isEmpty() && matrix.columns().get(matrix.length() - 1).equals(List.of(0));
    }

    // The beta with beta + 1 = this: the matrix without its last column when the last column is all
    // zeros. Null for zero and for limit ordinals.
    @Override
    public @Nullable OcGggOrdinal getPredecessor() {
        if (!isSuccessor()) {
            return null;
        }
        return of(matrix.removeLastColumn());
    }

    /*
     * The n-th element of the fundamental sequence, or empty when this ordinal has none. The FS
     * convention is the reference's own reading S[n] = G ~ B_0 ~ ... ~ B_{n-1}, zero-based, with
     * S[0] = G, the good part alone. For omega = (0)(1) this reads S[n] = n copies of (0), i.e.
     * omega[n] = n: getFsElement(2) is (0)(0), the ordinal 2.
     *
     * The contract: a negative index is the caller's mistake and throws; zero and successors have no
     * fundamental sequence and report empty; a last column with a non-zero entry whose LNZ has no
     * parent is not a standard form, which is the caller's mistake and throws; and an element wider
     * than MAX_EXPANSION_COLUMNS is not materialised - an honest budget, reported as empty.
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
        OcGggBmsAnalysis analysis = OcGggBmsAnalysis.of(matrix);
        if (!analysis.hasLowermostNonZero()) {
            return Optional.empty();
        }
        if (!analysis.hasBadRoot()) {
            throw new IllegalArgumentException("the lowermost non-zero element of " + matrix
                    + " has no parent, so the matrix has no bad root and is not a standard form");
        }
        long width = (long) analysis.badRoot()
                + (long) n * (matrix.length() - 1 - analysis.badRoot());
        if (width > MAX_EXPANSION_COLUMNS) {
            return Optional.empty();   // the element would not be writable down at this implementation's bound
        }
        return Optional.of(of(analysis.expand(n)));
    }

    /*
     * The lexicographic order: columns from the left, each column row by row from the top, a shorter
     * column smaller when it is a prefix, and the longer matrix larger when every common column is
     * equal. For standard forms this is the order of the ordinals the matrices denote (see the class
     * documentation for the claim and its source). Against the library's finite ordinals the column
     * count decides; against a non-recursive BMS ordinal (and any other notation) the comparison
     * refuses, because cross-notation comparison needs the register mechanism the roadmap reserves.
     */
    @Override
    public int compareTo(@NonNull OcGggOrdinal other) {
        if (other instanceof OcGggBmsOrdinal that) {
            return OcGggBmsOrder.compare(matrix, that.matrix);
        }
        if (other instanceof OcGggDefaultOrdinal finite) {
            // A finite matrix is a natural written in columns, so the column count is the value;
            // a transfinite matrix is above every finite ordinal.
            return isFinite() ? Long.compare(matrix.length(), finite.value()) : 1;
        }
        if (other instanceof OcGggNonRecursiveBms) {
            throw new UnsupportedOperationException("a BMS ordinal and a non-recursive BMS ordinal are not"
                    + " comparable yet; cross-notation comparison waits for the register mechanism");
        }
        throw new UnsupportedOperationException("cannot compare a BMS ordinal with " + other.getClass().getName());
    }

    // The matrix's rendering, for example (0)(1,1)(2); () for zero.
    @Override
    public @NonNull String toString() {
        return matrix.toString();
    }

    // The empty matrix has no first column, so the zero base holds vacuously.
    private static void requireZeroBase(@NonNull OcGggBmsMatrix matrix) {
        if (matrix.columns().isEmpty()) {
            return;
        }
        List<Integer> first = matrix.columns().get(0);
        for (int row = 0; row < first.size(); row++) {
            if (first.get(row) != 0) {
                throw new IllegalArgumentException("the first column of a BMS ordinal must be all zeros, but it is "
                        + first + "; " + matrix + " is not a standard form");
            }
        }
    }
}
