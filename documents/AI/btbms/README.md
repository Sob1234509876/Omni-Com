# Reference material

Third party references kept here so that a later implementation does not have to re-fetch them.

## btbms/ - Bubby3's Transfinite Bashicu Matrix System (BTBMS)

- `btbms-zh.raw.wiki` - the raw MediaWiki source of the Chinese Googology Wiki article on BTBMS,
  fetched on 2026-12-12 from https://wiki.googology.top/index.php/BTBMS?action=raw
  (revision 4705, 2026-12-07; see `NOTICE.md` for the full attribution). It contains the complete
  definition (as of this revision, credited to 笑姐姐): the recursive data model (a matrix is a
  list of top-level columns; a column is a list of items; an item is `v^X`, a positive value with
  a height matrix `X`), the column-label rules (a submatrix's leftmost column takes its external
  column's label + 1), the legality constraints (every value < its column label; every height
  matrix column is non-empty and its first item's value >= the outer column's label), the zero
  and successor marks (empty matrix; trailing empty column), and the expansion rules: the
  last-column descent into height matrices, the special rule for a one-item last column whose
  root column is its level's direct external column, the general expansion (minus-one remainder,
  order difference, simple increment, copy section, the bad-matrix case where the expansion is
  undefined), and the fundamental sequence assembly.

## haskell-reference/ - a working expander to port from

- `Btbm.hs`, `Family.hs`, `Tbm.hs`, `BtbmsOmn.hs`, `Matrix.hs`,
  `notation-flows-Tree-README.md` - copied on 2026-12-12 from
  https://github.com/Cream-CN/expander2.haskell (GPL-3.0, same license as this
  repository): `Btbm.hs` is a complete, working BTBMS expander (data model,
  text parse/render, bad-root search, minus-one remainder, simple increment,
  fundamental sequences); `BtbmsOmn.hs` carries BTBMS-to-Omn translation with
  expansion examples usable as test vectors. The wiki article is kept for
  terminology; **the implementation semantics follow the Haskell sources**.

Notes for whoever writes the expander:

- The file is UTF-8 without a byte order mark; read it as UTF-8, not as the platform default.
- The formulas are the original `<math>` blocks, so superscripts (`v^X`) survive, unlike the
  rendered text a page fetch returns. The rendered page also drops the recursive structure - do
  not implement from a rendered fetch.
- The model is recursive, unlike BMS: an item carries a whole height matrix, and column labels
  shift by nesting level. A natural Java representation is a recursive immutable type (matrix /
  column / item), not a flat int matrix like the existing `internal/bms`.
- The article defines `v` as a positive integer; zero appears only through the empty matrix
  (zero mark) and trailing empty columns (successor marks). Ordinary BMS trailing `(0)` columns
  do not exist here - check the successor/predecessor rules first when porting intuition.
- Two worked examples appear inline in the definition ((0)(1(2,1)) and (0)(1(2,1),1) for the
  infinite-row lift offset); they are the smallest acceptance tests. The bad-matrix case must
  throw (the article leaves the expansion undefined) rather than loop.
- Termination is not a worry in theory - the article cites a well-ordering proof in
  ZFC + "for every n < ω there is an n-Mahlo cardinal" (test_alpha0, 2026-10-27, with a Lean 4
  formalization at https://github.com/zball-bz/btbms-formalization) - but a naive recursive
  descent over the height matrices still needs care around the label recomputation on every
  copied column.
- The article links a strength-analysis subpage ([[BTBMS分析]]) that is not copied here; fetch it
  separately if ordinal correspondence values are ever needed.
