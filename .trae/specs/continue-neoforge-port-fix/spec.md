# 继续 NeoForge 移植修复 Spec

## Why
当前 Cardboard NeoForge 1.21.1 分支已经完成部分构建迁移，但源码仍混合 Fabric/Yarn/iCommon API 与 Mojang/NeoForge API，导致 `compileJava` 无法通过。需要基于实际编译错误逐批修复，避免继续使用未经验证的批量替换。

## What Changes
- 以 JDK 21 和当前 Gradle 配置为固定验证环境，持续运行 `compileJava`。
- 修复当前编译日志中已确认的 Fabric、iCommon、Yarn 类名和 NeoForge 1.21.1 API 不匹配。
- 消除 Bukkit API 与 Minecraft API 同名类型造成的导入歧义。
- 保留用户现有修改，不回滚无关文件。
- 在源码编译通过后执行完整打包，并确认 NeoForge 模组 JAR 产物。

## Impact
- Affected specs: NeoForge 构建、Minecraft 1.21.1 官方映射、Bukkit/CraftBukkit 兼容层。
- Affected code: `cardboard-neoforge-1.21.1/src/main/java`、`build.gradle`、NeoForge 模组入口及 Mixin/接口适配层。

## MODIFIED Requirements
### Requirement: NeoForge 1.21.1 source compatibility
源码 SHALL 使用 NeoForge 1.21.1 开发环境可解析的 Minecraft 官方类名、包名和可用 API。

#### Scenario: Compile iteration
- **WHEN** 使用 JDK 21 执行 `gradlew compileJava --no-daemon`
- **THEN** 构建 SHALL 进入 Java 编译阶段，并且每轮修复 SHALL 减少或明确剩余错误，不得以忽略编译错误替代修复。

### Requirement: Fabric and iCommon removal
生产源码 SHALL 不依赖运行时不存在的 Fabric Loader、Fabric API 或 iCommon 类型。

#### Scenario: Dependency scan
- **WHEN** 扫描 `src/main/java` 的活动导入和类型引用
- **THEN** 不得存在未由 NeoForge 构建提供的 Fabric/iCommon 依赖。

### Requirement: API name collision handling
Bukkit 与 Minecraft 同名类型 SHALL 通过单一导入或全限定名明确区分。

#### Scenario: Ambiguous type check
- **WHEN** 编译包含 `Player`、`Component`、`Objective`、`Inventory` 等同名类型的源码
- **THEN** javac SHALL 不报告 ambiguous reference 或 duplicate single-type-import。

### Requirement: Build artifact
源码编译通过后，构建 SHALL 生成可识别为 NeoForge 1.21.1 模组的 JAR，并包含正确的 `neoforge.mods.toml`。

#### Scenario: Packaging
- **WHEN** 执行 `gradlew build --no-daemon`
- **THEN** `build/libs` SHALL 生成目标 JAR，且模组元数据声明 `cardboard`、Minecraft 1.21.1 和 NeoForge 依赖。
