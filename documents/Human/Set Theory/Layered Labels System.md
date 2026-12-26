# ZFC Extension: Layered Labels System

## 0. Language and Notational Conventions

- The underlying language is still the language of ZFC, and all objects are sets; classes are only abbreviations for formulas/predicates, not objects.
- A new class predicate is added:
  $x\in\mathsf{Set}_{\alpha},$
  read as "x belongs to $\mathsf{Set}_{\alpha}$" or "x is an $\alpha$-level set".
- We also write
  $S_{\alpha}=\{x:x\in\mathsf{Set}_{\alpha}\}.$
  That is, $S_{\alpha}$ is the class of all objects that belong to $\mathsf{Set}_{\alpha}$. Hence

  $$
  x\in S_{\alpha}
  \quad\Longleftrightarrow\quad
  x\in\mathsf{Set}_{\alpha}.
  $$

- Ordinals use the classical definition: sets that are transitive and well-ordered by $\in$. The class of all ordinals is denoted $\mathbf{Ord}$.
- Lowercase x,y,z,f denote sets; the Greek letters $\alpha$,$\beta$,$\gamma$ denote ordinals; uppercase S,$\mathbf{Ord}$,F,$\Phi$,$\operatorname{Infinite}$,$\operatorname{Sel}$ denote classes, properties, formulas or class functions.

---

## 1. Definitions

1. Layered label

  $$
  x\in\mathsf{Set}_{\alpha}
  \quad\Longleftrightarrow\quad
  x\text{ belongs to }\mathsf{Set}_{\alpha},
  $$

  Equivalently,

  $$
  x\in S_{\alpha}
  \quad\Longleftrightarrow\quad
  x\in\mathsf{Set}_{\alpha}.
  $$

  Here $\mathsf{Set}_{\alpha}$ is the predicate notation and $S_{\alpha}$ is the class notation.
2. rank

  $$
  \operatorname{rank}(x)
  =
  \min\{\beta\in\mathbf{Ord}:x\in\mathsf{Set}_{\beta}\}.
  $$

  It can also be written as

  $$
  \operatorname{rank}(x)
  =
  \min\{\beta\in\mathbf{Ord}:x\in S_{\beta}\}.
  $$

  Axioms 1 and 2 guarantee that every set has at least one label and that labels are upward closed, so the least label exists.
  3. Ordinal-level function

  Define

  $$
  \boxed{
  \operatorname{Ord}_{\alpha}
  =
  \bigcup\bigl(S_{\alpha}\cap\mathbf{Ord}\bigr)
  }
  $$

  That is, $\operatorname{Ord}_{\alpha}$ is the supremum of all ordinals in $S_{\alpha}$. Equivalently,

  $$
  \operatorname{Ord}_{\alpha}
  =
  \bigcup\bigl(\mathsf{Set}_{\alpha}\cap\mathbf{Ord}\bigr).
  $$

  Axiom 13 guarantees that $S_{\alpha}\cap\mathbf{Ord}$ is a set, so $\operatorname{Ord}_{\alpha}$ is an ordinal, and

  $\operatorname{Ord}_{\alpha}\in\mathsf{Set}_{\alpha+1}.$

1. Pseudo Absolute Infinite

  The maximum value $\operatorname{Ord}_{0}$ can take while the axioms stay consistent is called the first Pseudo Absolute Infinite; the second Pseudo Absolute Infinite is $\operatorname{Ord}_{1}$. In general the Pseudo Absolute Infinites are indexed by ordinals: for every ordinal $\alpha$, the Pseudo Absolute Infinite with index $\alpha$ is

  $$
  \boxed{
  \text{The Pseudo Absolute Infinite with index }\alpha
  =
  \operatorname{Ord}_{\alpha}
  }
  $$

  That is, the first one is $\operatorname{Ord}_{0}$, the second one is $\operatorname{Ord}_{1}$, and so on.

---

## 2. Axioms

### Axiom 1 (Layered Coverage Axiom)

Every set belongs to some $S_{\alpha}$:

$\forall x\ \exists \alpha\in\mathbf{Ord}\ (x\in S_{\alpha}).$

### Axiom 2 (Upward Closure of Labels Axiom)

If $x\in S_{\alpha}$ and $\beta>\alpha$, then $x\in S_{\beta}$:

$$
\forall \alpha\forall \beta\forall x
\bigl(
(\alpha<\beta\land x\in S_{\alpha})
\to x\in S_{\beta}
\bigr).
$$

### Axiom 3 (Axiom of Extensionality)

$$
\forall x\forall y
\bigl(
\forall z(z\in x\leftrightarrow z\in y)
\to x=y
\bigr).
$$

### Axiom 4 (Layered-Label Pairing Axiom)

For any sets x,y, there exists $z\in S_{0}$ with $z=\{x,y\}$:

$$
\forall x\forall y\ \exists z
\bigl(
z\in S_{0}\land z=\{x,y\}
\bigr).
$$

### Axiom 5 (Axiom Schema of Separation)

For every formula $\Phi(z,\vec p)$:

$$
\forall x\ \exists y
\bigl(
\forall z
(z\in y\leftrightarrow z\in x\land \Phi(z,\vec p))
\bigr).
$$

The level of y is not specified; its level is given by Axiom 1.

### Axiom 6 (Layered-Label Union Axiom)

For any ordinal $\alpha$ and set x, if $x\in S_{\alpha}$, then there exists $y\in S_{\beta}$
that is the union of x, where

$$
\beta
=
\sup\bigl(
\{\alpha\}\cup\{\operatorname{rank}(z):z\in x\}
\bigr).
$$

Formally:

$$
\forall \alpha\forall x
\left(
x\in S_{\alpha}
\to
\exists y
\left(
y\in S_{\beta}\land y=\bigcup x
\right)
\right),
$$

where

$\bigcup x=\{z:\exists w\in x(z\in w)\}.$

### Axiom 7 (Layered-Label Power Set Axiom)

If $x\in S_{\alpha}$, then its power set is also in $S_{\alpha}$:

$$
\forall \alpha\forall x
\left(
x\in S_{\alpha}
\to
\exists y
\left(
y\in S_{\alpha}\land y=\mathcal P(x)
\right)
\right).
$$

### Axiom 8 (Layered-Label Infinity Axiom)

There exists an infinite set in $S_{0}$:

$$
\exists x
\bigl(
x\in S_{0}\land \operatorname{Infinite}(x)
\bigr),
$$

where $\operatorname{Infinite}(x)$ means "x is an infinite set".

### Axiom 9 (Axiom Schema of Layered-Label Replacement)

For every class function F defined by a formula:

$$
\forall \alpha\forall x
\left(
x\in S_{\alpha}
\to
\exists y
\left(
y\in S_{\alpha}\land
y=\{F(z):z\in x\}
\right)
\right).
$$

That is: if the domain $x\in S_{\alpha}$, then the image set is also in $ S_{\alpha}$.

### Axiom 10 (Axiom of Regularity)

$$
\forall x
\bigl(
x\ne\varnothing
\to
\exists y\in x(y\cap x=\varnothing)
\bigr).
$$

### Axiom 11 (Layered-Label Axiom of Choice)

For any ordinal $\alpha$, if $x\in S_{\alpha}$ is a nonempty family and every element of x is
nonempty, then there exists a choice function $f\in S_{\alpha}$ of x:

$$
\forall \alpha\forall x
\left(
x\in S_{\alpha}
\land x\ne\varnothing
\land \forall y\in x(y\ne\varnothing)
\to
\exists f
\bigl(
f\in S_{\alpha}\land \operatorname{Sel}(f,x)
\bigr)
\right),
$$

where $\operatorname{Sel}(f,x)$ means:

$f\text{ is a function with domain }x\text{, and }\forall y\in x\ (f(y)\in y).$

### Axiom 12 (Layered-Label Empty Set Axiom)

$\varnothing\in S_{0}.$

### Axiom 13 (Layered-Label Ordinal Axiom)

For every ordinal $\alpha$, there exists $y\in S_{\alpha+1}$ with $y=\operatorname{Ord}_{\alpha}$:

$$
\forall \alpha\in\mathbf{Ord}\ \exists y
\left(
y\in S_{\alpha+1}
\land
y=\operatorname{Ord}_{\alpha}
\right),
$$

where

$$
\operatorname{Ord}_{\alpha}
=
\bigcup\bigl(S_{\alpha}\cap\mathbf{Ord}\bigr).
$$

This axiom also guarantees that $S_{\alpha}\cap\mathbf{Ord}$ is a set, so
$\operatorname{Ord}_{\alpha}$ is an ordinal.
