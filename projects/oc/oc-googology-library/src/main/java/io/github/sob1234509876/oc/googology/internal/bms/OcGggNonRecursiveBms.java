package io.github.sob1234509876.oc.googology.internal.bms;

import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/*
 * A non-recursive Bashicu matrix (non-recursive BMS, NRBMS): the matrix shape of OcGggBmsMatrix read
 * with the extra rules of the Chinese Googology Wiki article
 * documents/AI/bms/non-recursive-bms-zh.raw.wiki.
 *
 * The article's rules are:
 *
 * - First column. The first column is a run of ones, for example (1), (1,1) or (1,1,1). This replaces
 *   BMS's all-zero first column: non-recursive BMS is a notation of non-recursive ordinals, which
 *   start at one rather than at zero.
 * - Trailing zeros. A zero at the end of a column is the same as nothing there, and zeros may be
 *   appended freely: (1,1,1,1)(2,2,1)(3,3,2) = (1,1,1,1,0)(2,2,1,0,0)(3,3,2,0,0). This is the same
 *   canonical short form OcGggBmsMatrix already enforces.
 * - Successor. A last column of a single (1) is the successor: (1,1,1)(2,2)(1) = (1,1,1)(2,2) + 1.
 *   isSuccessor(), successor() and predecessor() implement this rule. Note the difference from plain
 *   BMS, where the last column (1) is the omega limit: in non-recursive BMS the base value is one, so
 *   appending (1) is the next value.
 * - Limit. Otherwise, if the LNZ (lowermost non-zero) element of the last column finds a parent by
 *   the ordinary BMS rules, the expression is a limit and the ordinary BMS bad-root expansion is
 *   used: (1,1,1)(2,2)(3,3,1,1) expands to (1,1,1)(2,2)(3,3,1)(4,4,2)(5,5,3)... 
 *   (fundamentalSequence(int)).
 * - Non-recursive expansion. If the LNZ has no parent, there is no bad root, and the article removes
 *   the LNZ, adds one to the remaining rows of the last column and appends an infinite tail of ones.
 *   (1,1,1)(2,2,1) becomes (1,1,1)(2,2)(3,3,1,1,1,1,...). That infinite column cannot be a finite
 *   matrix, so it is reported as an OcGggNonRecursiveExpansion description by nonRecursiveExpansion()
 *   and fundamentalSequence(int) has no finite element to return for it.
 *
 * Order. On finite expressions this type reuses the notation's lexicographic order through
 * OcGggBmsOrder: columns from the left, rows from the top, a prefix column smaller, the longer matrix
 * larger when the common columns agree. The same caveat as for OcGggBmsOrdinal applies: the article's
 * rules are not a proof that the lexicographic order coincides with the ordinal order for every form,
 * and this layer does not attempt the deep standard-form decision.
 *
 * No from-BMS/to-BMS bridge. The two reference articles define different notations and neither gives
 * a translation between them. There is a purely syntactic correspondence - add one to every entry of
 * a BMS matrix and its first column becomes a run of ones - and that map does preserve the
 * lexicographic order, but neither article claims that it preserves the ordinals the matrices denote
 * (BMS is zero-based, NRBMS one-based, and NRBMS is about non-recursive ordinals). A bridge would
 * therefore be a guess, so this class does not offer one.
 */
// The constructor is a pure field assignment, so Lombok generates it; equality is the plain per-field
// comparison over the single matrix field, so Lombok's EqualsAndHashCode is allowed (CODE STYLE
// section 6).
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode
public final class OcGggNonRecursiveBms implements OcGggOrdinal {

    @NonNull
    private final OcGggBmsMatrix matrix;

    // Reads a matrix in the article's notation, normalising the trailing zeros first. The first
    // column must be a run of ones and the last column must have a non-zero entry (the empty matrix
    // is allowed and is zero; a last column of all zeros is not a non-recursive BMS standard form).
    public static @NonNull OcGggNonRecursiveBms of(@NonNull int[][] columns) {
        return of(OcGggBmsMatrix.canonical(columns));
    }

    // Reads an already canonical matrix in the article's notation. The matrix is normalised again (a
    // no-op for a canonical one, and a convenience for a builder result), and the same shape rules as
    // of(int[][]) are checked.
    public static @NonNull OcGggNonRecursiveBms of(@NonNull OcGggBmsMatrix matrix) {
        Objects.requireNonNull(matrix, "matrix");
        OcGggBmsMatrix canonical = OcGggBmsMatrix.canonical(columnsToArray(matrix));
        requireNonRecursiveForm(canonical);
        return new OcGggNonRecursiveBms(canonical);
    }

    // Parses the textual matrix notation, for example "(1,1,1)(2,2)(1)", and applies the shape rules
    // of of(int[][]).
    public static @NonNull OcGggNonRecursiveBms parse(@NonNull String text) {
        return of(OcGggBmsMatrix.parse(text));
    }

    // The canonical matrix behind this expression.
    public @NonNull OcGggBmsMatrix matrix() {
        return matrix;
    }

    // The number of rows: the height of the tallest column.
    public int rows() {
        return matrix.rows();
    }

    // The number of columns.
    public int length() {
        return matrix.length();
    }

    // Whether this is the empty matrix, read as zero.
    public boolean isEmpty() {
        return matrix.isEmpty();
    }

    // The empty matrix is the article's zero ("0和空等价" in the article's wording).
    @Override
    public boolean isZero() {
        return matrix.isEmpty();
    }

    // Only the empty matrix is finite: it is the finite 0, and every non-empty non-recursive
    // expression denotes a transfinite ordinal (the notation's first column is a run of ones, so its
    // smallest non-empty value is 1 and nothing in it names a natural above zero).
    @Override
    public boolean isFinite() {
        return matrix.isEmpty();
    }

    // Non-recursive ordinals are countable by construction.
    @Override
    public boolean isCountable() {
        return true;
    }

    // No expression of this notation names an aleph.
    @Override
    public boolean isAleph() {
        return false;
    }

    // This notation does not judge regularity at all - no node of the article is a named regular
    // ordinal - so the conservative answer is no.
    @Override
    public boolean isRegular() {
        return false;
    }

    // Whether the last column is the single (1), which the article defines as the successor case.
    // The empty matrix (zero) is not a successor.
    @Override
    public boolean isSuccessor() {
        return !matrix.isEmpty()
                && matrix.columns().get(matrix.length() - 1).equals(List.of(1));
    }

    // The beta with beta + 1 = this: the matrix without its last (1) column. Null for zero and for
    // limit expressions.
    @Override
    public @Nullable OcGggOrdinal getPredecessor() {
        if (!isSuccessor()) {
            return null;
        }
        return of(matrix.removeLastColumn());
    }

    /*
     * The n-th element of the fundamental sequence, with the article's indexing: the index counts the
     * copies of the bad part, so S[0] is the good part G. The contract mirrors OcGggBmsOrdinal's:
     * negative n throws; zero and the successor (1) have no fundamental sequence and report empty;
     * and the article's non-recursive case (an LNZ without a parent) also reports empty, because its
     * expansion ends in an infinite tail of ones - there is no finite matrix to enumerate, and
     * inventing one would be a guess (see nonRecursiveExpansion for the honest description the
     * article gives). The bad-root case expands like BMS, under the same column budget.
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
        if (!analysis.hasBadRoot()) {
            return Optional.empty();
        }
        long width = (long) analysis.badRoot()
                + (long) n * (matrix.length() - 1 - analysis.badRoot());
        if (width > OcGggBmsOrdinal.MAX_EXPANSION_COLUMNS) {
            return Optional.empty();   // the element would not be writable down at this implementation's bound
        }
        return Optional.of(of(analysis.expand(n)));
    }

    // The successor S ~ (1): the article's successor step. The result is again a non-recursive BMS
    // form (its first column is unchanged and its last column is the single (1)).
    public @NonNull OcGggNonRecursiveBms successor() {
        return of(matrix.appendColumn(1));
    }

    // The beta with beta + 1 = this: the matrix without its last (1) column. Empty for zero and for
    // limit expressions.
    public @NonNull Optional<OcGggNonRecursiveBms> predecessor() {
        if (!isSuccessor()) {
            return Optional.empty();
        }
        return Optional.of(of(matrix.removeLastColumn()));
    }

    // Whether the LNZ of the last column has a parent, i.e. whether the BMS bad root is defined.
    public boolean hasBadRoot() {
        return !matrix.isEmpty() && OcGggBmsAnalysis.of(matrix).hasBadRoot();
    }

    /*
     * The index-th element of the fundamental sequence when the ordinary BMS bad-root expansion
     * applies, or empty when the expression is zero, is the successor (1), or falls into the
     * article's non-recursive case (no bad root, so no finite fundamental sequence element exists;
     * see nonRecursiveExpansion()). The expansion is the same one OcGggBmsOrdinal implements, with
     * the article's indexing: the index counts the copies of the bad part, so S[0] is the good part
     * G. The article's example (1,1,1)(2,2)(3,3,1,1) expands to (1,1,1)(2,2)(3,3,1)(4,4,2)(5,5,3)...
     * and the finite elements are the prefixes of that concatenation.
     */
    public @NonNull Optional<OcGggNonRecursiveBms> fundamentalSequence(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("the fundamental sequence index must not be negative, but it is "
                    + index);
        }
        if (matrix.isEmpty() || isSuccessor()) {
            return Optional.empty();
        }
        OcGggBmsAnalysis analysis = OcGggBmsAnalysis.of(matrix);
        if (!analysis.hasBadRoot()) {
            return Optional.empty();
        }
        return Optional.of(of(analysis.expand(index)));
    }

    /*
     * The article's non-recursive expansion, present exactly when the last column has a lowermost
     * non-zero element without a parent: the LNZ and the zero rows below it are removed from the last
     * column, one is added to the rows that remain, and the new column is completed with an infinite
     * tail of ones. The truncated last column stays in place, so (1,1,1)(2,2,1) becomes
     * (1,1,1)(2,2)(3,3,1,1,1,1,...). The result is an OcGggNonRecursiveExpansion description because
     * an infinite column is not a finite matrix; empty for zero, for the successor (1) and for
     * expressions where the ordinary bad-root expansion applies.
     */
    public @NonNull Optional<OcGggNonRecursiveExpansion> nonRecursiveExpansion() {
        if (matrix.isEmpty() || isSuccessor()) {
            return Optional.empty();
        }
        OcGggBmsAnalysis analysis = OcGggBmsAnalysis.of(matrix);
        if (analysis.hasBadRoot()) {
            return Optional.empty();
        }
        int lnzRow = analysis.lowermostNonZeroRow();
        if (lnzRow < 0) {
            return Optional.empty();
        }
        List<Integer> last = matrix.columns().get(matrix.length() - 1);
        List<Integer> truncated = new ArrayList<>(lnzRow);
        List<Integer> column = new ArrayList<>(lnzRow);
        for (int row = 0; row < lnzRow; row++) {
            truncated.add(last.get(row));
            column.add(last.get(row) + 1);
        }
        OcGggBmsMatrix fixed = matrix.removeLastColumn();
        if (!truncated.isEmpty()) {
            fixed = fixed.appendColumn(truncated.stream().mapToInt(Integer::intValue).toArray());
        }
        return Optional.of(new OcGggNonRecursiveExpansion(fixed, column));
    }

    /*
     * The shared lexicographic order: columns from the left, rows from the top, a prefix column
     * smaller, the longer matrix larger when every common column is equal. The same rule and caveats
     * as OcGggBmsOrdinal's. Against the library's finite ordinals the empty matrix is the finite
     * zero and every non-empty expression is transfinite, so it sits above all of them; against a
     * BMS ordinal (and any other notation) the comparison refuses, because cross-notation comparison
     * needs the register mechanism the roadmap reserves.
     */
    @Override
    public int compareTo(@NonNull OcGggOrdinal other) {
        if (other instanceof OcGggNonRecursiveBms that) {
            return OcGggBmsOrder.compare(matrix, that.matrix);
        }
        if (other instanceof OcGggBmsOrdinal) {
            throw new UnsupportedOperationException("a non-recursive BMS ordinal and a BMS ordinal are not"
                    + " comparable yet; cross-notation comparison waits for the register mechanism");
        }
        if (other instanceof OcGggDefaultOrdinal finite) {
            return isZero() ? Long.compare(0, finite.value()) : 1;
        }
        throw new UnsupportedOperationException("cannot compare a non-recursive BMS ordinal with "
                + other.getClass().getName());
    }

    // The matrix's rendering, for example (1,1,1)(2,2)(1); () for zero.
    @Override
    public @NonNull String toString() {
        return matrix.toString();
    }

    // The empty matrix is zero and passes vacuously; otherwise the first column must be a run of
    // ones and the last column must carry a non-zero entry.
    private static void requireNonRecursiveForm(@NonNull OcGggBmsMatrix matrix) {
        if (matrix.isEmpty()) {
            return;
        }
        List<Integer> first = matrix.columns().get(0);
        for (int row = 0; row < first.size(); row++) {
            if (first.get(row) != 1) {
                throw new IllegalArgumentException("the first column of a non-recursive BMS form must be a run of"
                        + " ones, but it is " + first + "; " + matrix + " is not a non-recursive BMS form");
            }
        }
        List<Integer> last = matrix.columns().get(matrix.length() - 1);
        boolean anyNonZero = false;
        for (int value : last) {
            if (value != 0) {
                anyNonZero = true;
                break;
            }
        }
        if (!anyNonZero) {
            throw new IllegalArgumentException("the last column of a non-recursive BMS form must have a non-zero"
                    + " entry, but it is " + last + "; " + matrix + " is not a non-recursive BMS form");
        }
    }

    private static @NonNull int[][] columnsToArray(@NonNull OcGggBmsMatrix matrix) {
        int[][] raw = new int[matrix.length()][];
        for (int column = 0; column < raw.length; column++) {
            List<Integer> values = matrix.columns().get(column);
            raw[column] = new int[values.size()];
            for (int row = 0; row < values.size(); row++) {
                raw[column][row] = values.get(row);
            }
        }
        return raw;
    }
}
