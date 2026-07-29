# NeoForge 1.21.1 移植交接文档

这份文档用于给下一个接手的人快速上手当前工作区。
目标不是介绍项目背景，而是说明现在做到哪里、哪些路已经验证过、接下来该怎么继续改。

## 一句话状态

- 当前目标：把 `cardboard-neoforge-1.21.1` 移植到 **NeoForge 1.21.1**，并最终编译出可用 jar。
- 当前状态：**尚未编译通过**，但迁移已经推进多轮，真实编译错误数持续下降。
- 当前工作方式：按模块批量修复前排报错，每修一批就重新跑 `compileJava`，再根据新的前排错误继续推进。

## AI 记忆

这是这一轮迁移里已经验证过、后续不要重复踩坑的结论。

- 目标不是“修几个文件”，而是完成整个 NeoForge 1.21.1 移植并产出 jar。
- 这个环境一次最多并行 4 个 agent，不能真的同时开 8 个，所以之前采用的是 **4 个一批滚动并行**。
- 最有效的推进方式不是静态猜 API，而是：
  - 看当前真实编译错误
  - 按一个子系统修一批
  - 重新运行 `./gradlew.bat compileJava --console=plain`
  - 再处理新的前排错误
- 关键技术结论：**不要依赖 Mixin 注入接口参与 `javac` 类型系统**。
  - 在当前工程里，很多写法虽然运行时可能成立，但编译期不成立。
  - 例如把 NMS 类型直接强转为自定义 bridge/interface，经常会被 `javac` 拒绝。
- 因此后续改代码时，优先选择：
  - 公开 API
  - 明确可见的 NeoForge 1.21.1 / Mojmap 类型
  - 本地已存在的 `cardboard` 目录实现作为参考

## 编译进展

这一轮迁移中，已经验证过的编译错误趋势如下：

- `1835 -> 1808 -> 1784 -> 1775 -> 1766 -> 1754 -> 1724 -> 1690`

这说明：

- 迁移方向是有效的
- 但当前仍然处于“中段”，不是收尾阶段
- 后续接手时，不要误判为只差几个小改动

## 已经做过的事情

下面这些不是计划，而是已经做过、并且在真实编译推进中产生效果的修改方向。

### 1. 基础 API 和命名迁移

- 批量把很多旧的 `BlockPos.offset(Direction)` 改成了 `relative(Direction)`。
- 迁移了一批旧的 Mojang/Fabric/Yarn 风格类名和 API 到 NeoForge 1.21.1 / Mojmap 风格。
- 已处理过的一类典型替换包括：
  - `Criteria` -> `CriteriaTriggers`
  - `EntityPredicates` -> `EntitySelector`
  - `TradeOffers` -> `VillagerTrades`
  - `Uuids` -> `UUIDUtil`
  - `StringNbtReader` -> `TagParser`
  - `MultiNoiseUtil.MultiNoiseSampler` -> `Climate.Sampler`

### 2. Bridge 强转回退

- 已经确认：很多“把 NMS 类直接 cast 成自定义接口”的写法在当前工程里不适合继续用。
- 已在关键位置移除了这类编译期强依赖，涉及方向包括：
  - `CraftItemStack`
  - `RecipeInterface`
  - `IngredientBridge`
- 处理策略是：
  - 先回退到公开 API 可表达的逻辑
  - 某些精确语义暂时弱化
  - 先让编译继续往前推进，再看是否需要补回更强行为

### 3. Screen / Container 迁移

- 已迁移一批菜单和容器相关 API 到 1.21.1 新命名。
- 已处理过的典型方向包括：
  - `containerId`
  - `incrementStateId()`
  - `setRemoteSlot(...)`
  - `setItem(...)`
  - 较新的 recipe manager 访问路径
- 已实际推进过的文件方向包括：
  - `MixinScreenHandler`
  - `MixinCraftingScreenHandler`

### 4. World / Entity 迁移

- 已经处理过一批 world/entity 层 API 迁移。
- 已动过的重要文件包括：
  - `MixinWorld`
  - `MixinServerWorld`
  - `MixinServerWorldAccess`
  - `MixinServerEntityHandler`
  - `MixinBatEntity`
  - `MixinCreeperEntity`

### 5. Component / ItemMeta 迁移

- 已经开始把 item meta / component 相关实现迁到 1.21.1 结构。
- 已处理过的文件包括：
  - `CraftMetaBanner`
  - `CraftMetaSkull`
  - `CraftMetaSuspiciousStew`
  - `CraftCriteria`
  - `CardboardEnchantment`

### 6. 接口缺口和抽象方法补齐

- 已经补过一批 1.21.1 新接口要求的方法和抽象实现。
- 重点处理过的文件包括：
  - `CraftServer`
  - `DummyGeneratorAccess`
  - `FakeWorldAccess`
  - `RandomSourceWrapper`
  - `CraftMetaBlockState`

## 已验证的经验和注意事项

### 不要再走的路线

- 不要默认旧 Fabric/Yarn 方法名还能直接用。
- 不要把“Mixin 注入了接口”当成“编译器也认这个接口”。
- 不要为了省事继续堆更多直接强转 `((SomeBridge) nmsObject)` 的写法。
- 不要按单个零散文件随机修，收益很低。

### 优先采用的路线

- 优先看当前真实编译日志，而不是靠印象猜哪里会错。
- 优先按子系统推进：
  - network/login
  - world/server
  - recipe/screen
  - item meta/component
  - registry/generics
- 优先参考本地 `cardboard/src/main/java` 里的较新实现。
- 优先使用 NeoForge 1.21.1 / Mojmap 的明确类型和方法名。

## 当前剩余主要工作

这一部分是交接重点。下面这些是目前还明显阻塞编译的大类，不是理论问题，而是接下来最该继续处理的方向。

### 1. Network / Login 迁移

当前应优先继续看：

- `MixinServerLoginNetworkHandler`
- `MixinServerPlayNetworkHandler`
- `MixinServerQueryNetworkHandler`

原因：

- 这些属于当前前排错误区
- 修完后编译器通常会继续暴露下一层 server/world 相关问题

### 2. Recipe / Ingredient 剩余迁移

当前重点文件：

- `MixinIngredient`

原因：

- 这一块和之前已经做过的 `RecipeInterface` / `IngredientBridge` 回退工作直接相关
- 需要继续坚持“不要依赖编译期不可见 bridge 强转”的原则

### 3. Server / World 剩余迁移

当前重点文件：

- `MixinMinecraftServer`
- `MixinServerWorld`
- `MixinBatEntity`

原因：

- 这是剩余高频结构性错误的集中区之一
- 很多旧命名和方法调用仍未完全对齐 1.21.1

### 4. 剩余接口缺口

当前已知还需要继续看的点：

- `CraftServer.reloadWhitelist()`
- `DummyGeneratorAccess.getFluidTicks()`
- `RandomSourceWrapper.fork()`
- `FakeWorldAccess.getLevelData()`

说明：

- 这些通常不是最终最难的问题
- 但它们会挡住编译器继续深入暴露后面的错误

### 5. 其他仍会反复出现的大类

- loot table key 处理
- spellcasting API 变化
- holder / registry 泛型变化
- 剩余 component 包迁移

## 接手时推荐顺序

如果要继续推进，建议严格按下面顺序来，而不是哪里报错就随手改哪里。

1. 先处理当前 front-line 的 `network/login`
2. 再补当前剩余的接口/抽象方法缺口
3. 再处理 `MixinMinecraftServer` 和 `MixinServerWorld`
4. 再处理 `MixinIngredient` 与 recipe 剩余迁移
5. 最后再集中收敛 component / registry / generics 余项

## 推荐工作流

后续接手者建议直接按这个流程做：

1. 进入目录：`cardboard-neoforge-1.21.1`
2. 运行编译：

```bash
./gradlew.bat compileJava --console=plain
```

3. 记录最前排报错文件
4. 只挑一个子系统修一批
5. 修完立刻重新编译
6. 不要一次性在太多体系里同时大改

## 交接提醒

- 当前项目还没有完成 NeoForge 1.21.1 移植。
- 这份文档记录的是“已经验证过有效的迁移路径”和“当前最值得继续的方向”。
- 如果后续又做了较大一批迁移，建议同步更新这份 README，避免后面的人重复走回头路。
