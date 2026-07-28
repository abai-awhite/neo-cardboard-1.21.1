# Tasks
- [x] Task 1: 固定并验证构建环境
  - [x] 确认 Gradle 使用 JDK 21。
  - [x] 运行 `compileJava` 并保存当前首批错误类别。
- [x] Task 2: 修复入口和平台依赖
  - [x] 清理 NeoForge 入口中的 Fabric/iCommon 生命周期代码。
  - [x] 替换或移除生产源码中的 Fabric Loader、Fabric API 和 iCommon 引用。
- [ ] Task 3: 修复官方映射与 API 名称
  - [x] 修复 `RespawnPos`、`EntityTracker`、网络数据包等已确认不存在的类型。
  - [ ] 修复剩余 Yarn 包名和方法名。
  - [ ] 每轮仅处理可由当前 NeoForge 依赖确认的错误。
- [ ] Task 4: 消除类型歧义
  - [ ] 修复 Bukkit/Minecraft 同名导入和全限定名冲突。
  - [ ] 重新执行 `compileJava`，直到无 Java 编译错误。
- [ ] Task 5: 打包验证
  - [ ] 执行 `gradlew build --no-daemon`。
  - [ ] 检查 `build/libs` 中的 JAR 和模组元数据。
  - [ ] 记录失败时的明确阻塞原因，不伪造成功产物。

# Task Dependencies
- Task 2 depends on Task 1.
- Task 3 depends on Task 1 and Task 2.
- Task 4 depends on Task 3.
- Task 5 depends on Task 4.

- [ ] Task 6: 清理残余 Fabric 事件 API 与配置兼容层
  - [x] 用项目内最小事件容器替换 `net.fabricmc.fabric.api.event.*` 直接依赖。
  - [x] 用现有 Bukkit/YAML 配置实现替换 `me.isaiah.config.*`。

- [ ] Task 7: 继续迁移高频 NMS/Yarn 包名错误
  - [ ] 修复 `net.minecraft.screen.*`、`net.minecraft.component.*`、BossBar、Scoreboard、GameEvent、ServerResourcePack 等高频错误。
  - [ ] 每轮重新执行 `compileJava` 并记录新的真实首批错误。

- [ ] Task 8: 批量清理实体实现中的 Bukkit/NMS 同名类型冲突
  - [x] 已处理多批实体实现中的同名冲突并验证编译继续推进。
  - [ ] 继续处理 Frog、WanderingTrader、WitherSkeleton、Wolf、Panda 等下一批前排冲突。
