# 渲染后端解耦架构设计（待实现）

> 状态：设计稿，未动工。基于 2026-12-15 对代码库的只读调研。

## 目标

把「Flywheel 开关」和「渲染路径」两个维度彻底解耦，各自成为独立选项：

- `/flywheel backend` — **None / Flywheel** — 控制 **bake/数据源**：
  - **Flywheel** = Flywheel lib bake（`Models.block/partial`）+ Flywheel Visual 收集链
  - **None** = BER 截取 bake（`getRotatedModel` 的 `CreateBuffer`/SuperByteBuffer，Create 变换已烘进顶点）或 Create/Catnip 自 bake（`CachedBuffers` → vanilla BlockStateModel quad）
- `/flywheel rendering` — **OpenGL / Vulkan / Vanilla** — 控制 **draw 出口**：
  - **Vanilla** = vanilla batching（BER 的 DeferredBufferSource → renderpearl 固定管线）
  - **OpenGL / Vulkan** = 自建管线实例化绘制（桶 + 实例缓冲）

即：**backend 决定「网格从哪来」，rendering 决定「网格用什么画」**。两维正交，任一 bake 源都可配任一 draw 出口。

## 现状基线（调研结论）

当前代码里两个维度是**拧在一起**的，判断散落在多处：

| 现有机制 | 位置 | 语义 |
|---|---|---|
| `BackendManager.isBackendOn()` | Flywheel impl | `chooseBackend()` 只在资源 reload / LevelRenderer reload 时跑；26.3 的触发 lambda 失效 → 一直停在 `flywheel:off` |
| `FlywheelReloadBridge` | `compat/flywheel/` | Create 侧补丁：每 tick 代投 `EndClientResourceReloadEvent`，直到 `isBackendOn()==true` 或超时（60 tick）或非 GL 设备 |
| `SimpleBackendMixin` | mixin | `-Dcreate.flywheel.forceOff=true` 时把 instancing `isSupported()` 摁成 false → 强制落 `flywheel:off` |
| `VulkanProbe.isVulkanActive()` | `compat/vulkan/` | 判断 `backendName().contains("vulkan")` — **设备后端**，不是渲染路径选择 |
| `LevelRendererFlywheelMixin` | mixin | render HEAD 建context + `prepareFrame`；executeSolid RETURN 里先 `VulkanProbe.draw(pass)` 再 Flywheel dispatcher |
| `SafeBlockEntityRenderer.submit` | 基类 | `VulkanProbe.handles(be)` → BER 整体让位 |
| `StaticModelSuppressor.shouldSuppress()` | `foundation/render/` | flywheel:off 时让 chunk 静态模型让位给 BER 旋转件（shaft/cogwheel 的 `getRenderShape`） |
| 130 处 `VisualizationManager.supportsVisualization(...)` | 全代码库 | 各 renderer 用它决定「走 Visual 还是走 BER」 |

关键事实：

1. **Flywheel 只有 GL 后端**（jar 里只有 `backend/gl/*`、GLSL 编译管线），Vulkan 设备下 `isSupported()` 自动 false → `flywheel:off`。
2. **`supportsVisualization(level)` 的实现链**：`BackendManager.isBackendOn()` && level 是 client && (VisualizationLevel 或 == Minecraft.level) && manager 存在 → 所以 backend=off 时全部 130 处自动回落 BER。
3. **`VulkanProbe` 现在的激活条件**是「设备是 Vulkan」而非用户选择，和 Flywheel 维度没有显式互斥逻辑（实际上 Vulkan 设备下 Flywheel 必然 off，是隐式互斥）。
4. `VulkanProbe.prepareFrame/draw` 由 `LevelRendererFlywheelMixin` 挂进 FrameGraph，**不依赖** Flywheel manager 是否激活（ Flywheel manager 为 null 时 context 照样建、Vulkan 照样画）。

## 原型矩阵（用户定义）

**关键定位修正：现状 VulkanProbe = Flywheel+Vulkan**（FlywheelBake → VulkanDraw），不是 none 行 — 它的 bake 用的是 Flywheel lib 的 `Models.block/partial`。None 行的 bake 源换成 BER 截取 / Create 自 bake，draw 层不变。

| backend \ rendering | Vanilla batching | OpenGL | Vulkan |
|---|---|---|---|
| **None**<br>(BER bake / Create bake) | ✅ none+vanilla batching | ✅/❓ none+opengl batching **or undefined** | ✅/❓ none+vulkan batching **or undefined**<br>(BERBake/CreateBake → VulkanDraw) |
| **Flywheel**<br>(Flywheel lib bake) | ❓ flywheel+vanilla **undefined** | （现状：GL 下 Flywheel instancing） | ✅ **flywheel+vulkan instancing** = 现状 VulkanProbe<br>+ **flywheel+vulkan bake+draw** |

用户备注：
- none 行的两种 batching「也许可以直接从 Create 取用数据，但没大意义」。
- 三个 Undefined 里有两个**不能简单等同于 batching** — 需要按下面各节的设计意图实现。

### bake 源对照（backend 维度的实质）

| | Flywheel | None |
|---|---|---|
| **blockstate 模型**（齿轮/轴） | `Models.block(state)` | `CachedBuffers.block(...)` 或直接读 vanilla `BlockStateModel` |
| **partial 模型**（泵 cog/钻头/半轴） | `Models.partial(partial[, facing])` | BER 的 `CreateBuffers.partialFacing`（SuperByteBuffer，变换已应用）— 可截取其输出或复用其变换逻辑 |
| **网格读取** | `Mesh.write(MutableVertexList)` → CpuVertexList | SuperByteBuffer 内部数组直接读，或拦截 BER 提交的顶点 |
| **收集链** | Flywheel Visual storage（instancer 每 BE 常驻） | 自扫 `LevelRenderState.blockEntityRenderStates`（现状 VulkanProbe 的收集已与 Visual 无关，可直接沿用） |

## 各格子的设计语义

### ✅ none + vanilla batching（明确支持）

- Flywheel off（`supportsVisualization` 全 false）→ 所有 Visual 失效，130 处回落 BER。
- 旋转几何由 BER 画（`DeferredBufferSource`/`CreateBuffer` → vanilla 批绘制）。
- chunk 静态旋转模型由 `StaticModelSuppressor` 逻辑让位（`getRenderShape` → INVISIBLE）。
- **这就是 1.21.1 时代 Flywheel:off 的原生形态，零新代码。**

### ✅/❓ none + opengl batching or undefined

意图：**设备是 OpenGL、Flywheel off，但旋转几何不走 BER 逐个画，而走一条「批量收集 → 一次提交」的合并路径**。

- 「不能简单等同于 batching」的点：BER 的 `DeferredBufferSource` 本来就是批的（CompileBuffer 合并同 RenderType），真正的差异在于**旋转几何目前是每 BE 一个 SuperByteBuffer 变换后单独提交**；这条路径要做的是把全线旋转件收进一个实例化/合并缓冲（类似 VulkanProbe 的桶），但用 GL 画。
- 数据来源可以直接读 Create 现成的（`KineticBlockEntityRenderer.getAngleForBe` 公式、`AllPartialModels`），所以「从 Create 取用数据」可行但意义不大 —— 因为 Flywheel 在 GL 下本来就能干这件事（instancing），这条路的存在价值只有「Flywheel 出问题时的人工回退」。
- **实现建议**：`VulkanProbe` 的桶架构在 GL 上复刻一份（顶点缓冲 + GL shader + 实例属性），共享 bake 层；标记为低优先级/可选。
- 若判定不值得做：标 `undefined` = 禁止该组合（选择时提示「OpenGL 设备请用 Flywheel」）。

### ✅/❓ none + vulkan batching or undefined

意图：**Flywheel backend=None（bake 源 = BER 截取 / Create 自 bake）+ rendering=Vulkan（draw 出口 = VulkanProbe 管线）**。即 **BERBake/CreateBake → VulkanDraw**。

- 与 flywheel+vulkan 的**唯一区别在 bake 源**：draw 层（桶、实例缓冲、管线、收集链）完全共享，零改动。这正是解耦的价值 — draw 出口对 bake 源透明。
- bake 源怎么换：
  - **CreateBake**：Catnip `CachedBuffers.block(state)` / vanilla `BlockStateModel` 出 quad → 与 Flywheel 的 `Mesh.write()` 接口对齐一层适配（读 position/normal/uv → CpuVertexList）。依赖最少，但 partial 模型（泵 cog、钻头、半轴）要走 `CreateBuffers.partialFacing` 的变换逻辑自己烘。
  - **BERBake**：截取 `getRotatedModel` 返回的 `CreateBuffer`（SuperByteBuffer）— 变换已烘焙好、与 BER 视觉结果**保证一致**（含 `getRotationOffsetForPosition` 等修正），代价是要给 SuperByteBuffer 的内部数组开一个只读出口。
- 「不能简单等同于 batching」的点：它不是把 BER 输出合并批绘，而是**完整替代** BER 的旋转几何输出（bake → instance → draw），BER 其余静态部件照常。
- **实现建议**：draw 层已存在；工作量在 bake 适配层（一个 `MeshSource` 接口 + 两个实现：`FlywheelMeshSource` / `BerMeshSource`）。优先级低于把 flywheel+vulkan 跑稳 — none+vulkan 的现实意义是「Flywheel lib 在某平台出问题时仍能用 Vulkan 加速」。

### ❓ flywheel + vanilla undefined

意图：**Flywheel backend on，但 rendering=Vanilla** — 语义最难定。两种候选：

1. **Flywheel 只管 Visual 系统（数据层），旋转几何渲染让 vanilla BER 画** → 相当于「Flywheel 收集数据但不用它的引擎」 — 现有架构做不到：`Engine.render()` 是 Flywheel 绘制的唯一入口，没有「只更新不画」的开关。要支持就得 fork Flywheel 的 RenderDispatcher。
2. **互斥项**：Flywheel on 时 rendering 选项锁定为 OpenGL/Vulkan，不允许 Vanilla。
- **实现建议**：做成互斥项（选项里禁用或运行时强制改写），文档说明原因。这比 hack Flywheel 内部便宜得多。

> 注：Fl 行只有 OpenGL / Vulkan 两格可用；None 行 + vanilla batching 与 Fl+Vulkan 全线均为「Bake+Draw」收集模式（静态桶 + 每帧实例缓冲），不合适的构件走 BER，详见「未决问题 → 已裁决」第 3 条。

### ✅ flywheel + vulkan instancing / bake+draw（明确支持，现状）

- **这就是现状的 VulkanProbe**：bake 用 Flywheel lib（`Models.block/partial`），draw 用自建 renderpearl 管线 — FlywheelBake → VulkanDraw。
- 「backend=Flywheel」在这里的准确含义：**bake 层用 Flywheel lib**（不是 Flywheel 的 Visual/Engine 系统 — Vulkan 设备下 Flywheel 引擎必然 off）。解耦后 backend=Flywheel + rendering=Vulkan 的完整形态是：
  - **instancing** = 逐 BE 实例（当前 VulkanProbe 多桶形态，实例=旋转角+位置+光照）
  - **bake+draw** = 静态烘焙 + 每帧只更新实例缓冲（当前已这样做了；与 instancing 的区别只在收集链是否走 Flywheel Visual storage）
- 现状矛盾点：`supportsVisualization=false`（因为 Flywheel 引擎 off）导致 130 处回落 BER，BER 又被 `SafeBlockEntityRenderer` 的 `handles()` 让位 —— 两层让位逻辑**叠加**，是隐式巧合而非设计。解耦后应统一为：rendering=Vulkan → 旋转件 Vulkan 画；rendering≠Vulkan → 旋转件 BER/Flywheel 画，只此一个判断点。

## 解耦后的判断点（目标架构）

```
渲染入口（SafeBlockEntityRenderer.submit / LevelRendererFlywheelMixin）
    │
    ├─ backend = None（bake 源 = BER 截取 / Create 自 bake）
    │     └─ 所有 Visual 失效（现状行为，130 处 supportsVisualization 自动 false）
    │         rendering 决定 draw 出口：
    │           ├─ Vanilla  → BER 批绘（原生 batching）
    │           ├─ OpenGL   → GL 桶 + 实例化（可选实现，或 undefined 禁用）
    │           └─ Vulkan   → VulkanProbe draw 层 + BERBake/CreateBake（MeshSource 适配层）
    │
    └─ backend = Flywheel（bake 源 = Flywheel lib Models.block/partial）
          └─ rendering 决定 draw 出口：
                ├─ OpenGL  → Flywheel GL 引擎（现状，1.21.1 行为）
                ├─ Vulkan  → VulkanProbe draw 层（instancing / bake+draw 两种子模式）= 现状
                └─ Vanilla → undefined（禁用；Flywheel 无「只更新不画」模式）
```

draw 层（`VulkanProbe` 的桶/实例/管线）对 bake 源透明：backend 只决定 `MeshBucket` 由哪个 `MeshSource` 填充，rendering 只决定桶里的数据最后用 GL 还是 Vulkan 提交。

落地要点：

1. **配置**：两条独立配置（游戏内 `/flywheel backend|rendering` 或 Create 自家 config），持久化到 `create-client.toml`。
2. **激活条件重写**：
   - `VulkanProbe.isVulkanActive()` 改名/改义为 `rendering == VULKAN`（读配置），不再偷看设备 backendName（设备检查只留作启动警告：「rendering=Vulkan 但设备是 GL → 回退 Vanilla 并警告」）。
   - `SimpleBackendMixin` 的 forceOff 或 `FlywheelReloadBridge` 的重试逻辑挂到 backend 配置上。
3. **让位逻辑收敛**：现在有三处独立让位（`supportsVisualization` 130 处、`SafeBlockEntityRenderer.handles`、`StaticModelSuppressor`），解耦后统一成 `RenderPathResolver.shouldHandle(be)` 一个查询，内部按矩阵查表。
4. **设备探测兜底**：启动时读 `RenderSystem.getDevice().getDeviceInfo().backendName()`，若 rendering 选项与设备不匹配（如 GL 设备选 Vulkan），强制回退并在日志里说明。
5. **bake 源抽象**：抽一个 `MeshSource` 接口（产出顶点数据 → CpuVertexList / MeshBucket），两个实现：
   - `FlywheelMeshSource`：现状路径，`Models.block/partial` → `Mesh.write()`
   - `BerMeshSource`：BER 截取（`getRotatedModel` 的 SuperByteBuffer）或 `CachedBuffers` quad
   draw 层（桶/实例/管线）完全共享；rendering 只决定上传用 GL 还是 Vulkan API。

## 未决问题 → 已裁决（2026-12-15）

### 1. 命令命名空间 → **A：挂在 Flywheel 的注册点上**

`/flywheel backend|rendering` 两条子命令都挂 Flywheel 已有的命令注册点，不自建命名空间。

### 2. none+opengl → **OFF（无效组合），钳到 vanilla batching**

理由：BER 的 batching 路径走 renderpearl vanilla 管线，**与设备后端无关**（GL/Vulkan 设备行为一致）— 「GL 设备上的 batching」已被 `none+vanilla` 覆盖，GL 专属实例化路径纯属重复建设。实现：该组合标记无效 → 运行时钳到 vanilla batching + 日志警告。

### 3. 收集模式 → **只有 Bake+Draw 一种，没有 Instancing 的事**

全线旋转件**统一走 Bake+Draw**（静态桶烘一次 + 每帧实例缓冲），不适合的构件（锯/风扇/搅拌器等）**继续走 BER**。不存在"instancing 子模式"——之前的提法是概念混乱，删除。GPU 侧的 instanced draw（drawIndexed + divisor）只是 Bake+Draw 的实现手段，不是独立模式。

### 4. StaticModelSuppressor → **并入 RenderPathResolver（非可选）**

背景解释：旋转方块有两份渲染来源（chunk 静态模型 + 每帧旋转模型），`StaticModelSuppressor.shouldSuppress()` 负责在旋转模型有人画时把静态模型藏起来，否则双影。它现在的判断是偷看 Flywheel 的 `isBackendOn()` —— 解耦后这个判断**必须**与 `RenderPathResolver` 用同一张表（它决定"旋转件谁画"，Suppressor 只是它的下游），否则判断不一致会出现双影/消失。不存在独立选择，直接并入。
