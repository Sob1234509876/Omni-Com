# Tree（5 个 id：`tbm`、`tupms`、`btbm`、`btbm-weak`、`bbm`）

## 1 范围

1.1 本族规定把 `(v^高度)(v,...)` 形态的树形矩阵文本解析为 `Expr`，按 `term` 轮次执行后继复制列或极限高度递归，并显示为同形态树形矩阵文本的行为。

1.2 本族与 Bms 族、UPMS 族的关系：Bms 矩阵的条目为 `Int`；本族条目为 `Entry`，附加 `eHeight :: Expr`（`Tbm.hs:40`、`Btbm.hs:18-21`），该内嵌高度即极限支路递归展开的对象。`tbm` 与 BMS 系的后继/极限二分、父链、阈值、复制列一一对应；`tupms` 对应 UPMS 系，阈值判定改用带最小堆与延迟位置的 `tupmsAscensionThreshold`（`Tupms.hs:59`）；`btbm`、`btbm-weak`、`bbm` 在单层树之上再引入多层 Expr 导航，由 `nextLayer`、`skipLayers`、`tailLayer`、`tailCol`、`rootLayer`（`Btbm.hs:115-141`）定位根层与尾层，并各带一个特例判据（`isSpecial` / `bIsSpecial`）。

1.3 本族对应 `docs/diagrams/04-kernel-flow/` 的第一链，即矩阵系链（父链 → 阈值 → 复制列）；数据结构为嵌套树，不另立独立内核链。

1.4 本族不规定下列内容：命令行参数采集与工具类型分派（见《00-common.md》4.1、4.2）；Bms、UPMS 其他族的实现；`TextCaps` 之外的输入校验。

## 2 规范性引用文件

- `src/OmegaY/Notation/Types.hs`（第 61、64 行）：`expandNotation` 及其 `TextCaps` 分支。
- `src/OmegaY/Fam/Tree/Family.hs`（第 12、13、14、15、16 行）：本族五个 id 的装配。
- `src/OmegaY/Fam/Tree/Tbm.hs`（实现，第 40、48、53、132、142、184、193、209、265、271、277、293、297、308、322、324、329、439、449、454、456、457、458 行）。
- `src/OmegaY/Fam/Tree/Tupms.hs`（实现，第 27、36、59、144、192、223、236、243、254、268、269-270、272、274、275、276 行）。
- `src/OmegaY/Fam/Tree/Btbm.hs`（实现，第 18-21、37、115-141、121、145、164、179、196、248、252、263、279、323、325、330、389、397、400、412-414、419、462、473、490、499、581、599、611、613、615、617、618、620、621、623、624 行）。
- `src/OmegaY/Registry.hs`（`idOrder`）：本族 id 的登记次序。
- `docs/notation-flows/00-common.md`（4.2、4.6）：工具类型分派与注册构造器的接线规则。
- `docs/diagrams/04-kernel-flow/`：矩阵系链的图示。

## 3 术语和定义

3.1 族（family）
由同一实现内核与同一组注册参数产生的记号集合。本族五个 id 共用一套树形矩阵骨架。

3.2 树形矩阵条目 `Entry`
本族树结构中的条目单元，除值外携带 `eHeight :: Expr`，高度本身为一棵可递归展开的表达式树。

3.3 内嵌高度 `eHeight`
`Entry` 上挂载的表达式树字段；极限支路对该字段递归展开后接回末列尾部。

3.4 后继支路
末条目高度满足 `isOne` 时进入的复制列支路。

3.5 极限支路
末条目高度不满足 `isOne` 时进入的支路：取末条目高度经 FS 包装递归展开，再切段接回。

3.6 父项链
由 `parents` 沿父链求得的项链定位结果，用于后继支路定位根列与追加范围。

3.7 竖直序列
由 `columnVerticals` 取出的各列竖直序列，后继支路在其上做偏移与比较。

3.8 提升阈值
阈值函数为各列确定的提升上界；标准实现为 `ascensionThreshold`，UPMS 实现为 `tupmsAscensionThreshold`。

3.9 复制列
`copyColumn` 按 `w ∈ [1..index]` 向尾部追加列的动作。

3.10 多层 Expr 导航
`nextLayer`、`skipLayers`、`tailLayer`、`tailCol`、`rootLayer` 一组函数，在多层 Expr 树中定位根层与尾层。

3.11 特例判据
判定当前层是否进入特例展开的条件，标准实现为 `isSpecial`，分支实现为 `bIsSpecial`。

3.12 共用骨架
本族全部 id 共同执行的步骤序列，即 4.1 所列 4.1.1 至 4.1.6。

## 4 要求

### 4.1 共用骨架

4.1.1 入口解析：`pParse`（`Tbm.hs:439` / `Btbm.hs:599`）把 `(v^高度)(v,...)` 文本解析成 `Expr`；解析失败或有残留时应返回 `kParseError`。

4.1.2 FS 包装：`tbmFs`（`Tbm.hs:322`）、`tupmsFs`（`Tupms.hs:268`）、`fs`（`Btbm.hs:323`）先判 `isLimit`；非极限传 `index 0`、极限传 `index` 给本体展开。

4.1.3 本体二分（`expand` / `tuExpand` / `fsCoreWith`）：末列为空时应砍末列；否则查看末条目的高度 `isOne`：后继情形进入复制列支路，极限情形把高度递归展开后接回。

4.1.4 后继支路统一动作：`columnVerticals`（`Tbm.hs:132`）取竖直序列，`parents`（`Tbm.hs:142`）求父项链，`columnSub`（`Tbm.hs:193`）求偏移，阈值函数定各列提升上界，`copyColumn`（`Tbm.hs:265`）按 `w ∈ [1..index]` 复制列。

4.1.5 极限支路统一动作：取末条目高度，递归执行 FS 包装得 `newH`，`toVertical`（`Tbm.hs:184`）切成竖直段，替换末列尾部条目。

4.1.6 输出：`display`（`Tbm.hs:329` / `Btbm.hs:490`）把 `Expr` 拼回 `(v^...)(...)` 文本；五个 id 的后缀均为 `""`。

### 4.2 `tbm`（TBM 超限巴斯丘矩阵）

4.2.1 模块与工具类型：族为 Tree；模块 `src/OmegaY/Fam/Tree/Tbm.hs`（注册 `Family.hs:12`）；工具类型为文本型 `TextCaps`，后缀为 `""`。

4.2.2 入口函数：`Tbm.expandText`（`Tbm.hs:454`），由 `expandNotation` 的 `TextCaps` 分支调用。

4.2.3 输入与输出：输入为树形矩阵文本 `(v^高度)(v,...)`，并给定 `--term`；输出为同形态树形矩阵文本。

4.2.4 term 与 param 语义：`term` 即后继支路的复制层数 `index`（`copyColumn` 里 `w ∈ [1..index]`，`Tbm.hs:293`）；非极限表达式按 `index 0` 展开（`Tbm.hs:324`）；`param` 不参与。

4.2.5 实施步骤：

a）`pParse` 解析（`Tbm.hs:456`）；失败时返回 `kParseError`（`Tbm.hs:458`）。

b）`tbmFs e term`（`Tbm.hs:457` → `Tbm.hs:322`）：`isLimit e`（`Tbm.hs:271`）成立时走 `expand e term`，否则走 `expand e 0`。

c）`expand`（`Tbm.hs:308`）：空则原样返回；末列空则 `init`；末条目高度 `isOne`（`Tbm.hs:48`）成立时进入 `expandSuccessor`，否则进入 `expandLimit`。

d）`expandSuccessor`（`Tbm.hs:277`）：`columnVerticals` 取竖直序列、`parents` 求父项链定 `r`；`columnSub` 求偏移；`ascensionThreshold`（`Tbm.hs:209`）定阈值；`copyColumn` 按 `w ∈ [1..index]`、`i ∈ [r..n-1]` 追加列。

e）`expandLimit`（`Tbm.hs:297`）：`newH = tbmFs (eHeight 末条目) index`；`toVertical` 切段后替换末列尾部。

f）`display` 序列化（`Tbm.hs:329`）。

4.2.6 分叉：执行 4.1.1 至 4.1.6；阈值用标准 `ascensionThreshold`，无堆/延迟判定，无多层导航。

4.2.7 错误：解析失败时返回 `解析失败，请确认你没有使用全角括号，逗号`（`Tbm.hs:458`，文本定义 `Tbm.hs:53`）；其余仅见《00-common.md》4.2 所列三种工具类型分支（`TextCaps` 路径不做校验）。

### 4.3 `tupms`（TUPMS 超限 UPMS）

4.3.1 模块与工具类型：族为 Tree；模块 `src/OmegaY/Fam/Tree/Tupms.hs`（注册 `Family.hs:13`）；工具类型为文本型 `TextCaps`，后缀为 `""`。

4.3.2 入口函数：`Tupms.expandText`（`Tupms.hs:272`），由 `expandNotation` 的 `TextCaps` 分支调用。

4.3.3 输入与输出：输入为树形矩阵文本，并给定 `--term`；输出为同形态树形矩阵文本。

4.3.4 term 与 param 语义：`term` 即后继支路复制层数 `index`；与 `tbmFs` 不同，`tupmsFs` 不做 `isLimit` 分流，恒把 `index` 传给 `tuExpand`（`Tupms.hs:269-270`）；`param` 不参与。

4.3.5 实施步骤：

a）`parseExprText` 解析（`Tupms.hs:274`，定义 `Tbm.hs:449`）；失败时返回 `kParseError`（`Tupms.hs:276`）。

b）`tupmsFs e term`（`Tupms.hs:275` → `Tupms.hs:268`）：直接 `tuExpand e index`。

c）`tuExpand`（`Tupms.hs:254`）：末列空则 `init`；末条目高度 `isOne` 成立时进入 `tuExpandSuccessor`，否则进入 `tuExpandLimit`。

d）`tuExpandSuccessor`（`Tupms.hs:223`）：父链/竖直序列/偏移同 4.1.4；阈值改用 `tupmsAscensionThreshold`（`Tupms.hs:236` → `Tupms.hs:59`）：最小堆 `heapPop`（`Tupms.hs:36`）扫列，`decideUpgrade`（`Tupms.hs:144`）做 UPMS 提升判定，`compareLoop`（`Tupms.hs:192`）逐段比较 X/Y 变换列；再 `copyColumn` 按 `w ∈ [1..index]` 追加。

e）`tuExpandLimit`（`Tupms.hs:243`）：`newH = tupmsFs (eHeight 末条目) index`，`toVertical` 切段接回。

f）`display` 序列化（复用 `Tbm.display`，`Tupms.hs:27` 导入）。

4.3.6 分叉：共用骨架加独立阈值支路；`tupmsAscensionThreshold` 为本 id 独有实现（堆 + 延迟位置 + UPMS 比较），其余父链/复制/极限递归动作与 `tbm` 同构。

4.3.7 错误：解析失败时返回 `解析失败，请确认你没有使用全角括号，逗号`（`Tupms.hs:276`，文本经 `Tbm.kParseError`，`Tbm.hs:53`）；其余仅见《00-common.md》4.2 所列三种工具类型分支。

### 4.4 `btbm`（BTBM Bubby3 超限巴斯丘矩阵）

4.4.1 模块与工具类型：族为 Tree；模块 `src/OmegaY/Fam/Tree/Btbm.hs`（注册 `Family.hs:14`）；工具类型为文本型 `TextCaps`，后缀为 `""`。

4.4.2 入口函数：`Btbm.btbmExpandText`（`Btbm.hs:617`），由 `expandNotation` 的 `TextCaps` 分支调用；内部经 `runNotation`（`Btbm.hs:611`）调 `fs isSpecial expandSpecial`（`Btbm.hs:618`）。

4.4.3 输入与输出：输入为多层树形矩阵文本（解析时值 `-1`，显示时 `+1`，`Btbm.hs:581` / `Btbm.hs:499`），并给定 `--term`；输出为同形态文本。

4.4.4 term 与 param 语义：`term` 为特例支路 `expandSpecial` 的复制基数与标准支路 `buildTail` 的层数 `index`；非极限按 `index 0`（`Btbm.hs:325`）；`param` 不参与。

4.4.5 实施步骤：

a）`runNotation` 内 `pParse` 解析（`Btbm.hs:613`）；失败或有残留时返回 `kParseError`（`Btbm.hs:615`）。

b）`fs`（`Btbm.hs:323`）：`isLimit e`（`Btbm.hs:248`）成立时执行 `fsCoreWith isSpecial expandSpecial e index`，否则同函数以 `index 0` 调用。

c）`fsCoreWith`（`Btbm.hs:252`）：`eCols` 空则原样返回；`tailLayer e`（`Btbm.hs:121`）`< 0` 时砍末列；`isSpecial e tLayer`（`Btbm.hs:164`）成立时进入 `expandSpecial`（`Btbm.hs:179`），否则进入 `standardCase`（`Btbm.hs:263`）。

d）`standardCase`（`Btbm.hs:263`）：`tailCol` / `root` / `rootLayer` 定位根列与尾列，`rootAppendingStart`（`Btbm.hs:196`）定追加起点；`ascendReplace`（`Btbm.hs:145`）整体替换提升，`buildTail`（`Btbm.hs:279`）按 `j ∈ [1..index]` 拼尾列。

e）`expandSpecial`（`Btbm.hs:179`）：逐层递归特例，末层 `replicate index` 复制基条目。

f）`display` 序列化（`Btbm.hs:490`）。

4.4.6 分叉：共用骨架加多层导航与特例分支；判据 `isSpecial` 与替换 `expandSpecial` 为本 id 接入的版本，标准支路 `standardCase` 用 `ascendReplace`。

4.4.7 错误：解析失败时返回 `解析失败，请确认你没有使用全角括号，逗号`（`Btbm.hs:615`，文本定义 `Btbm.hs:37`）；其余仅见《00-common.md》4.2 所列三种工具类型分支。

### 4.5 `btbm-weak`（BTBM-weak 弱版 Bubby3 超限巴斯丘矩阵）

4.5.1 模块与工具类型：族为 Tree；模块 `src/OmegaY/Fam/Tree/Btbm.hs`（注册 `Family.hs:15`）；工具类型为文本型 `TextCaps`，后缀为 `""`。

4.5.2 入口函数：`Btbm.btbwExpandText`（`Btbm.hs:620`），由 `expandNotation` 的 `TextCaps` 分支调用；内部经 `runNotation`（`Btbm.hs:611`）调 `wFs`（`Btbm.hs:621`）。

4.5.3 输入与输出：输入为多层树形矩阵文本，并给定 `--term`；输出为同形态文本。

4.5.4 term 与 param 语义：`term` 为 `weakCase` 里 `buildTail` 的层数 `index` 与特例复制基数；`param` 不参与。

4.5.5 实施步骤：

a）`runNotation` 内 `pParse` 解析（`Btbm.hs:613`）；失败时返回 `kParseError`（`Btbm.hs:615`）。

b）`wFs`（`Btbm.hs:389`）：`eCols` 空则原样返回；`tailLayer < 0` 时砍末列；`isSpecial e tLayer` 成立时进入 `expandSpecial`（`Btbm.hs:397`），否则进入 `weakCase`（`Btbm.hs:400`）。

c）`weakCase`（`Btbm.hs:400`）：定位根/尾列后，先由尾列各条目高度 `toHeight` 收集 `criticalVert`（`Btbm.hs:412-414`）；`wAscendReplace`（`Btbm.hs:330`）按临界竖直序列逐块替换提升（超过临界的条目补 `criticalVert` 剩余段，`popLoop` 去重复值）；`buildTail`（`Btbm.hs:419`）按 `j ∈ [1..index]` 拼尾列。

d）特例支路同 `btbm` 的 `expandSpecial`（`Btbm.hs:179`）。

e）`display` 序列化（`Btbm.hs:490`）。

4.5.6 分叉：与 `btbm` 共用多层导航与特例判据；标准支路换成弱版 `weakCase` / `wAscendReplace`（带临界竖直序列与弹出去重），不走 `standardCase` / `ascendReplace`；且不经 `fs` 的 `isLimit` 分流，直接进 `wFs`。

4.5.7 错误：解析失败时返回 `解析失败，请确认你没有使用全角括号，逗号`（`Btbm.hs:615`，文本定义 `Btbm.hs:37`）；其余仅见《00-common.md》4.2 所列三种工具类型分支。

### 4.6 `bbm`（BBM 分支巴斯丘矩阵）

4.6.1 模块与工具类型：族为 Tree；模块 `src/OmegaY/Fam/Tree/Btbm.hs`（注册 `Family.hs:16`）；工具类型为文本型 `TextCaps`，后缀为 `""`。

4.6.2 入口函数：`Btbm.bbmExpandText`（`Btbm.hs:623`），由 `expandNotation` 的 `TextCaps` 分支调用；内部经 `runNotation`（`Btbm.hs:611`）调 `fs bIsSpecial bExpandSpecial`（`Btbm.hs:624`）。

4.6.3 输入与输出：输入为多层树形矩阵文本，并给定 `--term`；输出为同形态文本。

4.6.4 term 与 param 语义：`term` 为特例支路 `bExpandSpecial` 的复制基数与标准支路 `buildTail` 的层数 `index`；非极限按 `index 0`（`Btbm.hs:325`）；`param` 不参与。

4.6.5 实施步骤：

a）`runNotation` 内 `pParse` 解析（`Btbm.hs:613`）；失败时返回 `kParseError`（`Btbm.hs:615`）。

b）`fs`（`Btbm.hs:323`）：`isLimit e` 成立时执行 `fsCoreWith bIsSpecial bExpandSpecial e index`，否则以 `index 0` 调用。

c）`fsCoreWith`（`Btbm.hs:252`）：`tailLayer < 0` 时砍末列；`bIsSpecial e tLayer`（`Btbm.hs:462`）成立时进入 `bExpandSpecial`（`Btbm.hs:473`），否则进入 `standardCase`（`Btbm.hs:263`）。

d）`bIsSpecial` 判据（`Btbm.hs:462`）：跳到 `tLayer` 层后还有下一层，且下一层末列为空；`bExpandSpecial`（`Btbm.hs:473`）按 `tLayer > 0` 递归、末层 `replicate index` 复制基条目。

e）标准支路同 `btbm` 的 `standardCase`（`Btbm.hs:263`）：`ascendReplace` + `buildTail`。

f）`display` 序列化（`Btbm.hs:490`）。

4.6.6 分叉：与 `btbm` 共用 `fs` / `fsCoreWith` / `standardCase` 骨架；特例判据换成 `bIsSpecial`、特例展开换成 `bExpandSpecial`（判定目标为「下一层末列为空」，递归层数条件为 `tLayer > 0`）。

4.6.7 错误：解析失败时返回 `解析失败，请确认你没有使用全角括号，逗号`（`Btbm.hs:615`，文本定义 `Btbm.hs:37`）；其余仅见《00-common.md》4.2 所列三种工具类型分支。
