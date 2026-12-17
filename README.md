<p align="center"><img src="./.idea/icon.png" alt="Logo" width="200"></p>
<h1 align="center">Create — Minecraft 26.3 移植版<br>
</h1>

<p>这是 <a href="https://github.com/Creators-of-Create/Create">Create</a> 向 <b>Minecraft 26.3 / NeoForge</b> 的本地移植分支（私人维护，非上游官方仓库）。</p>
<p>移植目标：在 26.3 的渲染管线（renderpearl / Vulkan）、NBT 与注册体系大改之后，让 Create 的全部核心玩法 — 运动学、流体、Ponder 图鉴 — 恢复到 1.21.1 的体验。</p>

<h2>当前状态</h2>
<ul>
  <li>✅ 构建与离线开发环境（<code>gradlew.bat</code> 默认 <code>--offline</code>）</li>
  <li>✅ 运行客户端（<code>.\gradlew.bat runClient -PwithSodium</code>，可选 <code>-PforceVulkan</code>）</li>
  <li>✅ Ponder 场景：结构装载、方块渲染、BER 动画、管道连接件、齿轮本体全部正常</li>
  <li>✅ 流体系统：管道形状/连接、泵、注液器、储罐同步</li>
</ul>

<h2>主要移植工作</h2>

<h3>渲染 / Ponder</h3>
<ul>
  <li><b>Ponder 缓冲走上下文模型路径</b>（<code>BakedModelBuffererContextMixin</code>）：Catnip 的
      <code>BakedModelBuffererImpl</code> 原本调用无上下文的 <code>collectParts(RandomSource, List)</code>，
      导致 <code>PipeAttachmentModel</code> 等动态模型在 Ponder 中不生效 — 管道看起来没连接。
      MixinExtras <code>@WrapOperation</code> 把调用改到 NeoForge 的上下文重载。</li>
  <li><b>PiP 渲染修复</b>（<code>WorldSectionElementMixin</code>）：26.3 的 <code>RenderType#prepare()</code>
      会把 modelview 烘焙进 dynamic transforms，与已按 pose 预变换的顶点叠加造成二次变换，
      几何被推飞出屏幕；退掉 pose 里的场景变换并补回 fadeVec / animatedOffset。</li>
  <li><b>静态模型让位</b>（<code>AbstractSimpleShaftBlock</code>）：旋转体（齿轮/传动杆）的静态
      blockstate 模型与 BER 旋转模型双重渲染，统一在基类 <code>getRenderShape</code> 里抑制。</li>
  <li><b>无托架回退</b>（<code>BracketedKineticBlockModel</code>）：无托架时回退渲染方块本体，
      修复小齿轮/传动杆整体消失。</li>
</ul>

<h3>NBT / 数据兼容</h3>
<ul>
  <li><b>双格式 block entity</b>（<code>SyncedBlockEntity</code>）：<code>CreateData</code> 嵌套
      （26.3 新格式）读不到时回退整个扁平 tag（1.21.1 旧格式，含全部 Ponder schematic）。</li>
  <li><b>方块状态归一化</b>（<code>NbtUtilsMixin</code>）：结构文件 palette 条目的
      <code>Name</code>→<code>id</code>、<code>Properties</code>→<code>properties</code>，
      否则 26.3 的 <code>readBlockState</code> 把旧文件全部解析成空气/默认朝向。</li>
  <li><b>Ponder 场景 NBT</b>（<code>CreateSceneBuilder</code>）：场景 lambda 写的扁平键自动折进
      <code>CreateData</code> 子节点。</li>
  <li><b>注册表兜底</b>（<code>SmartBlockEntity</code>）：BE 未挂 level 时用
      <code>registriesOf(input)</code> 代替会抛异常的 <code>registryAccess()</code>。</li>
</ul>

<h3>Vulkan / renderpearl</h3>
<ul>
  <li><b>背景</b>：26.3 原生引入 renderpearl 图形 API 与 Vulkan 后端，Flywheel 只有 GL 后端
      （<code>backend/gl</code>），GLSL 无法直接编成 SPIR-V，Vulkan 下必须走自己的管线。</li>
  <li><b>路线 D（<code>VulkanProbe</code>）—「Flywheel Bake → Vulkan Draw」全线版</b>：
      用 26.3 原生 renderpearl API，把 Create 的旋转运动学家族
      （轴/大小齿轮/齿轮箱/离合器·齿轮切换器/创意马达/泵/磨石/碎轮/钻头/转盘）
      的旋转几何从 BER 搬到自建实例化管线上画。
      结构：<b>Bake</b> 侧复用 Flywheel lib 的 <code>Models.block/partial</code> 烘焙静态网格
      （按完整 BlockState / (partial, facing) 分桶缓存，朝向变换在烘焙时应用到顶点）；
      <b>Draw</b> 侧每帧从引擎已视锥剔除的 <code>blockEntityRenderStates</code> 收集实例，
      角度公式与 BER 完全一致（交接不跳变），按桶 <code>drawIndexed</code>。
      里程碑：M1（管线编译/绘制进 pass）→ M2a（真实齿轮模型）→ M3（实例化）→
      全线（多桶 + 逐实例光照 + BER 让位收敛到 <code>SafeBlockEntityRenderer</code> 基类）。</li>
  <li><b>Flywheel Vulkan 兼容</b>：禁用 Flywheel instancing 后端（可系统属性绕行）、
      拦截噪声纹理重载崩溃、<code>TextureBinder</code> 在 FrameGraph pass 内不绑 FBO。</li>
  <li><b>旋转体修复</b>：Vulkan 下旋转与模型定向对齐（歪 90°+ 转向相反）、
      构件失去动力源后静止齿轮被错误踢回 BER 渲染的「突然方块化」。</li>
  <li><b><code>-PforceVulkan</code></b>：绕过 Intel OpenGL 驱动窗口创建挂起的开发开关
      （26.3 Vulkan 模式下后端回退顺序为 vulkan → gl，不可用会自动退回 OpenGL）。</li>
</ul>

<h2>构建与运行</h2>
<pre><code>.\gradlew.bat runClient -PwithSodium      # 带 Sodium 运行客户端
.\gradlew.bat runClient -PforceVulkan     # 强制 Vulkan 后端（Intel OpenGL 挂起时）
.\gradlew.bat build                       # 构建模组 jar
</code></pre>
<p>默认离线构建（依赖已入 mavenLocal / Gradle 缓存）；Vanillin 与本分支适配版
<code>1.1.3-mc26.3</code> 位于本地 Maven 仓库。</p>
<p>本移植版及后续所有 Release 都不内嵌 Create 的美术资源。需要玩家另外提供
<code>create-1.21.1-neoforge*.jar</code>（推荐 Create 6.0.10 for MC 1.21.1）。
把它放到 <code>mods/create-assets</code>、<code>resourcepacks</code>，或在
<code>config/create-external-assets.txt</code> 里写一行 jar 路径。若想避免 NeoForge 把旧 jar 当作 mod 扫描，可以使用 <code>.jar.disabled</code> 后缀。</p>

<h2>上游信息</h2>
<p align="center">
	<a href="https://r.createmod.net/d"><img src="https://img.shields.io/discord/620934202875183104?color=5865F2&label=Discord&style=flat" alt="Discord"></a>
	<a href="https://r.createmod.net/cf"><img src="https://img.shields.io/curseforge/dt/328085?logo=curseforge&label=&suffix=%20&style=flat&color=242629&labelColor=F16436&logoColor=1C1C1C" alt="CurseForge"></a>
  <a href="https://r.createmod.net/mr"><img src="https://img.shields.io/modrinth/dt/create?logo=modrinth&label=&suffix=%20&style=flat&color=242629&labelColor=5CA424&logoColor=1C1C1C" alt="Modrinth"></a>
</p>
<p>Welcome to Create, a mod offering a variety of tools and blocks for Building, Decoration, and Aesthetic Automation.</p>
<p>The added elements of tech are designed to leave as many design choices to the player as possible. With Create, the game isn't played inside a bunch of UIs, it challenges you to set up contraptions of animated components working together in many possible arrangements.</p>
<p>Create's visual in-game documentation called 'Ponder' will guide you through all added mechanics and gadgets.</p>
<h4 align="center">Find out more about Create on our <a href="https://www.curseforge.com/minecraft/mc-mods/create">Curseforge</a> or <a href="https://modrinth.com/mod/create">Modrinth</a> Page</h4>
