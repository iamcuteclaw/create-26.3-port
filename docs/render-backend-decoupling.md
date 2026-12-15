# 渲染后端解耦架构设计（待实现）

> 状态：设计稿，未动工。基于 2026-12-15 对代码库的只读调研。

## 目标

把「Flywheel 开关」和「渲染路径」两个维度彻底解耦，各自成为独立选项：

- `/flywheel backend` — **None / Flywheel**（Flywheel 的 Visual 系统是否激活）
- `/flywheel rendering` — **OpenGL / Vulkan / Vanilla**（旋转几何走哪条绘制路径）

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

| backend \ rendering | Vanilla batching | OpenGL | Vulkan |
|---|---|---|---|
| **None** | ✅ none+vanilla batching | ✅/❓ none+opengl batching **or undefined** | ✅/❓ none+vulkan batching **or undefined** |
| **Flywheel** | ❓ flywheel+vanilla **undefined** | （现状：GL 下 instancing） | ✅ flywheel+vulkan instancing（现状 VulkanProbe）+ flywheel+vulkan bake+draw |

用户备注：
- none 行的两种 batching「也许可以直接从 Create 取用数据，但没大意义」。
- 三个 Undefined 里有两个**不能简单等同于 batching** — 需要按下面各节的设计意图实现。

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

意图：**设备是 Vulkan、Flywheel off**（这是 Vulkan 设备的现状默认），旋转几何走 Vulkan 实例化但**不启用 Flywheel 的 Visual 系统** —— 其实就是**现状的 VulkanProbe 已实现的形态**。

- 「不能简单等同于 batching」的点：它不是把 BER 输出合并批绘，而是**完整替代** BER 的旋转几何输出（bake → instance → draw），BER 其余静态部件照常。
- 数据来源：`LevelRenderState.blockEntityRenderStates`（引擎剔除过的）+ `KineticBlockEntity` 过滤，与 Create 的 Visual 数据无关。
- **实现建议**：已存在，只需要在解耦后把激活条件从「设备是 Vulkan」改为「rendering=Vulkan && backend=None（或 Flywheel Visual 不覆盖该 BE）」。

### ❓ flywheel + vanilla undefined

意图：**Flywheel backend on，但 rendering=Vanilla** — 语义最难定。两种候选：

1. **Flywheel 只管 Visual 系统（数据层），旋转几何渲染让 vanilla BER 画** → 相当于「Flywheel 收集数据但不用它的引擎」 — 现有架构做不到：`Engine.render()` 是 Flywheel 绘制的唯一入口，没有「只更新不画」的开关。要支持就得 fork Flywheel 的 RenderDispatcher。
2. **互斥项**：Flywheel on 时 rendering 选项锁定为 OpenGL/Vulkan，不允许 Vanilla。
- **实现建议**：做成互斥项（选项里禁用或运行时强制改写），文档说明原因。这比 hack Flywheel 内部便宜得多。

### ✅ flywheel + vulkan instancing / bake+draw（明确支持，现状）

- Flywheel backend=off（Vulkan 设备下必然）但 **Flywheel lib 的 bake 层（`Models.block/partial`）照用** → 这就是现在的 `VulkanProbe`。
- 解耦后的正名：这条其实是「**backend=Flywheel（数据/Visual 层）+ rendering=Vulkan（绘制层）**」 — 用户原型里写的就是 `flywheel+vulkan instancing` 和 `flywheel+vulkan bake+draw` 两种模式：
  - **instancing** = 逐 BE 实例（当前 VulkanProbe 多桶形态，实例=旋转角+位置）
  - **bake+draw** = 静态烘焙 + 每帧只更新实例缓冲（当前已这样做了，区别只在是否复用 Flywheel 的 Visual 收集链）
- 现状矛盾点：`supportsVisualization=false`（因为 backend off）导致 130 处回落 BER，BER 又被 `SafeBlockEntityRenderer` 的 `handles()` 让位 —— 两层让位逻辑**叠加**，是隐式巧合而非设计。解耦后应统一为：rendering=Vulkan → 旋转件 Vulkan 画；rendering≠Vulkan → 旋转件 BER/Flywheel 画，只此一个判断点。

## 解耦后的判断点（目标架构）

```
渲染入口（SafeBlockEntityRenderer.submit / LevelRendererFlywheelMixin）
    │
    ├─ backend = None ?
    │     └─ 所有 Visual 失效（现状行为，130 处 supportsVisualization 自动 false）
    │         rendering 决定旋转几何：
    │           ├─ Vanilla  → BER 画（batching）
    │           ├─ OpenGL   → GL 实例化桶（可选实现，或 undefined 禁用）
    │           └─ Vulkan   → VulkanProbe（bake+draw / instancing）
    │
    └─ backend = Flywheel ?
          └─ Visual 系统激活（Flywheel 自己收集/更新实例）
              rendering 决定 Flywheel 的绘制出口：
                ├─ OpenGL  → Flywheel GL 引擎（现状，1.21.1 行为）
                ├─ Vulkan  → VulkanProbe 接管绘制出口（instancing / bake+draw 两种子模式）
                └─ Vanilla → undefined（禁用；Flywheel 无「只更新不画」模式）
```

落地要点：

1. **配置**：两条独立配置（游戏内 `/flywheel backend|rendering` 或 Create 自家 config），持久化到 `create-client.toml`。
2. **激活条件重写**：
   - `VulkanProbe.isVulkanActive()` 改名/改义为 `rendering == VULKAN`（读配置），不再偷看设备 backendName（设备检查只留作启动警告：「rendering=Vulkan 但设备是 GL → 回退 Vanilla 并警告」）。
   - `SimpleBackendMixin` 的 forceOff 或 `FlywheelReloadBridge` 的重试逻辑挂到 backend 配置上。
3. **让位逻辑收敛**：现在有三处独立让位（`supportsVisualization` 130 处、`SafeBlockEntityRenderer.handles`、`StaticModelSuppressor`），解耦后统一成 `RenderPathResolver.shouldHandle(be)` 一个查询，内部按矩阵查表。
4. **设备探测兜底**：启动时读 `RenderSystem.getDevice().getDeviceInfo().backendName()`，若 rendering 选项与设备不匹配（如 GL 设备选 Vulkan），强制回退并在日志里说明。
5. **bake 层共享**：`VulkanProbe` 的 `blockBucket/partialBucket` 与未来的 GL 桶共享同一个 `MeshBucket` 缓存（key 相同），只有「上传 GPU」那一步分 GL/Vulkan 两版。

## 未决问题（实现前要拍板）

- [ ] `/flywheel` 命令是挂在 Flywheel mod 的注册点上还是 Create 侧自建命令（自建则叫 `/create-render` 之类，避免和 Flywheel 自身命令混淆）。
- [ ] none+opengl 做不做（建议：先 undefined 禁用，等 Vulkan 路径全绿再决定）。
- [ ] flywheel+vulkan 下 instancing 与 bake+draw 的切换粒度（全局一刀切 vs 按构件类型）。
- [ ] 三处让位逻辑收敛后，`StaticModelSuppressor` 的「flywheel:off」分支要不要跟着 backend 配置走（现在它偷看的是 Flywheel 的 isBackendOn）。
