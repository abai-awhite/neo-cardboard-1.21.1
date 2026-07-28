# Cardboard 移植到 NeoForge 1.21.1 计划

## 摘要

将 Cardboard 1.21（基于 Fabric Loader 0.16.5 + Fabric API 0.105.0 + Yarn mappings）移植为可在 NeoForge 1.21.1 上加载的模组，并编译为基于 NeoForge 的 `.jar`。移植同时要求剥离 `iCommon-Fabric` 依赖，改用 NeoForge 事件总线及原生 Mixin/接口实现相关功能。

**风险与范围声明**：这是一次跨加载器、跨映射层、跨事件系统的深度移植。代码中约有 200+ Mixin、42 个文件引用 `me.isaiah.common`、22 个文件引用 `net.fabricmc`，且大量使用 Yarn 命名空间。完整可运行版本需要数周迭代；本计划优先让项目**在 NeoForge 1.21.1 下编译成功**，再进入运行时修复阶段。

---

## 当前状态分析

### 基础代码来源
- 用户已提供：`G:\Desktop\neo-cardboard-1.21.1\cardboard-ver-1.21.zip`
- 解压目录：`G:\Desktop\neo-cardboard-1.21.1\cardboard-ver-1.21-explore\cardboard-ver-1.21`
- 该版本与仓库 `origin/ver/1.21` 分支内容一致。

### 关键配置（当前 Fabric 侧）
| 项目 | 当前值 |
|------|--------|
| Minecraft | 1.21.1 |
| Yarn mappings | 1.21.1+build.3 |
| Fabric Loader | 0.16.5 |
| Fabric API | 0.105.0+1.21.1 |
| Java | 21 |
| Paper API | 1.21.1-R0.1-SNAPSHOT |
| iCommon | `com.javazilla.mods:icommon-fabric-1.20.5:1.20.5` |

### 主要依赖项
- **Fabric Loom 1.6-SNAPSHOT**：构建、Mixin、access widener、运行时代码注入。
- **iCommon-Fabric-1.20.5**：事件注册（`EventRegistery`/`@EventHandler`）、`FabricWorld`、`ICommonMod`。
- **Fabric API 模块**：`fabric-api-base`、`fabric-networking-api-v1`、`fabric-screen-handler-api-v1`。
- **MohistRemapper-0.3-1.20.x.jar**：运行时插件重映射。
- **SpecialSource / srglib**：NMS 映射处理。
- **Shadow 插件 7.1.2**：打包依赖到 jar。

### 代码结构（与本计划相关）
- 主入口：`com.javazilla.bukkitfabric.BukkitFabricMod implements ModInitializer`
- Mixin 配置：`src/main/resources/bukkitfabric.mixins.json`
- 注入接口：`fabric.mod.json` 中 `loom:injected_interfaces` 把接口注入到 `MinecraftServer`、`Entity`、`ServerPlayer`、`World` 等原版类。
- Access Widener：`src/main/resources/bukkitfabric.accesswidener`
- iCommon 事件处理：集中在 `BukkitFabricMod.java` 的 `@EventHandler` 方法。
- 事件回调：`me.isaiah.common.events.LeavesDecayCallback` 使用了 `net.fabricmc.fabric.api.event.Event`。

### 已确认的关键移植障碍
1. **映射层不同**：当前源码基于 Yarn（如 `net/minecraft/server/MinecraftServer` 字段/方法名为 Yarn），NeoForge 默认使用官方 Mojang mappings（或 SRG 中间名）。全部源码必须迁移到 NeoForge 的命名空间。
2. **iCommon 深度耦合**：事件注册、`FabricWorld`、部分工具类直接调用 iCommon API，需要重写。
3. **Fabric API 调用**：网络、菜单（screen handler）等模块需替换为 NeoForge 对应 API。
4. **Access Widener vs Access Transformer**：NeoForge 使用 `META-INF/accesstransformer.cfg`，语法与 Fabric Access Widener 不同，必须转换。
5. **入口点/生命周期**：`ModInitializer` 需替换为 NeoForge `@Mod` + `FMLCommonSetupEvent` / `ServerAboutToStartEvent` 等。
6. **Mixin 加载环境**：NeoForge 已内置 Mixin，但配置文件路径、插件类、兼容性级别需要适配。

---

## 关键决策（基于用户确认）

| 问题 | 用户选择 | 本计划处理方式 |
|------|----------|----------------|
| 基础分支 | 使用 `cardboard-ver-1.21.zip`（即 ver/1.21） | 以解压后的目录为工作副本 |
| iCommon 处理 | 完全剥离，用 NeoForge 事件/原生代码重写 | 删除依赖，重写事件注册与事件处理器，替换 `FabricWorld` |

---

## 实施阶段

### 阶段 0：工作目录初始化

**目标**：建立可用于 NeoForge 移植的工作副本，保留原始 zip 作为备份。

1. 在 `G:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1` 创建干净的项目目录。
2. 将 `cardboard-ver-1.21-explore\cardboard-ver-1.21` 的内容完整复制到上述目录。
3. 初始化 Git（可选但推荐）：`git init && git add . && git commit -m "Import Cardboard ver/1.21 base"`。

**涉及文件/目录**：
- `G:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1\`（新建）

---

### 阶段 1：构建系统迁移（NeoGradle）

**目标**：让 Gradle 识别为 NeoForge 项目，能解析依赖并触发编译。

1. **替换 `settings.gradle`**
   - 移除 `fabric-loom` 相关插件仓库引用。
   - 保持基本项目名即可。

2. **重写 `build.gradle`**
   - 移除插件：`fabric-loom`。
   - 新增插件：`net.neoforged.gradle.userdev`（版本 `7.0.163` 或兼容 1.21.1 的最新 7.x）。
   - 移除：
     ```groovy
     id 'fabric-loom' version '1.6-SNAPSHOT'
     ```
   - 新增：
     ```groovy
     id 'net.neoforged.gradle.userdev' version '7.0.163'
     ```
   - 移除 Loom 配置块：
     ```groovy
     loom { accessWidenerPath = file("src/main/resources/bukkitfabric.accesswidener") }
     ```
   - 保留 Shadow 插件（`com.github.johnrengelman.shadow`）用于打包；注意 NeoGradle 7 下 Shadow 可能需要配置 `zip64 true` 及 `mergeServiceFiles()`。
   - 保留 `gversion` 插件与 `createVersionFile` 任务。

3. **更新 `gradle.properties`**
   - 移除 Fabric 相关版本字段：
     - `yarn_mappings`
     - `loader_version`
     - `fabric_version`
   - 新增 NeoForge 版本：
     ```properties
     neo_version=21.1.80
     neo_version_range=[21.1.0,)
     loader_version_range=[4,)
     ```
   - 保留：
     - `minecraft_version=1.21.1`
     - `mod_version=1.21`
     - `maven_group=org.cardboardpowered`
     - `archives_base_name=Cardboard`

4. **新增 NeoForge 运行配置依赖**
   - 在 `build.gradle` 中：
     ```groovy
     dependencies {
         implementation "net.neoforged:neoforge:${project.neo_version}"
         // 保留 Paper API、adventure、bungeecord-chat 等 compileOnly
         // 保留 commons-lang、adventure、snakeyaml 等 extraLibs
     }
     ```

5. **移除 Fabric API / iCommon 依赖**
   - 删除：
     ```groovy
     modImplementation("net.fabricmc:fabric-loader:${project.loader_version}")
     modImplementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_version}"
     modImplementation(new DefaultExternalModuleDependency("com.javazilla.mods", "icommon-fabric-1.20.5", "1.20.5", null))
     ```
   - 删除 `libs/icommon-configuration-1.0.jar` 的 `compileOnly` 引用（如不再需要）。

6. **调整 Java 工具链**
   - 当前已配置 Java 21，保持即可。
   - 确保 NeoGradle 的 `runs` 块使用 Java 21。

**涉及文件**：
- `build.gradle`
- `gradle.properties`
- `settings.gradle`

---

### 阶段 2：模组元数据替换

**目标**：移除 `fabric.mod.json`，使用 `neoforge.mods.toml`。

1. **删除** `src/main/resources/fabric.mod.json`。
2. **新建** `src/main/resources/META-INF/neoforge.mods.toml`：
   ```toml
   modLoader="javafml"
   loaderVersion="[4,)"
   license="GPLv3"
   issueTrackerURL="https://github.com/CardboardPowered/cardboard/issues"

   [[mods]]
   modId="cardboard"
   version="${version}"
   displayName="Cardboard"
   description="An implementation of the popular Spigot/Paper API for NeoForge"
   authors="Isaiah"
   ```
3. **新增** `src/main/resources/META-INF/accesstransformer.cfg`
   - 从 `bukkitfabric.accesswidener` 转换每一条规则：
     - Fabric: `accessible method net/minecraft/... methodName (desc)`
     - NeoForge: `public net.minecraft.ExampleClass methodName(Ljava/lang/String;)V # comment`
   - 注意命名空间从 Yarn 转为 NeoForge 官方/Mojang 名称；每条规则需要重新核对映射。
4. **保留但重命名** `bukkitfabric.accesswidener` 为 `.bak` 或删除，仅作参考。

**涉及文件**：
- 删除：`src/main/resources/fabric.mod.json`
- 新建：`src/main/resources/META-INF/neoforge.mods.toml`
- 新建：`src/main/resources/META-INF/accesstransformer.cfg`

---

### 阶段 3：映射层迁移（Yarn → NeoForge/Mojang）

**目标**：源码中的 Yarn 名称与 NeoForge 编译环境一致。

#### 3.1 类名迁移
Yarn 包名与官方映射在 1.21.1 下差异较小（多为 `net.minecraft.server.MinecraftServer` 一致），但大量方法/字段名不同。处理策略：

- **优先使用官方 Mojang mappings**：NeoForge 默认提供官方映射，与运行时一致。
- **批量转换**：使用 Yarn→Mojang 映射文件（Tiny 格式）编写脚本，将源码中 Yarn 字段/方法名替换为 Mojang 名。
- **高风险区域**：
  - `org.cardboardpowered.util.nms.MappingsReader`：读取 Yarn/Intermediary 映射，需要改为读取 NeoForge/SRG 或官方映射。
  - `org.cardboardpowered.util.nms.ReflectionMethodVisitor`：反射查找时依赖 Yarn 名称，需要改为 NeoForge 命名空间。
  - `org.bukkit.craftbukkit.util.CraftMagicNumbers`：使用大量 NMS 类名，需要逐一核对。

#### 3.2 映射工具建议
1. 下载 Yarn 1.21.1+build.3 Tiny 映射与 NeoForge 1.21.1 官方映射（`client.txt`/`server.txt`）。
2. 建立 `yarn -> mojang` 字典。
3. 编写脚本扫描 `src/main/java` 中所有字符串字面量/方法名/字段名，按字典替换。
4. 注意只替换 NMS 相关标识符，避免误伤 Bukkit/Paper API 名称。

#### 3.3 Access Transformer 中的映射
- `bukkitfabric.accesswidener` 中所有 Yarn 名称必须转换为 Mojang 名称后写入 `accesstransformer.cfg`。

**涉及文件**：
- 所有 `src/main/java` 下引用 NMS 的源文件
- `src/main/resources/META-INF/accesstransformer.cfg`
- `src/main/java/org/cardboardpowered/util/nms/MappingsReader.java`
- `src/main/java/org/cardboardpowered/util/nms/ReflectionMethodVisitor.java`

---

### 阶段 4：入口点与生命周期（Fabric → NeoForge）

**目标**：把 `BukkitFabricMod` 从 `ModInitializer` 改为 NeoForge `@Mod` 入口。

1. **修改 `BukkitFabricMod.java`**
   - 移除 `implements ModInitializer`。
   - 添加 `@Mod("cardboard")`。
   - 将 `onInitialize()` 内容拆分到 NeoForge 生命周期事件：
     ```java
     @Mod("cardboard")
     public class BukkitFabricMod {
         public BukkitFabricMod(IEventBus modEventBus, ModContainer modContainer) {
             modEventBus.addListener(this::commonSetup);
             NeoForge.EVENT_BUS.addListener(this::serverAboutToStart);
             NeoForge.EVENT_BUS.addListener(this::serverStarted);
             NeoForge.EVENT_BUS.addListener(this::serverStopping);
         }
     }
     ```
   - `commonSetup`：执行早期初始化（如版本检查、创建 `plugins` 目录）。
   - `serverAboutToStart`：替代原 iCommon `ServerWorldInitEvent` 之前的世界初始化逻辑。
   - `serverStarted`：替代 `ServerWorldInitEvent` 后期逻辑，加载插件、调用 `CardboardEventManager.INSTANCE.callCardboardEvents()`。
   - `serverStopping`：插件卸载/清理。

2. **移除 Fabric Loader 调用**
   - 搜索并替换 `FabricLoader.getInstance()`：
     - 获取配置目录：改为 `FMLPaths.CONFIGDIR.get()`。
     - 判断模组是否存在：改为 `ModList.get().isLoaded("modid")`。
   - 涉及文件：
     - `org.cardboardpowered.CardboardConfig`
     - `org.cardboardpowered.impl.command.ModsCommand`
     - `org.cardboardpowered.impl.command.VersionCommand`
     - `org.cardboardpowered.library.KnotHelper`
     - `org.cardboardpowered.util.VersionUtil`

3. **移除 `net.fabricmc.api.ModInitializer` 导入**

**涉及文件**：
- `src/main/java/com/javazilla/bukkitfabric/BukkitFabricMod.java`
- `src/main/java/org/cardboardpowered/CardboardConfig.java`
- `src/main/java/org/cardboardpowered/impl/command/ModsCommand.java`
- `src/main/java/org/cardboardpowered/impl/command/VersionCommand.java`
- `src/main/java/org/cardboardpowered/library/KnotHelper.java`
- `src/main/java/org/cardboardpowered/util/VersionUtil.java`

---

### 阶段 5：剥离 iCommon 并重写事件系统

**目标**：完全移除 `me.isaiah.common` 依赖，用 Mixin 注入 + NeoForge 事件总线替代。

#### 5.1 删除依赖
- 从 `build.gradle` 移除 iCommon Maven 依赖与 `libs/icommon-configuration-1.0.jar` 引用。
- 从 `neoforge.mods.toml` 移除 `icommon` 依赖声明。

#### 5.2 事件注册机制替换
原代码：
```java
int r = EventRegistery.registerAll(this);
```
它自动扫描 `BukkitFabricMod` 中所有 `@EventHandler` 方法并注册到 iCommon 事件总线。

**替换方案**：
1. 在 `BukkitFabricMod` 中手动将每个原 `@EventHandler` 方法改为私有方法，并在对应 Mixin 中直接调用，或发布到 NeoForge 事件总线。
2. 推荐做法：
   - 对原版事件（如树叶腐烂、世界初始化、玩家游戏模式变更）直接写 Mixin，在注入点调用 Bukkit 事件。
   - 对需要在主类中集中处理的逻辑，创建一个内部 `CardboardEventBridge` 类，提供静态方法供 Mixin 调用。

#### 5.3 逐个处理已识别的 iCommon 事件

| 原 iCommon 事件 | 使用位置 | 替换方式 |
|-----------------|----------|----------|
| `LeavesDecayEvent` | `BukkitFabricMod.on_leaves_decay` | 用 `MixinLeavesBlock` 的 `@Inject` 在 `randomTick` 中调用 Bukkit `LeavesDecayEvent`，取消时阻止 decay。 |
| `ServerWorldInitEvent` | `BukkitFabricMod.on_world_init__` | 在 NeoForge `ServerAboutToStartEvent` 或 `LevelEvent.Load` 中初始化 `WorldImpl`。 |
| `BlockEntityLoadEvent` | 多个 Mixin/类 | 在 `MixinBlockEntity` 的加载方法中直接调用 Bukkit 事件。 |
| `BlockEntityWriteNbtEvent` | `BukkitFabricMod` | 在 `MixinBlockEntity` 写 NBT 处注入。 |
| `CampfireBlockEntityCookEvent` | `BukkitFabricMod` | 在 `MixinAbstractFurnaceBlockEntity`/`MixinCampfireBlockEntity` 烹饪逻辑注入。 |
| `PlayerGamemodeChangeEvent` | `BukkitFabricMod` | 在 `MixinServerPlayerInteractionManager` 或 NeoForge `PlayerEvent.ChangeGameMode` 中处理。 |
| `ServerPlayerInitEvent` | `BukkitFabricMod` | 在 `MixinServerPlayerEntity` 构造函数中调用初始化。 |
| `FabricWorld` | `BukkitFabricMod.on_world_init__` | 直接强转 `ServerWorld`，无需 `FabricWorld` 包装。 |

#### 5.4 处理 `me.isaiah.common.events.LeavesDecayCallback`
- 该类依赖 `net.fabricmc.fabric.api.event.Event`。
- 处理方式：删除该类，把逻辑直接迁移到 `MixinLeavesBlock`。

#### 5.5 处理 `ICommonMod` 相关工具
- 搜索 `ICommonMod.LOGGER`/`ICommonMod.getConfigDir()` 等使用点。
- 替换为 NeoForge 等价的 `FMLPaths`/`Logger`。

**涉及文件**：
- `src/main/java/com/javazilla/bukkitfabric/BukkitFabricMod.java`
- `src/main/java/com/javazilla/bukkitfabric/Utils.java`
- `src/main/java/me/isaiah/common/events/LeavesDecayCallback.java`（删除）
- 所有含 `import me.isaiah.common` 的 42 个文件（逐一审查）

---

### 阶段 6：替换 Fabric API 调用

**目标**：把 22 个文件中 `net.fabricmc.fabric.api.*` 的调用替换为 NeoForge 等价物。

#### 6.1 已识别 Fabric API 使用点

| API | 使用位置 | NeoForge 替代 |
|-----|----------|---------------|
| `ServerMessageEvents.CHAT_MESSAGE` | `BukkitFabricMod.java`（已注释） | NeoForge `ServerChatEvent` |
| `net.fabricmc.fabric.api.event.Event` | `LeavesDecayCallback.java` | 删除，改为 Mixin |
| `net.fabricmc.fabric.api.event.EventFactory` | `LeavesDecayCallback.java` | 删除 |
| `fabric-api-base` 中的 `ActionResult` | `LeavesDecayCallback.java` | 使用原版 `InteractionResult`（官方映射） |
| `fabric-screen-handler-api-v1` | 可能在菜单 Mixin 中 | NeoForge `IExtensibleMenuType` / `MenuType` |
| `fabric-networking-api-v1` | `MixinServerLoginNetworkHandler`、`MixinServerPlayNetworkHandler` 等 | NeoForge `PayloadEvent` / 网络包注册 |

#### 6.2 菜单（Screen Handler）替换
- Fabric 的 `ScreenHandler` 概念在 NeoForge 中对应 `AbstractContainerMenu`/`MenuType`。
- 若 Mixin 中使用了 Fabric 的 `ScreenHandlerFactory` 或扩展 API，改为直接构造 `SimpleMenuProvider`。

#### 6.3 网络替换
- Fabric 的 `ServerLoginNetworking`/`ServerPlayNetworking` 需要改为 NeoForge 的 `PacketDistributor` 或自定义 payload。
- 由于 Cardboard 主要做服务端事件桥接，很多网络 Mixin 只需注入原版网络方法即可，不一定需要 Fabric 网络 API。

**涉及文件**：
- `src/main/java/com/javazilla/bukkitfabric/BukkitFabricMod.java`
- `src/main/java/me/isaiah/common/events/LeavesDecayCallback.java`（删除）
- `src/main/java/org/cardboardpowered/mixin/CardboardMixinPlugin.java`
- `src/main/java/org/cardboardpowered/mixin/MixinMinecraftServer.java`
- `src/main/java/org/cardboardpowered/mixin/MixinServerPlayerInteractionManager.java`
- `src/main/java/org/cardboardpowered/mixin/screen/MixinScreenHandler.java`
- `src/main/java/org/cardboardpowered/mixin/network/*.java`
- `src/main/java/org/cardboardpowered/fabric/FabricHookBukkitEvent.java`
- `src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- `src/main/java/org/cardboardpowered/util/MappTest.java`
- `src/main/java/org/cardboardpowered/util/nms/MappingsReader.java`
- `src/main/java/org/cardboardpowered/util/nms/ReflectionMethodVisitor.java`
- `src/main/java/com/mohistmc/banner/bukkit/nms/utils/SpigotReader.java` / `SpigotReader2.java`

---

### 阶段 7：注入接口替代（loom:injected_interfaces → Mixin 接口）

**目标**：移除 `fabric.mod.json` 中的 `loom:injected_interfaces`，改用 Mixin 实现接口注入。

1. **原注入接口清单**：
   - `net/minecraft/server/MinecraftServer` → `IMixinMinecraftServer`
   - `net/minecraft/class_1297`（Yarn Entity）→ `IMixinEntity`
   - `net/minecraft/class_3222`（Yarn ServerPlayer）→ `IMixinServerEntityPlayer`
   - `net/minecraft/class_1937`（Yarn World）→ `IMixinWorld`
   - `net/minecraft/class_3218`（Yarn ServerWorld）→ `IServerWorld`

2. **替换方式**：为每个目标类写一个 Mixin，让 Mixin 实现对应接口。
   - 例如新建 `org.cardboardpowered.mixin.server.MixinMinecraftServerInterface`：
     ```java
     @Mixin(MinecraftServer.class)
     public class MixinMinecraftServerInterface implements IMixinMinecraftServer {
         // 实现接口方法
     }
     ```
   - 在 `bukkitfabric.mixins.json` 中注册这些 Mixin。

3. **核对接口方法中的 Yarn 名称**：接口方法实现中若访问 NMS 字段/方法，需同步做映射迁移。

**涉及文件**：
- `src/main/java/com/javazilla/bukkitfabric/interfaces/IMixinMinecraftServer.java`
- `src/main/java/com/javazilla/bukkitfabric/interfaces/IMixinEntity.java`
- `src/main/java/com/javazilla/bukkitfabric/interfaces/IMixinServerEntityPlayer.java`
- `src/main/java/com/javazilla/bukkitfabric/interfaces/IMixinWorld.java`
- `src/main/java/org/cardboardpowered/interfaces/IServerWorld.java`
- 新增/修改对应 Mixin 文件
- `src/main/resources/bukkitfabric.mixins.json`

---

### 阶段 8：Mixin 系统适配

**目标**：确保 Mixin 在 NeoForge 环境下正确加载。

1. **更新 `bukkitfabric.mixins.json`**
   - `compatibilityLevel` 从 `JAVA_16` 改为 `JAVA_21`。
   - 移除或替换 `plugin` 中对 Fabric 的依赖（如果 `CardboardMixinPlugin` 引用了 Fabric 类）。
   - 保持 `package`、`mixins` 列表。

2. **检查 `CardboardMixinPlugin.java`**
   - 若其 `onLoad`/`shouldApplyMixin` 使用 Fabric Loader API，改为 NeoForge `FMLLoader`。

3. **Mixin 映射一致性**
   - 所有 `@Shadow`、`@Inject` 中的方法名/字段名必须匹配 NeoForge/Mojang 映射。
   - 这是本阶段最耗时的部分，需要逐条核对 200+ Mixin。

**涉及文件**：
- `src/main/resources/bukkitfabric.mixins.json`
- `src/main/java/org/cardboardpowered/mixin/CardboardMixinPlugin.java`
- 全部 `src/main/java/org/cardboardpowered/mixin/**/*.java`

---

### 阶段 9：运行时重映射（MohistRemapper / SpecialSource）保留与调整

**目标**：Cardboard 需要把 Bukkit 插件中的 NMS 调用从 Spigot 映射重映射到当前运行环境。移植后运行环境变为 NeoForge/Mojang 映射，重映射目标需相应调整。

1. **MohistRemapper**：继续作为 `extraLibs` 打包，但需确认它是否支持 NeoForge 1.21.1 的映射格式。若不支持，需要寻找替代或禁用插件重映射功能。
2. **SpecialSource**：用于运行时类重映射。NeoForge 环境类名已为官方法，需确认是否需要从 Spigot 映射到 Mojang 而非 Yarn。
3. **MappingsReader / ReflectionMethodVisitor**：重写为读取 NeoForge 的 `client.txt`/`server.txt` 或 SRG 映射。

**涉及文件**：
- `src/main/java/org/cardboardpowered/util/nms/MappingsReader.java`
- `src/main/java/org/cardboardpowered/util/nms/ReflectionMethodVisitor.java`
- `src/main/java/com/mohistmc/banner/bukkit/nms/utils/SpigotReader.java`
- `src/main/java/com/mohistmc/banner/bukkit/nms/utils/SpigotReader2.java`
- `build.gradle` 中 MohistRemapper 依赖

---

### 阶段 10：编译与打包

**目标**：执行 `./gradlew build` 成功，生成 `build/libs/Cardboard-1.21.jar`。

1. **配置 Shadow**
   - 在 `build.gradle` 末尾保留/重写 Shadow 任务：
     ```groovy
     shadowJar {
         configurations = [project.configurations.extraLibs]
         archiveClassifier.set('')
         mergeServiceFiles()
         zip64 true
     }
     build.dependsOn shadowJar
     ```
   - 注意 NeoForge 已自带不少库，避免重复打包导致 jar 过大或加载冲突。

2. **解决编译错误**
   - 按错误类别批量修复：
     - 类找不到：替换 Fabric/NeoForge 类。
     - 方法签名不匹配：映射错误，重新核对。
     - 访问权限：补充 Access Transformer。
     - 泛型/重载：原版类在 NeoForge 下可能有差异。

3. **验证产物**
   - 确认 `build/libs/Cardboard-1.21.jar` 存在。
   - 检查 jar 内：
     - `META-INF/neoforge.mods.toml` 存在
     - `META-INF/accesstransformer.cfg` 存在
     - `bukkitfabric.mixins.json` 存在
     - 主要类文件已编译

**涉及文件**：
- `build.gradle`
- 产物：`build/libs/Cardboard-1.21.jar`

---

### 阶段 11：运行时冒烟测试（可选但强烈建议）

**目标**：验证模组能在 NeoForge 1.21.1 服务端加载并启动。

1. 准备 NeoForge 1.21.1 服务端。
2. 将产物 jar 放入 `mods/`。
3. 启动服务端，检查：
   - 模组是否被 FML 加载（日志中 `cardboard` mod）。
   - `plugins/` 目录是否被创建。
   - 是否抛出 Mixin 应用错误。
   - 是否能加载一个简单 Bukkit 插件。

**预期问题**：
- Mixin 映射错误导致注入失败。
- Access Transformer 未覆盖全部私有成员。
- iCommon 替代不完整导致事件不触发或 NPE。
- 插件重映射失败导致插件加载异常。

---

## 假设与依赖

1. **Java 21 已安装并可被 Gradle 工具链发现**。
2. **NeoForge 1.21.1 的 MDK/依赖可通过 Maven 拉取**（`net.neoforged:neoforge:21.1.x`）。
3. **Yarn 1.21.1+build.3 → 官方 Mojang 映射的转换表可获取**，否则映射迁移需要大量手工工作。
4. **MohistRemapper 在 NeoForge/Mojang 映射下仍可工作**，否则需要禁用或替换插件重映射。
5. **Cardboard 1.21 分支本身在当前 Fabric 环境下是可编译/可运行的基线**（未验证）。

---

## 验证步骤

| 阶段 | 验证命令/动作 | 成功标准 |
|------|---------------|----------|
| 阶段 1 | `./gradlew tasks` | 能列出 NeoForge 相关任务（如 `runServer`、`build`） |
| 阶段 2 | 检查 `META-INF/neoforge.mods.toml` | 文件存在且 `modId=cardboard` |
| 阶段 3 | 运行映射脚本后编译 | 源码中不再出现 Yarn 专属字段/方法名报错 |
| 阶段 4 | `./gradlew compileJava` | 入口类编译通过，无 `ModInitializer`/`FabricLoader` 错误 |
| 阶段 5 | `./gradlew compileJava` | 无 `me.isaiah.common` 相关编译错误 |
| 阶段 6 | `./gradlew compileJava` | 无 `net.fabricmc.fabric.api` 相关编译错误 |
| 阶段 7 | `./gradlew compileJava` | 注入接口相关 Mixin 编译通过 |
| 阶段 8 | `./gradlew compileJava` | 全部 Mixin 编译通过 |
| 阶段 10 | `./gradlew build` | 成功生成 `build/libs/Cardboard-1.21.jar` |
| 阶段 11 | 启动 NeoForge 1.21.1 服务端 | 服务端启动不崩溃，模组加载成功 |

---

## 建议的推进节奏

由于本任务规模极大，建议按以下最小可交付单元推进：

1. **M0：构建骨架**（阶段 0–2）
   - 建立 NeoForge 项目，能执行 `compileJava`，即使此时大量源码报错。
2. **M1：入口与事件骨架**（阶段 4–5 的核心部分）
   - 让 `BukkitFabricMod` 作为 NeoForge 模组初始化成功。
3. **M2：编译通过**（阶段 3、6–10）
   - 完成映射迁移与所有编译错误修复，产出 jar。
4. **M3：运行可用**（阶段 11）
   - 逐步修复运行时 Mixin 与事件问题。

---

## 备注

- 本计划以**编译成功**为首要目标，不保证移植后所有 Bukkit 插件都能正常运行；后者需要持续运行时调试。
- 若在实际执行中发现 iCommon 的某些工具类（如配置读写、反射工具）无法快速替代，可考虑**临时复制其实现**到项目内（在符合许可证前提下），再逐步替换，而不是一次性全部重写。
- 映射迁移是最大瓶颈，强烈建议优先编写自动化脚本而非手工替换。
