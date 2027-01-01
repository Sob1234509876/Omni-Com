# 物流系统 TODO

> 记录物流系统（logisticSystem / 触发 listener / 发布的 order / pipe）当前已完成的基础和还没做的部分。
> 状态截至 2027-01-01；相关代码改动尚未提交。

## 已完成（铺路）

- [x] 删除旧的常驻 instruction 子系统（API、引擎实现、管线阶段、服务端命令/持久化/端点/WS 帧、客户端类型、测试）。
- [x] 物品组数量改为可观察值：`OcEngineApiItemStack.getAmount()` 返回
      `OccObservableValue<@NonNull OcGggIntegerNumber>`，`setAmount` 移除；读取用 `.getAmount().get()`，
      写入用 `.getAmount().set(...)`。
- [x] 背包监听物品组：`OcEngineInventoryInstance` 监听 `items` 的增删改和每个栈的 `amount`，
      自动重算 `usedSpace`；`OcEngineInventoryAccess` 不再直接写 `usedSpace`。
- [x] 背包内容事件：`OcEngineApiInventoryInstance.getContentVersion()` 返回
      `OccObservableValue<@NonNull Long>`（long 计数器），`subscribeOnContentChange(Runnable)` 返回
      `OccSubscription`；每次真实内容变化（栈进入/离开/替换，或数量变化）版本 +1，派发前 `usedSpace` 已同步。
      listener 可在回调内关闭自己的订阅。
- [x] 新增 `OcEngineApiLogisticSystem` API（`oc.engine.api.logistic`，不继承任何接口）：
      `getCreationTime()`、`isEnabled()`、`getContentVersion()`、`createOrder()`。
- [x] 引擎预登记空的 logisticSystem 注册表（`OcEngineApiLogisticSystem.class`，String 键可观察
      `OcEngineApiRegistry`）；通过 `getRegistries().getByClass(...)` / `registryOf(...)` 访问。
- [x] pipe 从 chunk 移到 `OcEngineInventoryInstance.pipes`；流量再生和 `pipe:<id>` 渲染保留
      （尚未参与物流）。

## 还没做

### 1. 描述模型与实现类

- [ ] `OcEngineLogisticSystem` 具体实现类：字段、构造、`enabled`/`contentVersion` 的更新方式、可变性边界。
- [ ] 触发方式的数据模型：玩家触发 / 背包状态更新 / 定时触发——模式枚举或配置对象、定时周期、监听的背包/目标引用等。
- [ ] 订单描述数据：`createOrder()` 依据的配置（源/目标库存、物品、数量、过滤条件等）。
- [ ] 错误状态：除了 `enabled=false`，是否需要把失败原因/错误详情暴露给客户端。
- [ ] 明确 `createOrder()` 在“当前没有可发订单”时返回 `null` 还是空订单；若允许返回 `null`，把 API 改为 `@Nullable`。
- [ ] 注册表 key/身份：API 目前没有 name/id，而 registry 是 String 键；需确定用名称、`creationTime` 字符串，还是给 API 增加 id/name。

### 2. 注册表与生命周期

- [ ] 创建/更新/删除/启用/停用 logisticSystem 的引擎侧入口；REST/WS 线程应通过 tick handoff 改引擎状态，不能直接修改。
- [ ] 注册表遍历安全：tick 中遍历条目时若 listener/回调删条目，需使用快照或延迟删除（不能直接删正在遍历的 map）。
- [ ] 注册表变更事件：创建/删除/启停/版本/失败状态是否通过 WS 推送，客户端如何刷新。
- [ ] 归属与权限：条目属于哪个玩家、谁能改/删/启停；重名或重复创建如何处理。
- [ ] `contentVersion` 递增规则：描述修改、启停、失败、恢复等哪些操作递增；listener 如何用它判断自己已过期。
- [ ] 持久化：Mongo 文档 + 启动恢复；恢复时引用的库存/实体可能尚未加载的处理方式；与客户端重新下发的关系。

### 3. 触发与 listener

- [ ] listener 的创建/注册：创建、更新、删除 logisticSystem 时谁负责注册/注销；listener 身份要包含 system key、`contentVersion`、触发方式、被监听对象。
- [ ] listener 自清理规则落地：触发时检查 registry 中是否还有该 key、是否 `enabled`、触发方式是否仍匹配、version 是否过期；任一不满足就 `OccSubscription.close()` 并返回，不创建订单。
- [ ] 背包变化触发：订阅 `inventory.subscribeOnContentChange(...)` 或 `inventory.getContentVersion()`；维护订阅句柄；背包被删除/替换/目标变更时自清理。
- [ ] 玩家触发：通过什么命令/API 触发一次 `createOrder()`；对已禁用系统是否允许触发。
- [ ] 定时触发：在哪个 tick 阶段评估、周期与节流、是否同样依赖 listener 自清理。
- [ ] 更新时避免旧/新 listener 重复触发订单（用 version/generation 校验）。
- [ ] 惰性清理窗口：系统删除/更新后旧 listener 要等到下次事件才自删；长时间无事件的 listener 是否需要 registry/owner 兜底清理。
- [ ] 禁用后语义：listener 看到 `enabled=false` 是否立即自删；重新启用时如何重建 listener。
- [ ] 回调内不要直接删除正在被遍历的 registry 条目（标记待删，遍历后统一清，或遍历快照）。

### 4. 订单发布与失败

- [ ] `createOrder()` 的调用方与发布路径：谁调用、返回的 `OcEngineApiOrder` 下发给哪个队列/宿主；物流订单的宿主/目标尚未定义。
- [ ] 物流 order 的具体类型：复用现有订单，还是新增物流订单/任务；与 `OcEngineTransferTask`、`OcEngineLogisticSystem`（已有 transfer 执行系统）的关系。
- [ ] “order 失败”判定：订单 dropped / 超时 / 无法执行 / 目标不存在等如何映射为系统失败并禁用。
- [ ] 失败后的通知与客户端决定删除的流程；失败后已发布/在途订单是否取消。
- [ ] 订单失败时 `contentVersion` 是否变化、错误信息存在哪里。

### 5. 与 pipe 的关系

- [ ] pipe API 是否重写（输入侧、输出侧、连接关系、流量消耗；目前只有 `output`、maxFlow、flow，flow 只被再生、没有任何 transfer 消耗它）。
- [ ] 物流订单是否经过 pipe、消耗 pipe 流量、受 pipe 路由/容量约束；还是先做库存直连、pipe 后续再接。
- [ ] pipe 的放置/删除/持久化/协议/客户端渲染（目前只在引擎内存；服务端 Mongo、区块视图、命令和客户端均未接）。
- [ ] pipe 的恢复/卸载语义（现在挂在 inventory 上、没有独立持久化，区块恢复不会恢复 pipe）。
- [ ] 旧 pipe 测试和渲染路径回归（当前仅流量再生等少量测试）。

### 6. 服务端与客户端

- [ ] 服务端命令：创建/更新/删除/启用/停用/手动触发 logisticSystem；字段、校验、权限。
- [ ] 服务端持久化 DAO/文档、启动恢复、所有权 map。
- [ ] 读取接口（列表/详情）与 WS 更新帧（创建/删除/状态变化/错误）。
- [ ] 客户端 API 类型与请求函数（目前完全没有 logisticSystem 相关类型）。
- [ ] 客户端 UI：列表、创建/编辑、删除、启停、错误显示（旧 instruction 面板已随旧系统删除，`WorldPage` 目前无物流面板）。
- [ ] 客户端本地监听/缓存若存在，也要按 key + `contentVersion` 自清理。
- [ ] 旧 `ocServerApiCommand` 文档里残留的 instruction 字段无需迁移，但要确认没有读取路径受影响。

### 7. 测试与文档

- [ ] 引擎：注册表注册/删除/更新、内容版本、listener 自清理、三种触发方式、订单失败→禁用、定时节流、重新启用。
- [ ] 服务端：命令校验/权限/持久化/恢复/WS 帧。
- [ ] 客户端：类型/请求/UI（若有）。
- [ ] 端到端：真实存档/重启后恢复；引用的库存未加载时的行为。
- [ ] CHANGELOG 与本文件的持续更新。

## 待定决策（需要先定再写）

1. logisticSystem 在注册表里的 key 与对外标识用什么：name / `creationTime` / 新 id？
2. `createOrder()` 是否允许返回 `null`（当前 API 标 `@NonNull`）？
3. 触发方式配置放在 `OcEngineApiLogisticSystem` API 上，还是实现类/服务端文档里？
4. “order 失败”的判定源（order queue dropped？timeout？执行系统返回？）以及是否保留错误详情。
5. 禁用/重新启用时 listener 的创建与自删除规则。
6. `contentVersion` 何时递增、是否持久化、重启后是否重置。
7. 物流订单复用现有订单类型还是新增订单/新任务类型；它和现有的 transfer 执行系统如何配合。
8. pipe 是本阶段接入，还是先库存直连、pipe 下一阶段做。
9. 多玩家/权限：系统归属、可见性、能否操作他人的系统。
10. REST/WS 线程的创建、删除、启停如何通过引擎 handoff 进入 tick。
11. **命名冲突**：引擎已有 `OcEngineLogisticSystem`（执行 `OcEngineTransferTask` 的旧物流系统）；新的 logisticSystem 实现类需要另起名字，或先重命名旧类，避免语义混淆。

## 相关文件（当前）

- API：`projects/oc/oc-engine-api/src/main/java/io/github/sob1234509876/oc/engine/api/logistic/OcEngineApiLogisticSystem.java`
- 背包 API/实现/事件：
  - `projects/oc/oc-engine-api/src/main/java/io/github/sob1234509876/oc/engine/api/gt/misc/OcEngineApiInventoryInstance.java`
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/gt/OcEngineInventoryInstance.java`
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/OcEngineInventoryAccess.java`
- 物品组：
  - `projects/oc/oc-engine-api/src/main/java/io/github/sob1234509876/oc/engine/api/gt/misc/OcEngineApiItemStack.java`
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/gt/OcEngineItemStack.java`
- 注册表：`projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/OcEngine.java`（`registerContentRegistries` 里登记 `OcEngineApiLogisticSystem.class`）
- 旧的 transfer 执行系统（注意命名）：`projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/sim/OcEngineLogisticSystem.java`
- pipe：
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/gt/logistic/OcEnginePipe*.java`
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/gt/OcEngineInventoryInstance.java`（`pipes`）
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/sim/OcEngineRegenerationSystem.java`
  - `projects/oc/oc-engine/src/main/java/io/github/sob1234509876/oc/engine/sim/OcEngineChunkAccess.java`（`pipesIn`）
- 服务端旧的 instruction 实现可参考 git 历史（命令/持久化/恢复/WS 帧的实现已删除）。
