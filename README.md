# Qz-Miner 1.12.2 移植工程

本工程是 [Qz-Miner](../Qz-Miner)（1.7.10 / GTNH 基线，`5.5.1`）在 **Minecraft 1.12.2 + Forge 14.23.5.2864 + MCP stable 39** 上的移植产物，以 [Bandit](../Bandit)（Elytra 1.12.2 连锁挖矿模板）的构建骨架为基底。

## 构建

**前置依赖（必读）**：本工程把 [Qz-UILib-Core](../Qz-UILib-Core)（`5.0.0-beta5`）**合并进单 jar**——`build.gradle.kts` 的 `uilibCore` 直接引用同级目录构建出的 core jar（该 jar 含 `FontTextService` 止血兜底；治本 `FontResourcePreparation` 的候选回退单独不足以覆盖 `font=default` 候选为空的情况，止血必须入包，否则设置界面 `stableReplacement` 抛异常崩溃）。因此需：

1. 把两个仓库按**同级目录**摆放（`…/Qz-UILib-Core` 与 `…/Qz-Miner-1.12.2` 平级）；
2. **先构建 core**，再构建本工程。

```powershell
# 1. 先构建 Qz-UILib-Core（产出 core jar；工具链需 JDK 21）
cd ../Qz-UILib-Core
$env:JAVA_HOME = "<JDK 21 路径>"
./gradlew.bat coreLegacyJar   # 产物 build/libs/qz_uilib-5.0.0-beta5-core-java8.jar
cd ../Qz-Miner-1.12.2

# 2. 再构建本工程（Gradle 需 JDK 17+；模组字节码固定 Java 8）
$env:JAVA_HOME = "<JDK 17 路径>"
./gradlew.bat build
```

产物：`build/libs/Qz-Miner-1.12.2-5.5.1.jar`（已合并 UILib core，单 jar 部署）。

- ⚠️ **部署必须用 `reobfJar` 的正式产物**（`build` 链里的最后一步，文件名无后缀）。单独跑 `gradlew jar` 只会得到 `...-dev.jar`：那是 MCP 名、未经 SRG 重映射的开发诊断件，部署后运行时 Mixin `@Shadow` 找不到 SRG 字段（实机崩溃：`field FONT_HEIGHT was not located`）。区分方法：正式 jar 的 class 里是 `field_78288_b`，-dev jar 里是 `FONT_HEIGHT`。
- ⚠️ 本机 `JAVA_HOME` 默认指向 `zulu25`（版本串 `25-beta`），Gradle 8.9 的 Kotlin DSL 编译器解析不了该版本串会直接构建失败；构建时必须显式 `$env:JAVA_HOME` 指到 zulu17/zulu21。
- 另注意：`build.gradle.kts` 的块注释内严禁出现 KDoc 起始 token（斜杠+两星），否则 Kotlin DSL 编译器会静默丢弃其后全部脚本代码且不报错（详见文件内注释）。

- RetroFuturaGradle 固定 `1.4.9`：`2.x` 的插件类编译到 class file 69，需要 JDK 25 才能加载，本机只有 17/21。
- Qz-UILib 采用与 1.7.10 基线**同版**的 `5.0.0-beta5`，坐标 `asia.quanhuzeyu.uilib:minecraft-host:...:development-java8`。该制品不在公共 Maven 的 metadata 中，需先安装到本地仓库：

```powershell
# 解压发布页的 qz-uilib-minecraft-5.0.0-beta5-maven.zip，再把 asia/ 目录放进本地仓库
./gradlew.bat build -PuilibRepository=file:///<自己的 maven 仓 URI>
```

## 与 1.7.10 基线的对应

业务合同仍以 `../Qz-Miner/specs/` 为准（挖矿生命周期、配置、客户端接入、核心合同）；本工程只做平台 API 迁移，不改业务语义。已完成的迁移：

| 1.7.10 | 1.12.2 |
| --- | --- |
| `cpw.mods.fml.*` | `net.minecraftforge.fml.*` |
| `ServerConfigurationManager` | `PlayerList`，`respawnPlayer` → `recreatePlayerEntity`，`transferPlayerToDimension` → `changePlayerDimension` |
| `World.getBlock/getBlockMetadata/getTileEntity(int,int,int)` | `getBlockState(pos)` / `getTileEntity(pos)`，统一走 `compat.Qz112Compat` |
| `MovingObjectPosition`（`blockX/Y/Z`、`MovingObjectType`） | `RayTraceResult`（`getBlockPos()`、`Type`） |
| `Vec3` / `AxisAlignedBB` / `MathHelper` | `Vec3d` / `AxisAlignedBB`（不可变，需整体替换）/ `util.math.MathHelper` |
| `IChatComponent` / `ChatComponentText` / `StatCollector` | `ITextComponent` / `TextComponentString` / `util.text.translation.I18n` |
| `ForgeDirection`（含 `UNKNOWN`、`flag`） | `EnumFacing`（`getIndex()`、`1 << index`） |
| `Blocks.air` / `Material.air` | `Blocks.AIR` / `Material.AIR` |
| `ItemStack.stackSize`、`inventory.mainInventory[i]` | `getCount()/setCount()`、`NonNullList`（`get/set`） |
| `stack == null` 表示空手/空槽 | **`Qz112Compat.isEmptyStack(stack)`**：1.12.2 空槽是 `ItemStack.EMPTY`、`getItem()` 返回 `Items.AIR` 而非 null |
| `setInventorySlotContents(i, null)` 清空槽位 | `setInventorySlotContents(i, ItemStack.EMPTY)`：`NonNullList.set(i,null)` 会抛 NPE |
| `AxisAlignedBB.setBounds(...)` | `player.setEntityBoundingBox(new AxisAlignedBB(...))`，1.12.2 的 AABB 不可变 |
| `Block.blockRegistry` / `Item.itemRegistry` | `ForgeRegistries.BLOCKS` / `ForgeRegistries.ITEMS`，`getKey` |
| `PlayerInteractEvent.Action` 枚举 | `RightClickBlock` / `RightClickItem` / `LeftClickBlock` 子类 + `getPos()` / `getFace()` |
| `ICommand.processCommand` / `getCommandName` | `execute(server, sender, args)` / `getName()` / `getUsage()` |
| `IModGuiFactory.mainConfigGuiClass()` | `hasConfigGui()` + `createConfigGui(parent)` |
| `com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader` | MixinBooter `zone.rong.mixinbooter.IEarlyMixinLoader` |

### 空栈语义（本次新发现的崩溃级差异）

1.7.10 用 `null` 表示空手/空槽，1.12.2 改为 `ItemStack.EMPTY`，且 `getItem()` 永不返回 null。因此：

- 所有「空手 / 空槽」判断收敛到 `Qz112Compat.isEmptyStack(...)`（覆盖 `null`、`count<=0`、`Items.AIR` 三种形态），
  否则空手会被当作持有一件 air 物品，自动换位与工具收获取舍全部失真；
- 任何把 `null` 写回背包的路径必须改为 `ItemStack.EMPTY`，否则 `NonNullList` 直接抛 NPE。


## 保持不变的基线约定

- `modid = qz_miner`，`name = Qz Miner`，版本 `5.5.1`；`acceptableRemoteVersions` 仍由构建按 major.minor 生成 `NetworkVersionRange`。
- YAML 权威配置、服务端命令白名单、对象组规则、网络 discriminator/固长包、并行 Tick 协作屏障、掉落回填与事务边界均原样保留。
- 客户端 HUD / 设置页继续使用 Qz-UILib 的 Scene 框架，宿主类为 `club.heiqi.uilib.ui.host.minecraft.*`（1.12.2 制品）。

## 验证状态

已完成：

- ✅ `gradlew clean build` 通过；产物含 `mcmod.info`、`pack.mcmeta`、两套 mixin 配置、refmap、双语语言文件与 GLSL 着色器。
- ✅ Mixin refmap 解析到 `func_` 名（`drawSelectionBox`→`func_72731_b`、`onDisconnect`→`func_147231_a`、`PlayerList` 三处）；jar manifest 带 `TweakClass`/`MixinConfigs`。
- ✅ **链接校验**：750 个 class 逐个 `javap` 反汇编，对 1.12.2 编译类路径**零缺失类引用**（`jdeps` 亦无 `not found`）。
- ✅ **服务端安全性**：`MyMod`/`CommonProxy`/`Config`/`PlayerManager`/`ChainEventBusDrainer`/`ServerMainThreadDispatcher`/`ParallelTickExecutor` 常量池均不含 `net/minecraft/client`、`net/minecraftforge/client`、`org/lwjgl`；UILib 1.12.2 宿主类只被 `client` 包引用。
- ✅ 17 个网络包的 `toBytes`/`fromBytes` 与 handler 全部成对存在。
- ✅ **基线 268 个测试已全部移植并全绿**：251 个测试套件、**1519 个用例，0 失败 / 0 跳过 / 0 错误**（`gradlew clean build` 即包含）。

### 测试基础设施的移植要点

1.7.10 的测试能直接在纯 JVM 里 `new Block()` / 读 `Blocks.air`；1.12.2 不行，必须解决两件事：

- **资源**：RFG 把 MC 资源拆到 `build/resources/patchedMc`，不挂上去 `Blocks/Items/SoundType` 静态初始化就 `ExceptionInInitializerError`；
- **初始化顺序**：1.12.2 要求先 `Bootstrap.register()`，且 `Block` 构造器级联读 `SoundType → SoundEvents`。`@BeforeClass` 晚于测试类的 `static final Block` 字段，因此新增 `testsupport/MinecraftBootstrappedTest`，用**父类静态块**先于子类静态块执行的 JVM 保证来引导。

### 移植中发现的真实语义差异（非测试适配）

| 差异 | 1.7.10 | 1.12.2 | 处理 |
| --- | --- | --- | --- |
| 空手/空槽表示 | `null` | `ItemStack.EMPTY`，`getItem()` 返回 `Items.AIR` | 收敛到 `Qz112Compat.isEmptyStack` |
| 清槽写入 | `setSlot(i, null)` 合法 | `NonNullList.set(i,null)` 抛 NPE | 改 `ItemStack.EMPTY` |
| `AxisAlignedBB` | 可变，有 `setBounds` | **不可变** | 整体替换 `new AxisAlignedBB(...)` |
| `getHarvestLevel` 默认 | `0` | **`-1`**（未声明时） | 要求工具显式声明 toolClass（等级 ≥ 0）才通过采集判定 |
| `Minecraft.thePlayer/theWorld` | 字段名 | `player`/`world` | 直接改名 |
| `KeyBinding.getIsKeyPressed` | 方法名 | `isKeyDown` | 直接改名 |
| `ResourceLocation` 路径大小写 | 保留大小写 | **构造器强制转小写** | 所有 `assets/qz_uilib/**` 条目在打包时统一小写（`build.gradle.kts` 的 `stageUILibAssets` 任务）；mod 自身 lang 文件相应改名 `en_us.lang`/`zh_cn.lang`（1.12.2 惯例，对照 JEI）。core 制品的字体常量仍为混合大小写，但查找一律经小写化，无需改动 |

未验证 / 已知平台差异：

- ⚠️ 实机验证进行中：用户逐轮反馈崩溃日志。已修复两轮：① 字体资源未打进 jar（`assets/qz_uilib/**` 87 项入包）；② 字体文件名大小写——1.12.2 `ResourceLocation` 强制小写路径，混合大小写的 `NotoSansArabic.ttf` 等条目永远 404（`unifont-16.0.04.otf` 恰好全小写才先通过），已把全部资源条目打包时小写化。另注意：`build.gradle.kts` 的块注释内**严禁出现 KDoc 起始 token**（斜杠+两星），Gradle 8.9 Kotlin DSL 编译器会因此静默丢弃其后全部脚本代码且不报错（详见该文件内注释）。
- ⚠️ **GT 线缆替换（SPECIAL_GT_CABLE_REPLACE）在 1.12.2 不可用**：1.12.2 的 GTCEu 改用 `gregtech.api.pipenet` 管道网络，已不存在 1.7.10 的 `BaseMetaPipeEntity` / `MetaPipeEntity` / `MTECable` / `isConnectedAtSide(ForgeDirection)`。反射能力档案解析不到类型，`CompatAdapters.isSubModeAvailable` 返回 false，该子模式**不注册、安全跳过**，不影响其余模式。如需在 1.12.2 恢复该功能，需按 pipenet API 新写适配器与规划器，属于新功能而非移植。
- ⚠️ 六个 GT/BW/GT++ 时运 Mixin（`isNatural` 三倍掉落门）同样因目标类不存在而由 `QzMinerMixinPlugin` 跳过；GTCEu 1.12.2 的矿石掉落走标准 `getItemDropped`/`getDrops`，`general.enableUnlimitedOreFortune*` 在这条路径上无效果。
- ⚠️ 客户端预览渲染的 GL 路径按 1.7.10 基线保留（LWJGL2 / 固定管线入口，1.12.2 仍提供），shader 与 legacy 后端的实际绑定、深度档位与 HUD 渲染均未实机确认。

### 作者
- Qwen4 35B A3B（主要移植）
- DeepSeek V4.1 Flash（前期移植）
