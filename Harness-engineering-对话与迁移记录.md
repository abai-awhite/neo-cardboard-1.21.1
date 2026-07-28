# Harness Engineering 对话与迁移记录

## Context

- 项目目标：将 Cardboard 1.21 代码迁移到 NeoForge 1.21.1，并最终编译出可用的 NeoForge 模组 JAR。
- 工作目录：`g:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1`
- 基线来源：`cardboard-ver-1.21.zip` 与仓库 `CardboardPowered/cardboard`。
- 当前主策略：不是一次性重写，而是以 `compileJava --offline` 为反馈回路，按首批真实错误逐层推进。

## Objective

- 将 Fabric/Yarn/iCommon 体系迁移到 NeoForge 1.21.1 + Mojang mappings。
- 保持每一轮修改都可通过离线编译验证其是否真实推进。
- 避免在未验证情况下做大规模猜测式替换。

## User Intent Summary

- 用户要求把 Cardboard 移植到 NeoForge 1.21.1。
- 用户要求尽量加快推进，必要时多并行处理。
- 用户接受通过国内 Maven 镜像缓解依赖下载问题。
- 用户要求当前写一份文档记录这段工作，并指定采用 Harness engineering 风格。

## Working Agreement

- 不把“看起来合理”的迁移当成完成标准。
- 每轮以真实编译输出作为下一轮输入。
- 允许临时保留未完成区域，但必须明确记录阻塞面与下一步。
- 不回滚用户已有改动。

## Repository State

- 已建立 NeoForge 工作副本：`cardboard-neoforge-1.21.1`
- 已存在规格与任务文档：
  - `.trae/specs/continue-neoforge-port-fix/spec.md`
  - `.trae/specs/continue-neoforge-port-fix/tasks.md`
  - `.trae/specs/continue-neoforge-port-fix/checklist.md`
- 已存在更早的迁移规划文档：
  - `.trae/documents/cardboard-neoforge-1.21.1-port.md`

## Completed Decisions

- 构建系统从 Fabric Loom 迁移到 NeoForge Gradle 体系。
- 固定使用 JDK 21。
- 添加国内 Maven 镜像以降低非 NeoForge 依赖下载阻塞。
- 使用离线 `compileJava` 作为持续验证手段。
- 对源码迁移采用“先清首屏真实错误，再进入下一层”的工程方式。

## Completed Work

### Build Layer

- 已修改 `build.gradle`、`settings.gradle`、`gradle.properties`，使项目进入 NeoForge 1.21.1 构建路径。
- 已建立 `neoforge.mods.toml` 与 NeoForge 侧基础资源结构。
- 已确认编译能够进入 Java 源码阶段，而不是卡在基础构建初始化。

### Mapping And Naming Migration

- 已开发并使用过映射迁移辅助工具，把一部分 Yarn 名称推进到 Mojang 名称。
- 已处理多轮实体包装类、inventory、screen、server、network、world 的旧类名迁移。
- 已修正多组 Bukkit/NMS 同名类型冲突。

### Error-Driven Iteration

- 已多轮清理以下类型问题：
  - Yarn 旧目标类名
  - Fabric API 残留依赖
  - iCommon 相关残留
  - Bukkit 与 Minecraft 同名导入冲突
  - 旧 `Item.Settings`、`BoatEntity.Type`、`Explosion.DestructionType` 一类 API 命名差异
  - 多批 `ScreenHandler` 到 Mojang `*Menu` 的迁移

### Paper Compatibility

- 已清理一轮 Paper 空注解/type-use 兼容问题，首批相关报错已从编译头部移除。

## Representative Files Touched

- `cardboard-neoforge-1.21.1/build.gradle`
- `cardboard-neoforge-1.21.1/settings.gradle`
- `cardboard-neoforge-1.21.1/gradle.properties`
- `cardboard-neoforge-1.21.1/src/main/resources/META-INF/neoforge.mods.toml`
- `cardboard-neoforge-1.21.1/src/main/resources/bukkitfabric.accesswidener`
- `cardboard-neoforge-1.21.1/src/main/java/org/cardboardpowered/mixin/**`
- `cardboard-neoforge-1.21.1/src/main/java/org/cardboardpowered/impl/**`
- `cardboard-neoforge-1.21.1/src/main/java/org/bukkit/craftbukkit/**`
- `cardboard-neoforge-1.21.1/src/main/java/io/papermc/paper/**`

## Current Status

- 迁移未完成。
- 编译仍失败。
- 但失败面已经从“构建系统与最前排类名错误”推进到“更深层 NMS API 差异、剩余旧类名与局部兼容层问题”。
- 这说明当前工作不是停滞，而是在逐层剥离阻塞。

## Current Verified Blockers

### 1. CraftEntity NMS API 差异

- `CraftEntity.java` 当前仍有一批 NMS 方法名不匹配，例如：
  - `addCommandTag`
  - `removeAllPassengers`
  - `getMovementDirection`
  - `getHeight`
  - `getBurningDuration`
  - `getWorld`
  - `getPassengerList`
  - `getPistonBehavior`
  - `getDefaultPortalCooldown`
  - `getCommandTags`
  - `getUuid`
  - `getVelocity`
  - `getWidth`
  - `getEntityWorld`
  - `hasNoGravity`
  - `hasPassengers`

### 2. Remaining Yarn/Fabric Target Class Migration

- 仍有多处 `@Mixin(...)` 目标类未迁到当前 NeoForge 1.21.1 的真实 Mojang 名称。
- 典型残留区域：
  - `mixin/block`
  - `mixin/entity`
  - `mixin/network`
  - `mixin/world`
  - `mixin/stat`
  - `mixin/registry`

### 3. Fabric API Residue

- 仍有 `net.fabricmc.fabric.api.*` 与 `net.fabricmc.fabric.impl.*` 残留导入。
- 这些导入在 NeoForge 构建下不可用，必须替换或删除。

### 4. Name Collision Cleanup

- 仍有部分 Bukkit/NMS 同名导入冲突未清完。
- 当前已确认的冲突热点包括：
  - `ArmorStand`
  - `Bat`
  - `Pose`
  - `AbstractHorse`
  - `ClickType`

### 5. Global Mapping Drift

- 一些区域不是单个类名错，而是整片旧命名空间未完成迁移，例如：
  - `LevelStorage.*`
  - `MessageType.*`
  - `MessageChain.*`
  - `RegistryWrapper.*`
  - `ChangeUnlockedRecipesS2CPacket.*`

## Engineering Pattern Used

### Loop

1. 读取当前首批编译错误。
2. 仅修当前依赖可确认的错误。
3. 离线执行 `gradlew.bat compileJava --offline`。
4. 对比新的错误头部。
5. 记录已经被推出首屏的问题与新的阻塞层。

### Why This Pattern

- 这是跨加载器、跨映射层、跨事件系统的深度迁移。
- 一次性全量替换风险极高，容易引入大量伪修复。
- 基于编译反馈的迭代更适合当前代码规模与耦合度。

## Commands Reused As Verification

```powershell
cd g:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1
.\gradlew.bat compileJava --offline
```

在部分阶段也使用过：

```powershell
.\gradlew.bat compileJava --offline --no-daemon --console=plain
```

## Progress Narrative

### Phase A

- 先解决构建系统迁移，使工程真正进入 Java 编译阶段。

### Phase B

- 大量清理实体实现、inventory、menu、server、network 的旧类名与同名冲突。

### Phase C

- 进入 `screen/*` 批量迁移阶段，把多数 `*ScreenHandler` 迁到 Mojang `*Menu`。

### Phase D

- 进入 `item/loot`、`server/network/world` 目标类精确定位阶段。

### Phase E

- 处理 Paper 空注解/type-use 兼容，去掉一层非核心但会阻塞编译的错误。

### Phase F

- 当前进入 `CraftEntity` NMS API 差异与剩余基础类名迁移阶段。

## Current Best Next Steps

- 优先处理 `CraftEntity.java` 的 NMS 方法名迁移。
- 清理剩余显而易见的导入冲突：`ArmorStand`、`Bat`、`Pose`、`AbstractHorse`、`ClickType`。
- 继续按批次迁移 `network/world/registry/stat` 下尚未完成的 `@Mixin` 目标类。
- 处理残余 Fabric API 依赖。
- 编译通过后，再进入 `build` 与产物验证阶段。

## Non-Goals For This Moment

- 当前文档不宣称项目已经成功编译。
- 当前文档不宣称运行时已可启动服务器。
- 当前文档不宣称 `.jar` 已产出并验证可用。

## Handoff Note

- 如果下一位工程代理继续接手，建议不要从头扫描整个仓库。
- 直接从 `CraftEntity.java` 与当前 `compileJava --offline` 首屏错误开始。
- 延续同一策略：只做高确定性迁移，改完立刻离线编译验证。

## Related Documents

- [cardboard-neoforge-1.21.1-port.md](file:///g:/Desktop/neo-cardboard-1.21.1/.trae/documents/cardboard-neoforge-1.21.1-port.md)
- [spec.md](file:///g:/Desktop/neo-cardboard-1.21.1/.trae/specs/continue-neoforge-port-fix/spec.md)
- [tasks.md](file:///g:/Desktop/neo-cardboard-1.21.1/.trae/specs/continue-neoforge-port-fix/tasks.md)
- [checklist.md](file:///g:/Desktop/neo-cardboard-1.21.1/.trae/specs/continue-neoforge-port-fix/checklist.md)
