# oc-googology

The Omni Com googology library: a pure Java 17, zero-dependency number library for
finite and transfinite quantities. Values are exact up to 4096 bits (`Natural`) and
become structural hyperoperation towers beyond that; on top of it sits an ordinal
stack (Bashicu matrix system, the ordinal ladder above BMS, the cardinal register and
a function-generated inaccessible hierarchy). It is a JPMS module
(`oc.projects.oc.googology`); the only external consumer is
`projects/oc/oc-engine-api`, which uses exactly one type: the `OcGggIntegerNumber`
interface.

Version `2.0a`; group `io.github.sob1234509876.oc`.

## Package map

```
io.github.sob1234509876.oc.googology
├── (root)            core number types
│   ├── Natural                (2439 ln) the value type: EXACT (BigInteger) →
│   │                          TOWER (base{level}height) → BEYOND; volatile
│   │                          comparison caches; factories of/power/tetration/
│   │                          arrow/tower/parse; arithmetic, log/superLog/
│   │                          hyperInverse/root (Optional), budgeted comparison
│   ├── NaturalNumber          (252 ln) the value contract interface — the whole
│   │                          external API surface of this library
│   ├── Ordinal                (167 ln) comparable ordinal abstraction
│   ├── OrdinalNotation        (103 ln) custom-notation seam
│   ├── NaturalFormat          (124 ln) decimal/scientific/arrow/ascii/latex render
│   ├── ComparisonResult       (123 ln) LESS/EQUAL/GREATER + PROBABLE_* + UNKNOWN
│   ├── HyperOperation         (107 ln) the 9-level hyperoperation enum
│   └── TransfiniteHyperoperation (141 ln) base{λ}height evaluation
├── abstractordinal   the ladder above BMS
│   ├── AbstractOrdinal        (290 ln) the 5 community stages (SHO…MHO) + declared
│   │                          unknown pairs (record UnknownPair)
│   ├── LadderSegment          (86 ln)  the 4 segments + named layer enum
│   ├── LadderPlaceholder      (207 ln) the 7 named nodes (PSI…PSI_I_I)
│   ├── LadderArgument         (510 ln) ladder arguments (BMS/NRBMS/Boundary)
│   ├── LadderOrdinal          (1059 ln) ladder values, 7 kinds: BMS, FUNCTION,
│   │                          FIXPOINT, NRBMS, TNRBMS, OMEGA_ALPHA, PLACEHOLDER
│   ├── OmegaSubscript         (201 ln) ω_α subscript wrapper
│   └── LadderComparison       (88 ln, record) one cross-segment comparison
├── bms               Bashicu matrix system
│   ├── BmsMatrix              (370 ln) immutable matrix + the one Builder
│   ├── BmsOrdinal             (604 ln) matrix as Ordinal (expansion, fundamental
│   │                          sequences; delegates to BmsOrder/BmsAnalysis)
│   ├── NonRecursiveBms        (319 ln) the NRBMS variant
│   ├── NonRecursiveExpansion  (63 ln, record) fixed part + infinite column
│   ├── BmsAnalysis            (215 ln, package-private) shared bad-root analysis
│   ├── BmsOrder               (46 ln, package-private) shared lexicographic order
│   ├── BmsOrdinalNotation     (290 ln) default OrdinalNotation (ceiling ε₀)
│   ├── BmsLargeFinite         (173 ln) finite ordinals beyond int
│   └── BmsEpsilonZero         (160 ln) the ε₀ ceiling value
├── cardinalregister  stage four: named large-cardinal rungs
│   ├── CardinalRung           (512 ln) 19 constants (Inaccessible → Icarus,
│   │                          Reinhardt, Berkeley…), verified definitions that
│   │                          link into documents/Human/
│   └── RelativePath           (166 ln) document references resolved against the
│                              repository root (volatile static cache)
├── inaccessible      stage five: function-generated hierarchy
│   ├── InaccessibleCardinal   (579 ln) 4 forms (UNARY/VEBLEN/COEFFICIENT/LIMIT),
│   │                          self-nesting, 8 coefficient overloads
│   └── IndexLevel             (378 ln) index-term algebra (ordinal/tuple/entry/limit)
└── calc              the debugging REPL — deliberately NOT exported in module-info
    ├── Calc                   (81 ln) CLI entry: args → one-shot, else REPL/pipe
    └── CalcEngine             (671 ln) pure command engine (arithmetic, cmp/log/
                               slog/root/hyperinv/hyp/rank/ord/ordcmp/ordseq/
                               ordexp/format); never throws
```

Dependency direction: `root → bms`, `abstractordinal → bms`, `inaccessible → bms`,
`cardinalregister → abstractordinal + inaccessible`, `calc → root + bms`. The engine
integration seam is `OcGggIntegerNumber` only.

## Tests

JUnit 5 (`src/test/java`), one test class per domain, ported from the former
`selfcheck` source set; section titles stay Chinese in `@DisplayName`/comments. Run
with `gradlew :projects:oc:oc-googology:test`. The tools that are not tests remain
`main`-based Gradle tasks:

- `calc` — the REPL (`Calc`, main sources, also accepts piped scripts)
- `workbench` — micro-benchmark harness (`Workbench`, test sources)
- `randomaudit` — seeded random operation audit (`RandomAudit`, test sources)

## House style

- Immutable value types, `final` fields, private constructors, `of(...)` factories.
- Bare-noun accessors (`matrix()`, `rank()`) — published API, never `getXxx()`.
- Records for inert data; hand-written `Kind`-first `equals` where dispatch demands it.
- Budgeted honesty: comparisons may return `UNKNOWN`, inverses return `Optional`.
- Lombok is available; per `CODE STYLE.md` §6 it may only replace plain
  field-equality `equals`/`hashCode` and validation-free constructors, and must use
  `@Accessors(fluent = true)` if it touches accessors.

## Known sharp edges (candidates for the next cleanup pass)

1. `Natural` is 2439 lines; the comparison-certificate (~700 ln) and hyperoperation
   inverse (~900 ln) halves are extractable package-private strategy classes.
2. `RelativePath` resolves the repository root by walking up to
   `documents/Human/Ordinals.md` from the working directory — a runtime coupling to
   the checkout layout.
3. Factory naming drifts in the `inaccessible` package (`inaccessible()/veblen()/
   coefficient()` vs the `of(...)` convention elsewhere).
4. `BmsLargeFinite`/`BmsEpsilonZero` are degenerate `OcGggOrdinal` implementations living
   in `bms` while being notation-ceiling values, not matrices.
5. `BmsOrdinalNotation` and `CalcEngine` each keep their own ω matrix literal.
6. The 8 `coefficient(...)` overloads on `InaccessibleCardinal` are easy to confuse.
