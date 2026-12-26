> English: [Layered Labels System.md](Layered%20Labels%20System.md)

# ZFC 拓展：分层标签系统（Layered Labels System）

## 0. 语言与符号约定

- 底层语言仍为 ZFC 语言，所有对象都是集合；类只是公式/谓词缩写，不是对象。
- 新增一个类谓词：
  $x\in\mathsf{Set}_{\alpha},$
  读作“x 属于 $\mathsf{Set}_{\alpha}$”或“x 是 $\alpha$-层集合”。
- 同时记
  $S_{\alpha}=\{x:x\in\mathsf{Set}_{\alpha}\}.$
  即 $S_{\alpha}$ 是全体属于 $\mathsf{Set}_{\alpha}$ 的对象构成的类。于是

  $$
  x\in S_{\alpha}
  \quad\Longleftrightarrow\quad
  x\in\mathsf{Set}_{\alpha}.
  $$

- 序数采用经典定义：传递且被 $\in$ 良序的集合。全体序数类记 $\mathbf{Ord}$。
- 小写 x,y,z,f 表示集合；希腊字母 $\alpha$,$\beta$,$\gamma$ 表示序数；大写 S,$\mathbf{Ord}$,F,$\Phi$,$\operatorname{Infinite}$,$\operatorname{Sel}$ 表示类、性质、公式或类函数。

---

## 1. 定义

1. 分层标签

  $$
  x\in\mathsf{Set}_{\alpha}
  \quad\Longleftrightarrow\quad
  x\text{ 属于 }\mathsf{Set}_{\alpha},
  $$

  等价地，

  $$
  x\in S_{\alpha}
  \quad\Longleftrightarrow\quad
  x\in\mathsf{Set}_{\alpha}.
  $$

  其中 $\mathsf{Set}_{\alpha}$ 是谓词写法，$S_{\alpha}$ 是类写法。
2. rank

  $$
  \operatorname{rank}(x)
  =
  \min\{\beta\in\mathbf{Ord}:x\in\mathsf{Set}_{\beta}\}.
  $$

  也可写成

  $$
  \operatorname{rank}(x)
  =
  \min\{\beta\in\mathbf{Ord}:x\in S_{\beta}\}.
  $$

  由公理 1、2 保证每个集合至少有一个标签，且标签向上封闭，因此最小标签存在。
  3. 序数层函数

  定义

  $$
  \boxed{
  \operatorname{Ord}_{\alpha}
  =
  \bigcup\bigl(S_{\alpha}\cap\mathbf{Ord}\bigr)
  }
  $$

  即 $\operatorname{Ord}_{\alpha}$ 是 $S_{\alpha}$ 中所有序数的上确界。等价地，

  $$
  \operatorname{Ord}_{\alpha}
  =
  \bigcup\bigl(\mathsf{Set}_{\alpha}\cap\mathbf{Ord}\bigr).
  $$

  由公理 13 保证 $S_{\alpha}\cap\mathbf{Ord}$ 是集合，从而 $\operatorname{Ord}_{\alpha}$ 是序数，并且

  $\operatorname{Ord}_{\alpha}\in\mathsf{Set}_{\alpha+1}.$

1. Pseudo Absolute Infinite（伪绝对无穷）

  在保证公理一致的情况下，$\operatorname{Ord}_{0}$ 所能取到的最大值称为第一个伪绝对无穷（Pseudo Absolute Infinite）；第二个伪绝对无穷为 $\operatorname{Ord}_{1}$。一般地，伪绝对无穷按序数编号，对每个序数 $\alpha$，编号为 $\alpha$ 的伪绝对无穷为

  $$
  \boxed{
  \text{编号为 }\alpha\text{ 的伪绝对无穷}
  =
  \operatorname{Ord}_{\alpha}
  }
  $$

  即第一个为 $\operatorname{Ord}_{0}$，第二个为 $\operatorname{Ord}_{1}$，依此类推。

---

## 2. 公理

### 公理 1（分层覆盖公理）

每个集合都属于某个 $S_{\alpha}$：

$\forall x\ \exists \alpha\in\mathbf{Ord}\ (x\in S_{\alpha}).$

### 公理 2（标签向上封闭公理）

若 $x\in S_{\alpha}$，且 $\beta>\alpha$，则 $x\in S_{\beta}$：

$$
\forall \alpha\forall \beta\forall x
\bigl(
(\alpha<\beta\land x\in S_{\alpha})
\to x\in S_{\beta}
\bigr).
$$

### 公理 3（外延公理）

$$
\forall x\forall y
\bigl(
\forall z(z\in x\leftrightarrow z\in y)
\to x=y
\bigr).
$$

### 公理 4（分层标签配对公理）

对任意集合 x,y，存在 $z\in S_{0}$ 且 $z=\{x,y\}$：

$$
\forall x\forall y\ \exists z
\bigl(
z\in S_{0}\land z=\{x,y\}
\bigr).
$$

### 公理 5（分离公理模式）

对每个公式 $\Phi(z,\vec p)$：

$$
\forall x\ \exists y
\bigl(
\forall z
(z\in y\leftrightarrow z\in x\land \Phi(z,\vec p))
\bigr).
$$

不指定 y 的层；其层由公理 1 给出。

### 公理 6（分层标签并集公理）

对任意序数 $\alpha$ 和集合 x，若 $x\in S_{\alpha}$，则存在 $y\in S_{\beta}$ 为 x 的并集，其中

$$
\beta
=
\sup\bigl(
\{\alpha\}\cup\{\operatorname{rank}(z):z\in x\}
\bigr).
$$

形式化地：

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

其中

$\bigcup x=\{z:\exists w\in x(z\in w)\}.$

### 公理 7（分层标签幂集公理）

若 $x\in S_{\alpha}$，则其幂集也在 $S_{\alpha}$：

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

### 公理 8（分层标签无穷公理）

存在一个无限集在 $S_{0}$：

$$
\exists x
\bigl(
x\in S_{0}\land \operatorname{Infinite}(x)
\bigr),
$$

其中 $\operatorname{Infinite}(x)$ 表示“x 是无限集”。

### 公理 9（分层标签替换公理模式）

对每个公式定义的类函数 F：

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

即：若定义域 $x\in S_{\alpha}$，则像集也在 $ S_{\alpha}$。

### 公理 10（正则公理）

$$
\forall x
\bigl(
x\ne\varnothing
\to
\exists y\in x(y\cap x=\varnothing)
\bigr).
$$

### 公理 11（分层标签选择公理）

对任意序数 $\alpha$，若非空族 $x\in S_{\alpha}$ 且 x 的每个元素非空，则存在 x 的选择函数 $f\in S_{\alpha}$：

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

其中 $\operatorname{Sel}(f,x)$ 表示：

$f\text{ 是定义域为 }x\text{ 的函数，且 }\forall y\in x\ (f(y)\in y).$

### 公理 12（分层标记空集公理）

$\varnothing\in S_{0}.$

### 公理 13（分层标记序数公理）

对每个序数 $\alpha$，存在 $y\in S_{\alpha+1}$ 且 $y=\operatorname{Ord}_{\alpha}$：

$$
\forall \alpha\in\mathbf{Ord}\ \exists y
\left(
y\in S_{\alpha+1}
\land
y=\operatorname{Ord}_{\alpha}
\right),
$$

其中

$$
\operatorname{Ord}_{\alpha}
=
\bigcup\bigl(S_{\alpha}\cap\mathbf{Ord}\bigr).
$$

该公理同时保证 $S_{\alpha}\cap\mathbf{Ord}$ 是集合，从而 $\operatorname{Ord}_{\alpha}$ 是序数。
