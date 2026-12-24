# 🏠 SelfHomeMain 家园管理插件

> **项目**：家园管理插件 · 基于 **Paper 26.2** 构建（API `io.papermc.paper:paper-api:26.2.build.121-stable`），要求 **Java 21+**。
> **构建产物**：`target/SelfHomeMain-2.2.0.0.jar`
> **说明**：本工程无 Git 历史，无法与旧版做差异比对，因此本文档以当前 `v2.2.0.0` 快照代码为准：
> [⚡ 第一部分](#-功能清单模块一览) 给出**全部功能模块的简明清单**；[🚀 第二部分](#-重点新增模块展开说明) 对**近年新增/迭代的重点模块**展开说明；文末附 [📜 变更记录](#-变更记录)。

---

## 📦 依赖

| 依赖 | 说明 |
| --- | --- |
| Paper 26.2 | 运行平台（Java 21+） |
| Vault | 金币经济 |
| PlaceholderAPI | 变量扩展（可选） |
| Multiverse-Core | 世界管理（可选） |
| FastAsyncWorldEdit | 异步整地（可选） |
| NBTAPI | NBT 操作（可选） |
| PlayerPoints | 点券经济（可选） |
| ProtocolLib | 协议操作（可选） |

## 🔨 构建

```bash
mvn clean package
```

产物位于 `target/SelfHomeMain-2.2.0.0.jar`。构建依赖 `~/.m2` 本地仓库中已有的
`io.papermc.paper:paper-api:26.2.build.121-stable`，`lib/` 下的第三方钩子 jar 与
adventure/guava 等库均已按 `system` 路径方式引入；首次联网补齐 Maven 插件后即可离线编译。

---

# ⚡ 功能清单（模块一览）

## 1.1 🔄 家园生命周期（创建 / 回家 / 删除 / 升级）

| 命令（均为 `/sh` 前缀） | 作用 |
| --- | --- |
| `create 1 / 2 / 模板名 / random` | 创建家园：1=普通生存、2=超平坦、模板名=复制模板地图、random=随机取 `config.Random` 列表 |
| `home` / `h` | 传送回自己的家园（或已加入的家园） |
| `wholeDelete` | 彻底删除家园（老用法：**必须站在自己的家园世界里**；二次确认、次数上限、60 秒冷却） |
| `delete [家园名]` | 彻底删除家园（**家园外也能执行**；不带参数=删自己的家，确认文本会带家园名） |
| `world [玩家] [世界名]` | 回城 / 跨世界传送，详见 §1.1.1 |
| `update` | 升级家园等级、扩充边界（扣金钱/点券/材料，见 `MoneyNeed/PointsNeed/ItemsNeed`） |
| `setspawn` | 设置家园边界中心点 |
| `tpset` | 设置家园世界传送点 |
| `look` | 查看当前家园信息 |
| `check` | 查询自己有权限的家园列表 |
| `visit [玩家]` | 访问自己或他人家园 |
| `admin create <玩家> <类型>` / `admin setlevel` / `admin addlevel` | OP 代建家园 / 设置或增加等级 |
| `admin resetdelete <玩家>` | 重置玩家的家园删除次数（权限 `SelfHome.Admin.ResetDelete`） |

### 1.1.1 🧭 回城指令 `/sh world`（通俗说明）

**什么时候用**：进家园之后想回主城，但服务器没装 EssentialsX，而 `/spawn`、`/back` 都是 EssentialsX 提供的，原版并没有，人就困在家园世界里了。这时用 `/sh world` 回主世界。

**四种写法**

| 你要做什么 | 输入 |
| --- | --- |
| 自己回主世界 | `/sh world` |
| 自己去下界 / 末地 | `/sh world nether`、`/sh world end` |
| 把某个人传回主世界 | `/sh world AIERMIN` |
| 把某个人传到指定世界 | `/sh world AIERMIN scsj` |

- 第一个参数**先当玩家名解析**：能匹配到在线玩家，就是"传这个人"；匹配不到，才当作世界名。
- 玩家可以**省略参数**，默认就是"自己 + 主世界"。
- 控制台**必须带玩家名**：后台没有身体，不指定就不知道传谁，会提示 `后台执行请指定玩家`。

**世界名支持别名**（大小写不敏感）

| 你写的 | 实际去的世界 |
| --- | --- |
| `overworld` / `main` / `主世界` / `主城` | 配置里的 `Spawn` 世界（默认 `world`） |
| `nether` / `地狱` / `下界` | 名字里带 `nether` 的世界 |
| `end` / `末地` | 名字里带 `end` 的世界 |
| 其它 | 直接按 Bukkit 世界名查 |

**权限怎么给**

| 情况 | 需要的权限 |
| --- | --- |
| `config.yml` 里 `Permission.CommandUser: true` | 所有人都能用，不需要额外节点（推荐） |
| 想单独控制 | `SelfHome.World` 或 `SelfHome.command.user` |
| 想把**别人**传走 | OP，或 `SelfHome.Admin.World` |

`Permission.CommandUser` 与 `Visit`、`Create-1` 等开关放在 `config.yml` 的 `Permission` 段。

**三点注意**

1. 传的是**目标世界的出生点**，不是"上一次站的位置"，所以它不能替代 `/back`；
2. 和 `/sh home` 方向相反：`home` 回家园，`world` 回主世界，别记反；
3. 家园里有人在时，`/sh world` 只把指定的人传走，不影响世界本身。

## 1.2 🔐 权限协作与访问管理

- `invite` / `kick` / `accept` / `quit`：家园**管理员**（OP，上限 `MaxOP`）邀请 / 踢出 / 接受 / 退出；
- `add` / `remove`：**信任成员**管理（上限 `MaxJoin`）；
- `deny` / `unDeny`：家园**黑名单**管理；
- `public`：开关陌生人访问；`MaxLevel` 等级上限、`MaxDelete` 删除次数上限。

## 1.3 🌤 家园世界内开关与玩法设置

- `pvp` / `drop` / `pickup`：切换世界 PVP、丢弃、拾取权限；
- `mobspawn`：开关刷怪（**持久化到家园元数据**，见 §2.6）；
- `gamerule <规则> [值]`：家园级游戏规则（死亡不掉落、防爆、刷怪、火焰蔓延），仅家园主人可改，详见 §1.3.1；
- `day` / `night` / `sun` / `rain`：切换白天黑夜 / 晴天雨天；
- `locktime` / `lockweather`：锁定当前时间 / 天气；
- `gamemode Easy/Hard/Peaceful`：切换家园难度；
- `nether` / `end`：传送到**公共地狱 / 末地**（`EnableNetherTeleport/EnableEndTeleport` + 指定世界名与规则）；
- `togglecc`：切换家园边界粒子/显示隐藏；
- `flower` / `popularity`：赠送鲜花、设置人气（`flower set`、`popularity set`，OP）；
- `gift open/send/send all/inv`：家园收件箱与物品赠送系统；
- `icon` / `lnfo`：自定义访问列表 GUI 的头像图标与标语文本。

### 1.3.1 🎛 家园规则 `/sh gamerule`（通俗说明）

**能改什么**：下面 5 条规则可以**按家园单独设**，其它 gamerule 仍然只能改全局 `config.yml`。

| 规则 ID | 作用 | 取值 |
| --- | --- | --- |
| `keep_inventory` | 死亡不掉落 | true / false |
| `mob_griefing` | 生物破坏方块（苦力怕炸地形等） | true / false |
| `spawn_mobs` | 自然生成动物 | true / false |
| `spawn_monsters` | 自然生成怪物 | true / false |
| `fire_spread_radius_around_player` | 火焰蔓延半径（0 = 不蔓延） | 0 ~ 128 |

**怎么用**

| 命令 | 效果 |
| --- | --- |
| `/sh gamerule` | 列出 5 条当前值，并标注"跟随全局"还是"家园自定义" |
| `/sh gamerule keep_inventory` | 只看这一条 |
| `/sh gamerule keep_inventory false` | 改成 false |
| `/sh gamerule keep_inventory reset` | 取消自定义，恢复跟随全局 |

**谁能改**：家园主人（世界名与本人名字一致）或 OP；其它人执行会被拒绝。

**默认值从哪来**：没设过自定义时，取 `config.yml` 的 `KeepInventory` / `mobGriefing` / `doMobSpawning` / `doFireTick`。

**什么时候生效**：设置后立刻作用在当前世界，并写入家园元数据（单服存 `<家园>.yml` 的 `GameRules` 键，跨服存 MySQL 的 `GameRules` 列）。之后**进家、重启加载世界**都会自动重放，不会因为重启丢失。

**两条兼容说明**

1. 26.2 把 gamerule 改名了（`keepInventory` → `keep_inventory`、`doFireTick` → `fire_spread_radius_around_player`、`doMobSpawning` → `spawn_mobs`/`spawn_monsters`）。插件现在**先写新 ID，失败再退回旧名**，同一份 jar 在 1.20 与 26.2 都能用。
2. 老的 `/sh mobspawn` 仍然有效，它写的是 `MobSpawn` 字段；若同一家园用 `/sh gamerule spawn_mobs` 设过自定义值，则**以 gamerule 为准**。

## 1.4 🖥 GUI 菜单系统

- `/sh open`（或 `/sh menu`）打开主界面，子界面：`main / create / check / manage / manage2 / visit / invite / trust / deny`，`/sh close` 关闭；
- 对应 `com.GUI` 下 MainGui / CreateGui / VisitGui / ManageGui / ManageGui2 / CheckGui / InviteGui / TrustGui / DenyGui / GiftGui；
- 界面内容**完全 yml 可定制**：旧式配置 `GUI.yml`，新式模板见 §2.1。

## 1.5 🛡 家园保护与资源上限治理（`com/Listeners/*`）

- 基础保护：防爆、禁刷怪、防火灾蔓延、防作物踩踏/耕地保护、物品展示框与盔甲架交互保护、实体交互保护、传送门创建禁用（`DisablePortalCreate`）、出生点虚空防掉落（`EnableSpawnProtection`）；
- 放置保护：家园中心特定方块禁放（`ProhibitPlaceInCenter`）、高度限制（`EnableHeightLimit/MaxHeight`）、无权限家园内黑名单物品禁用（`BlackItems`）；
- 方块/实体上限：全局 `MaxTiles/UnLoadTiles/DeleteItems/DeleteEntities/WhiteEntities/ArmorStand`、`CustomTileMax+TileList`、`CustomEntityMax+EntityList`（周期检测 `CheckEntityInterval/CheckTime`）、超限自动卸载/清理；
- 出界处理：`WorldBoard` 初始边界、`UpdateRadius` 升级半径、`EnableMoveListener` 缓慢/失明 BUFF、`EnableAdventureMode` 冒险模式、`PlayerMoveOverBorderHit` 击退、`BorderCommand` 越界指令、`CustomBorder` 外部边界插件适配。

## 1.6 🤖 自动维护任务

- 自动保存地图（`SaveTime`，可跳过 `UnAutoSaveWorlds`）；
- 自动备份（`AutoBackup`，`NoBackup` 天数内未访问不备份，`CustomBackupLocation` 自定义路径）；
- 优化卸载（`OptimizeType`=卸载世界/区块 + `OptimizeTime` + `UnOptimizeWorlds` 白名单）；
- 家园健康度定期巡检（实体/Tile/掉落物，`CheckTime`）；
- 在线世界占用统计 Top（`EnableTilesAndChunksAndDropItemsStatisticsTop` + 每 Tick 权重 + 定时播报）；
- 时间同步（`EnableAsnycTime/AsyncTimeWorld`）与季节兼容（`RealisticSeasons`）；
- 玩家死亡自动在家园复活（`EnableAutoRespawnInHome`）、进服默认世界（`NormalJoinWorld`）、家园聊天前缀（`EnableChatPrefix`）。

## 1.7 ☁️ 数据与跨服同步

- 存储：MySQL（HikariCP 连接池，可配超时/空闲/池大小）或本地 yml；表 `SelfHomeMain_Users`、`SelfHomeMain_Servers`；
- BC 同步：`BungeeCord: true` 启用，跨服读同一数据库；`Server` 区分不同子服；
- 均衡负载：`AutoReCreateInLowerLagHome` + `DecideBy(Player/TPS)` 在低负载服建房；`AutoMoveWorldFilesToOther` / `MoveWorldAfterUnLoad` 跨服转移家园存档；
- 数据迁移：`admin export/import`（DB ↔ 本地磁盘）、`admin pwp`（外部 PWP 数据导入）；
- 单机辅助：`log.yml` 记录删除次数（`DeleteTimes`）、ID 分配（`NowID/MaxID`）。

## 1.8 📣 PlaceholderAPI 与聊天前缀

- 内置大扩展 `%SelfHome_...%`：总家园数、在线加载世界数、家园等级/类型/半径/PVP/丢弃/拾取/公开、成员/管理员/信任/黑名单列表、鲜花数/人气/热度指数、所需升级金币/点券/材料与中文名、`<Name>` 按家园动态替换的访问列表变量等；
- `EnableChatPrefix`：不支持 PAPI 的聊天环境下自动在玩家发言前缀拼接家园信息。

## 1.9 🧩 第三方兼容与外围能力

- Vault（金币）、PlayerPoints（点券）、Multiverse-Core（`MultiverseCoreCompability` 世界管理注册/移除）、FastAsyncWorldEdit（`FaweSwitch` 异步整地）、NBTAPI/ProtocolLib、RealisticSeasons、ItemsAdder / CraftEngine 材质；
- 多语言：`Language/Chinese / Chinese_TW / English`（`Language` 配置切换）；
- `config.yml Version 2.1` + `ConfigUpdate` 启动自动升级旧配置；
- 版本检测（`CheckUpdate`）、bStats 统计、spark 内置。

## 1.10 👑 OP 运维指令

`unload`、`forcedelete <世界>`、`mobs`（实体清单）、`nbt`（方块调试）、`item`（查手持物品 Type）、`dimension`（维度列表）、`admin setspawn / load / tp`、`admin clearout <天数>`（清理 N 天未上线家园）、`addblocklimit / setblocklimit / delblocklimit`（家园级自定义 Tile 上限）。

---

# 🚀 重点新增模块展开说明

## 2.1 🎛 模板化 GUI 体系（M4：静态模板 + 动态列表引擎，一页一文件）

这是近期重构的重头模块，目的：让全部 GUI **不再写死布局，全部由 yml 模板驱动**，改配置后 `/sh reload` 即生效。

**文件构成**

- 模板页：`resources/menus/*.yml`（Main / Create / Visit / Manage / Manage2 / Check / Invite / Trust / Deny 等，每页一个文件，布局内注明 `M4c`）；
- 引擎代码：`com/GUI/template/TemplateGui`（静态页）、`TemplateDynamic`（动态列表页）、`TemplateGuiManager`（打开/命令路由）、`TemplateGuiListener`（点击处理）、`TemplateItemResolver`（材质解析）、`TemplateMenusLoader`（加载/合并）；
- 老式全局配置 `GUI.yml` 继续作为兼容层与默认项来源。

**静态页（TemplateGui）写法**

- `Title` / `Size` + `Layout` 每行 9 格字符串：`P`=背景板、字母=按钮、`0`/空格=空位；
- `Buttons.<字母>`：`Material`（原版、`WOOL:5` 数据值、`itemsadder:xxx`、`craftengine` 等，前缀在 GUI.yml 注册）、`CustomName/Lores`（`&` 颜色符，支持 `%SelfHome_...%` 与 PlaceholderAPI）、`LeftInTo/RightInTo` 点击执行指令、`KeepOpen` 点击后是否保持打开；
- 示例按钮即主界面 A~E：回家 / 查询 / 创建 / 管理 / 访问 / 关闭。

**动态列表页（TemplateDynamic，注释标记 M4b）**

- 针对 Visit / Check / Invite / Trust / Deny 这类"运行时生成列表"的页面，过去无法套用静态 Layout，现在支持：
  - `Layout` 中 `ListChar`（默认 `#`）标出列表占位区，按行序逐格填充列表项；
  - 每页容量 = 占位符数量，超出**自动分页**；
  - 分页按钮 = 布局内某按钮配置 `PageAction: NEXT / PREV`；
  - 列表项图标/名称/Lore/点击指令可在页面 `List` 段覆盖，缺省沿用各 Kind 的原生外观与命令语义；
  - 数据源语义保持原版：Visit=公开/本服家园按人气+花朵排序；Check=自己有权限的家园；Invite/Trust/Deny=在线玩家列表。

**命令入口**

- `/sh open [main|create|visit|manage|manage2|check|invite|trust|deny]`、`/sh close`；命令层先交 `TemplateGuiManager.tryOpenCommand` 路由，命中模板页则按模板渲染。

## 2.2 🗑 家园世界安全删除 / 残留重建（含删除次数与重置）

针对"家园文件夹删不干净 / 同名残留导致重建失败"的问题，删除与重建两条链路都做了强化：

- **二次确认**：`EnableConfirmDelete` 开启后删除需确认（`wholeDelete` 记录待确认玩家）；单次删除 60 秒冷却（1200 tick），冷却期间拒绝再次删除；
- **删除次数**：`log.yml` 的 `DeleteTimes` 按玩家累计删除次数，达到 `MaxDelete`（默认 3）拒绝并提示 `MaxDeleteLanguage`；新增 OP 指令 `/sh admin resetdelete <玩家>`（权限 `SelfHome.Admin.ResetDelete`）可将指定玩家的删除次数清零，语言文案 `ResetDeleteUsage/Success/NotFound/SaveFailed`；
- **安全卸载**：删除时先把仍在世界内玩家传送到 `Spawn` 配置世界 → `unloadWorld`（保存）→ Multiverse 注销世界；
- **文件夹重试删除（统一目录候选集）**：卸载后由 `Util.scheduleDeleteHomeWorld(name, world)` 启动定时任务，每 20 tick（约 1 秒）重试删除，**最多 30 次**；候选目录全部消失即视为成功并自动取消，超时仍存在则控制台输出告警 `[SelfHomeMain] 家园世界文件夹删除失败,请手动删除: <路径>`，避免留下孤儿文件夹。删除目标是 `Util.getHomeWorldFolderCandidates(name, world)` 返回的候选集合：真实目录优先、各历史版本布局兜底（详见文末变更记录）；
- **重建前残留清理**：`create` / `admin create` 时若同名旧档仍残留（世界未加载），先经 `Util.deleteHomeWorldFolderSync(name)` 按同一候选集同步删除，全部清除后才执行 `Bukkit.createWorld`；删除失败则提示"旧的家园存档未能删除,请重启服务器后再试一次"并中止建房，杜绝新世界被旧数据污染（Paper 26.2 下主要命中 `<主世界>/dimensions/minecraft/` 路径）。

## 2.3 🌍 家园世界生成增强：自定义种子 / 模板地图 / 出生点覆盖

- **自定义种子**：`config.Seed != 0` 时，创建生存/超平坦家园会 `WorldCreator.seed()` 写入该种子（所有家园同种子）；新增 `/sh seed` 查看当前世界种子（文案 `LookSeed`）；
- **两种原生类型**：`/sh create 1` = `WorldType.NORMAL`、`/sh create 2` = `WorldType.FLAT`，均受 `generateStructures` 开关控制；
- **模板类型家园**：`/sh create <模板名>` 会从 `worldFinal + 模板名` 模板目录整体 `copyDir` 复制为玩家家园存档再加载；模板不存在提示 `WorldFileNotExist`；
- **随机模板**：`config.Random` 配置模板列表，`/sh create random` 随机挑一个创建（`Permission.Create-random` / `SelfHome.Create.*` 控制）；
- **模板出生点覆盖**：`config.TemplateSpawn.<模板名>` 可指定固定出生点（X/Y/Z/Yaw/Pitch），创建后经 `configureTemplateSpawn` 应用，未配置则沿用模板 `level.dat` 出生点（示例：`sky_blokc_mb1` 固定出生在 `0.5 / -59 / 0.5`）。

## 2.4 💐 家园互动与热度：鲜花 / 人气 / 礼物 / 头像标语

- 鲜花与人气：每日送花上限 `MaxFlowers`（可用额外权限 `SelfHome.Flowers.<数字>` 扩容），送花与综合权重 `PopularityAdd/FlowerAdd` 共同影响家园热度；
- 礼物系统：`gift open`（打开家园收件箱）、`gift send <玩家>/<all>`（赠送手上物品）、`gift inv <玩家>`（OP 代开），数据存 `gifts` 字段；
- 访问页形象：`icon`（手持物品×1 设为列表头像）、`lnfo`（自定义标语，彩色符号+逗号换行）；
- 访问列表展示范围 `VisitGuiShowAll`：`ALL`/`Public` 跨服全显示、`Load` 单服仅显示已加载家园；
- GUI.yml 提供统一访问项 Lore 模板与 `%SelfHome_World_*_<Name>%` 系列变量。

## 2.5 📊 自定义方块/实体上限与卡服治理

- **家园级 Tile 上限**：全局 `CustomTileMax + TileList`（`chunk|命名空间:TILE|数量` 或 `world|...` 按区块/全世界计），配合 `EnableClearExtraBlocks` 超出即清多余方块；OP 可用 `addblocklimit / setblocklimit / delblocklimit` 对单个家园动态加减自定义限制，数据存 `limitblock`；
- **实体上限**：`CustomEntityMax + EntityList`（如 `ZOMBIE|8`，动物归 `Animals`），周期检测 `CheckEntityInterval`；
- **家园整体健康阈值**：`MaxTiles/UnLoadTiles` 超限卸载、`DeleteItems/DeleteEntities` 清理、`WhiteEntities` 豁免、`ArmorStand` 盔甲架数量限制（-1 关闭）；
- 配合 `EnableTilesAndChunksAndDropItemsStatisticsTop` 定期播报各世界 Tiles/区块/实体/掉落物每 Tick 耗时 TopN，便于定位卡服来源。

## 2.6 ♻️ 家园重置 reset / per-player 等级上限 / 刷怪开关持久化

> 原为设计定稿（WarZRealms 缺失功能比对中 1/7/9 项），现**已全部实施为实际代码**并保持数据零迁移成本；PAPI 满级判断同步动态化。

**背景与目的**：`reset` 的根本目的是在**保留原有成员、怪物生成设定、天气时间设定**的前提下重建玩家世界（清建筑/刷新地貌与容器）。

**关键结论（源码核实）**

- 刷怪开关命令 `/sh mobspawn` **已存在**（`CommandListener` MobSpawn 分支），但**不持久化**：`PlayerTeleportListener` 每次传送进家园都按 `config doMobSpawning` 覆盖 → 第 9 项实为"补持久化 + 修覆盖"；
- **等级已有数字权限 `SelfHome.Level.<i>`**（建家 `CommandListener`、进家 `PlayerTeleportListener` 均按它抬级），但 `update` 上限仍只读全局 `config MaxLevel`，且三处遍历逻辑互相重复 → 第 7 项为"统一成工具函数 + update 挂钩"，不新增权限名；
- 物理边界 = `WorldBoard + (level-1) × UpdateRadius`（`WBControl` 仅视觉虚线，不强制），等级档即半径档；
- 时间锁：3 秒守护 task（`init`）按 `locktime + time` 恢复；天气锁：`WeatherChangeListener` 拦截变化（`lockweather=true` 恒保持当前雨晴），但**当前雨/晴瞬态无持久化**。

**已确认决策**

1. reset 跨服语义与 `create` 一致：仅在世界所在服本地执行（执行者须站在家内；`admin reset` 对不在本服的家提示）；
2. 独立 `ResetCooldown`（秒）；`ResetCostMoney`（0 免费 / >0 收费），并加**权限豁免 `SelfHome.Reset.Free`**；
3. **天气瞬态快照：做**（新增 `storm`/`thundering` 存储）；
4. 第 7 项**不实现 `MaxRealms`**（多家园为独立架构级事项）与独立 `MaxRadius` 权限。

**reset 保留 vs 清除**

| 类别 | 内容 | 机制 |
| --- | --- | --- |
| 保留 | `Members/OP/Denys/Public/LimitBlock/Level/flowers/popularity/gifts/advertisement/icon/pvp/pickup/drop/X/Y/Z` | 元数据（yml/MySQL 行）不删，自动保留 |
| 保留 | 怪物生成 `MobSpawn`（新字段） | 重建后 apply gamerule，空值回退 config |
| 保留 | 时间 `locktime + time` | 元数据保留；重建结束主动 `setTime` 一次，守护 task 持续兜底 |
| 保留 | 天气 `lockweather` + 瞬态 `storm/thundering`（新字段） | 删除前快照 → 重建后 `setStorm/setThundering`，`lockweather` 拦截后续变化 |
| 清除 | 世界文件夹全部内容（建筑/方块/实体/容器/旧 level.dat 天气） | 删文件夹重建 |
| 重新生成 | 模板地貌 / 模板出生点 / config 默认 gamerule、难度、刷怪上限 | 复用 create 模板链路 |

**数据 schema 变更**（MySQL 新列 + 单服 yml 键 + `Home` API）：`MobSpawn`、`storm`、`thundering`（均默认空=未自定义）；`Home` 增加对应 get/set（沿用现有 MySQL/yml 双写样板）。

**config / lang 新增**：`ResetCooldown`、`ResetCostMoney`、`EnableResetConfirm`、`Permission.Reset`、`SelfHome.Reset.Free`；语言键 `ResetSuccess/ResetConfirm/ResetCooldown/NotEnoughMoneyReset/AdminResetSuccess/ResetNotIsMyHome/ResetHomeNotOnThisServer`。

**reset 主流程**：owner/admin 校验 → 加入 `create_list_home` 防并发 → 二次确认 → 冷却 → 收费（含豁免）→ 世界状态快照（`MobSpawn` 未自定义时落当前值；`storm`/`thundering`）→ 家内成员传送回 Spawn → `unloadWorld` → `scheduleDeleteHomeWorld` 删文件夹 → `Util.createHomeWorld`（按元数据 `template` 重建，老档回退默认模板）→ 重放 `Level`+物理边界、`MobSpawn`、时间、天气 → 移除并发标记 → owner 传送回新家。实施前置：把 create 的"模板→建世界→配置→初始等级"段抽取为 `Util.createHomeWorld` 供 create/reset 共用。

**第 7 项（per-player 等级上限）**：新增 `Util.getPlayerMaxLevel(p)`（OP→config MaxLevel；否则倒序命中 `SelfHome.Level.<i>`，无权限→1）；替换 bungee/单服 `update` 上限判断、建家/进家两处重复内联遍历；`PlaceHolder/API` 满级判断与 `%SelfHome_MaxLevel%` 改按玩家档位。`admin addlevel/setlevel` 不受玩家权限档钳制。权限回收后**封顶不降级**（避免建筑被推出边界）。

**第 9 项（刷怪开关持久化）**：MySQL 新列 `MobSpawn` + yml 键；`MobSpawn` 命令切换后写元数据；`PlayerTeleportListener` 中 `doMobSpawning` 改为"读元数据，空值回退 config"，与 reset/create 收口为 `Util.applyHomeMobSpawn(world, homeName)`。世界级语义（owner 设定全成员/游客共享）；跨服靠"每次进家必应用存储值"天然收敛。

**实施落点（已完成）**

- #9（刷怪开关持久化）：MySQL 表尾新增 `MobSpawn/storm/thundering` 三列（建表语句+`initHome` 启动迁移+全列 INSERT 扩到 26 位）+ 新 add/get/set 方法；`Util` 新增 `applyHomeMobSpawn/setHomeMobSpawn/snapshotHomeWeather/applyHomeWeather`（bungee→MySQL，单服→`<家>.yml` 键，空值回退 config）；`/sh mobspawn` 切换后写元数据；传送监听 `doMobSpawning` 改为按家园存储值应用；
- #7（per-player 等级上限）：`Util.getHomeStartLevel(p)`（初始档=最高 `SelfHome.Level.<i>`，无权限=1，OP 不自动抬）与 `Util.getPlayerMaxLevel(p)`（升级上限=最高权限档，无权限/OP=config MaxLevel，向后兼容）；bungee/单服 `update` 上限、建家两处初始等级、进家抬级、PAPI 5+5 处满级判断与 `%SelfHome_MaxLevel%` 全部统一调用；
- #1 reset：`/sh reset`（owner+确认+冷却+`ResetCostMoney` 收费与 `SelfHome.Reset.Free` 豁免）与 `/sh admin reset <家园>`；`doHomeReset` 流程＝快照(MobSpawn/雨雷) → 家内玩家传送出 → unload+Multiverse 注销 → `Util.scheduleDeleteHomeWorld` 新增带回调重载 → `createHomeWorldForReset` 重建(1/2/模板三型，复用 `configureTemplateSpawn/configureMultiverseWorld`) → 后置配置重放 gamerule/MobSpawn/天气/时间锁并按元数据保留等级成员；config 新增 `EnableConfirmReset/ResetCooldown/ResetCostMoney`，四语言包新增 9 个 reset 键。

**未做 / 需注意**

- reset 的地貌类型取自 `config NormalType`（不记录每家园历史模板），等级保留、成员/经营数据/坐标全随元数据自动保留；
- MySQL 新增列需 `initHome` 在旧库执行一次 ALTER（已含），运行日志如出现 "Unknown column" 需重启一次或手动 `ALTER` 一次即可；
- 代码已在本机 Maven 3.9.16 完成 `mvn clean package`（JDK 25 编译，source/target 21）验证通过；建议在上线服务器（Java 21+ 运行环境）再回归 create/wholeDelete/reset/进家。

---

# 📜 变更记录

## 2026-12-24 · 家园出生点安全修复：首次进家虚空/岩石层 + 1.16/26.x 高度兼容 + 危险方块名单

**背景**：1.16 客户端首次进入家园时出现虚空卡死；排查发现三处问题叠加——

1. 家园名单 `Variable.list_home` 每 5 秒才从 playerdata 刷新一次，新建家园后首次传送时保护判定不到新家 → 防虚空/规则应用整段跳过；
2. 旧 `TeleportHomeProtectListener` 未 clone `event.getTo()`，向下扫描时把目标 Y 一路改到 0，玻璃被垫在世界底部；且只认 `Material.AIR`，1.16 的 `VOID_AIR`/`CAVE_AIR` 被误判成实心方块；
3. 出生点直接取 `getHighestBlockAt` 结果，未校验高度范围与实心方块，1.16 上还可能触发不存在的方法 `getMinHeight/getMaxHeight`，导致首次进家掉虚空或卡在基岩/岩石层内部。

**改动清单**

| 位置 | 改动 |
| --- | --- |
| `com/Util/Util.java` | 新增 `registerHome`/`isHomeWorld`（建家后即时登记 + 单服兜底查 playerdata）；新增 `getWorldMinYCompat`/`getWorldMaxYCompat`（1.16 兜底 0~256，1.17+ 取真实高度）；重写 `ensureSafeHomeLocation`：统一最终验收闸门 + 候选顺序（本柱就近 → 近邻柱半径 1~3 → 世界出生点 → 垫玻璃），合并实心/危险方块判定；`getNotAir` 不再为空实现；新增 `teleportHomeSafely` |
| `com/Listeners/TeleportHomeProtectListener.java` | 重写为传送执行前修正落点（`event.setTo`），不再篡改原对象、不再垫到 y=0；支持 `VOID_AIR/CAVE_AIR`，仅在真正垫平台时提示 |
| `com/Listeners/WorldLoadListener.java` | 出生点改由 `ensureSafeHomeLocation` 校验后写回，兼容 1.16 高度范围 |
| `com/Listeners/PlayerTeleportListener.java` | 家园判定改用 `Util.isHomeWorld` |
| `com/Listeners/PlayerRespawnListener.java` | 自动重生回家前先做落点安全校验 |
| `com/SelfHome/CommandListener.java` | 建家/`admin create`/`reset` 后即时登记；创建后的出生点先校验再写入存档；所有进家传送（创建、`/sh h`、管理员传送等）统一走 `teleportHomeSafely`；模板出生点高度判断兼容 1.16；建家后只保留一次安全传送 |
| `com/SelfHome/Main.java` | 启动与重载配置时刷新危险方块缓存 |
| `src/main/resources/config.yml` | 新增 `SpawnHazardBlocks`（默认拦截 `LAVA/MAGMA_BLOCK/FIRE/SOUL_FIRE/CACTUS/WATER`；键缺失或填 `default` 用内置默认，显式 `[]` 表示不拦；`/sh reload` 生效） |

## 2026-10-23 · 家园级 gamerule：`/sh gamerule` + 26.2 改名兼容 + 加载时重放

**背景**：用户实测"家园里 keepInventory 没生效、书掉出来了"。排查发现三件事叠加——

1. `PlayerTeleportListener` 里整段 gamerule 设置被 `CheckIsHome(...)` 包着，而旧版 `CheckIsHome` 大小写敏感（`AIERMIN` vs `selfhomeworld/aiermin`），判断失败 → **keepInventory / mobGriefing / doFireTick 全部跳过**；
2. 规则只在"创建家园"和"传送进家园"两个时机写，重启后玩家直接登录在原世界（登录不触发传送事件）→ 永远不会被修正；
3. 26.2 把 gamerule 改名（`doFireTick`、`doMobSpawning` 已不存在），插件里仍在用旧名 → 相关功能实际是空操作。

**改动清单**

| 位置 | 改动 |
| --- | --- |
| `com/Util/Util.java` | 新增 `HOME_GAMERULES` 白名单（id / 旧名 / 类型 / config 键）、`findHomeGameRule`、`setGameRuleCompat` / `getGameRuleCompat`（新 ID 优先、失败退回旧名）、`defaultHomeGameRule`、`serializeHomeRules` / `parseHomeRules`、`getHomeGameRule` / `setHomeGameRule`、`applyHomeGameRules` |
| 同上 | `readHomeField` / `writeHomeField` 增加 `GameRules` 分支；`applyHomeMobSpawn` 改为兼容新旧 ID（同时写 `spawn_mobs` / `spawn_monsters`） |
| `com/Util/MySQL.java` | 新增 `addGameRulesColumn` / `getGameRules` / `setGameRules`（TEXT 列，列名 `GameRules`）；`initHome` 启动时自动 ALTER |
| `com/Listeners/PlayerTeleportListener.java` | 整段硬编码 gamerule 替换为 `applyHomeGameRules(world, homeName)` |
| `com/Listeners/WorldLoadListener.java` | 世界加载（含重启）时也调用 `applyHomeGameRules`，解决"登录不触发传送导致规则丢失" |
| `com/SelfHome/CommandListener.java` | 创建家园、`/sh reset` 后的规则设置统一收口；新增 `/sh gamerule [规则] [值\|reset]`（owner/OP 可改，默认跟随全局）；`/sh mobspawn` 改用兼容读写；Tab 补全加入 `gamerule` |

**行为对照**

| 场景 | 修复前 | 修复后 |
| --- | --- | --- |
| 重启后直接登录家园 | gamerule 保持磁盘旧值（可能是 false） | 世界加载即按家园自定义/config 重放 |
| 家园里想单独关掉死亡掉落 | 只能改全局 config，影响所有家园 | `/sh gamerule keep_inventory false` |
| 26.2 上 `/sh mobspawn` | 写 `doMobSpawning`，规则不存在 → 无效 | 写 `spawn_mobs` + `spawn_monsters`，新旧版本都生效 |
| 火焰蔓延开关 | `doFireTick` 在 26.2 不存在 | 自动映射到 `fire_spread_radius_around_player`（0 / 128） |

## 2026-10-23 · 新增 `/sh delete` 与回城指令 `/sh world`（含 26.2 大小写修复）

**背景**：两个实际遇到的问题——

1. `/sh wholeDelete` 要求站在家园里才能删，而 Paper 26.2 会把世界名小写化（`selfhomeworld/aiermin`），代码里的 `replace("SelfHomeWorld/")` 剥不掉前缀，`CheckIsHome` 又区分大小写，导致"站在自己家里也被判定不是家园"；家园一旦损坏（世界目录丢失）就永远删不掉。
2. 服务器没装 EssentialsX，`/spawn`、`/back` 都不存在，玩家进了家园世界出不来。

**改动清单**

| 位置 | 改动 |
| --- | --- |
| `com/Util/Util.java` | 新增 `stripHomePrefix`（忽略大小写剥前缀、去命名空间、转小写）、`homeNameOf(World)`、`findHomeDataFile`（按名找 playerdata 记录，忽略大小写）；`CheckIsHome` 改为忽略大小写遍历 |
| `com/SelfHome/CommandListener.java` | 新增 `deleteHome(sender, homeName, actorName, requireInside)` 公用方法；`wholeDelete` 改为调用它（保留"必须在家园内"的旧语义）；新增 `/sh delete [家园名]`，家园外可执行、无参数默认删自己；控制台分支跳过二次确认；确认状态 key 升级为 `玩家\|家园`，确认文本带家园名 |
| 同上 | 新增 `resolveWorldByName` / `doWorldTeleport` 与 `/sh world [玩家] [世界名]`；Tab 补全加入 `delete`、`world`；顺带修复 `waitDeleteconfirm`/`Deletecooldown` 用错对象、`AfterDeleteDispathCommand` 读错配置键 |
| `Language/*.yml` | `ConfirmDelete` 加 `<Home>` 占位；新增 `WorldTeleportSuccess`、`WorldTeleportNoPlayer` |

**行为对照**

| 场景 | 修复前 | 修复后 |
| --- | --- | --- |
| 站在自己家园里 `/sh wholeDelete` | 26.2 下被判"当前世界不是家园"，删不掉 | 正常删除 |
| 在家园外想删自己的家 | 必须先 `/sh home` 进去（世界损坏时进不去） | `/sh delete` 直接删 |
| 玩家困在家园世界 | 没有 `/spawn`、`/back`，只能等管理员 | `/sh world` 回主世界 |
| 控制台删除损坏的家园 | `admin reset` 受大小写影响失败 | `sh delete <家园名>` 直接删 |

## 2026-09-08 · Paper 26.2 新存档格式：家园目录删除与重建残留修复

**背景**：Paper 26.2 采用新存档布局，`Bukkit.createWorld("SelfHomeWorld/<玩家>")` 会把存档写到
`<主世界目录>/dimensions/minecraft/SelfHomeWorld/<玩家>`，而不是老布局的 `服务器目录/SelfHomeWorld/<玩家>`。
旧删除逻辑按老布局推导目录，导致 `wholeDelete / forcedelete / admin clearout` 卸载后删不到真实目录、残档遗留；
残留目录随后被 `createWorld` 当作已有世界重新加载 → "删家后重建仍是旧档（种子不变）"。

**改动清单**

| 位置 | 改动 |
| --- | --- |
| `com/Util/Util.java` | 新增 `getHomeWorldFolderCandidates(name, world)`：返回"候选目录集合" —— ①卸载前捕获的 `world.getWorldFolder()` 真实目录；②新布局 `<主世界>/dimensions/minecraft/<前缀><玩家>`；③老布局 `<根>/<前缀><玩家>`（无前缀 fork 端即根目录直存）；④经典布局 `world/<玩家>`。每个候选删除前校验：目录末段 == 家园名，且不是世界容器/主世界目录本身，防误删。 |
| `com/Util/Util.java` | 新增 `scheduleDeleteHomeWorld(name, world)`：卸载后每 20 tick 重试删除全部候选（沿用 30 次上限与失败告警），候选全部消失即成功；新增 `deleteHomeWorldFolderSync(name)`：重建前同步清理残留。 |
| `com/Util/HomeAPI.java` | `delHome()` 卸载后改调 `Util.scheduleDeleteHomeWorld(name, world)`（`admin clearout` 超期清理链路自动受益）；顺带清理重构后无引用的 `Main` / `BukkitRunnable` import。 |
| `com/SelfHome/CommandListener.java` | `ForceDelete`、`wholeDelete` 卸载后删除统一走 `scheduleDeleteHomeWorld`；`create` 与 `admin create` 的 4 处"重建前清残留"统一走 `deleteHomeWorldFolderSync`。 |

**行为对照**

| 场景 | 修复前（26.2） | 修复后 |
| --- | --- | --- |
| `/sh wholeDelete`、`ForceDelete`、`admin clearout` | 只按老布局推导删除，漏删 `dimensions/minecraft/` 真实目录 | 真实目录优先 + 各布局兜底，定时重试直到删除成功 |
| 删家后重建 | 旧档残留被 `createWorld` 复用 → 同种子 | 重建前清空候选残留 → 生成全新种子 |
| 1.16.5 / 1.20.1 / 模组端（无前缀、`world/`、根目录直存布局） | 老路径删除逻辑 | 兜底候选保留全部老布局路径，行为不回退 |

## 2026-09-08 · Paper 26.2 新存档格式：load / rename / 模板复制 相关目录推导统一（含 PWP 搬档 / 自动备份 / 跨服搬运）

**背景**：上一条修复只覆盖"删除/清理"侧；创建与加载侧的目录推导仍是散落在命令层的版本分支判断
（`ARCLIGHT` / `1.20.1` / `world/` 平铺三选一），在 26.2 新布局下全部指向错误位置：
`admin load / tp` 的预检永远报 `WorldIsNotExist`；模板复制把内容拷进老平铺目录而 `createWorld`
在 `dimensions/minecraft/` 建新世界 → 模板等于没复制；`admin pwp` 搬档目标、自动备份源、
`waitToLoad` 跨服搬运的源/目标同样失效。
说明：项目没有独立的"家园改名"命令，唯一的 `rename`（`renameTo` 搬档）发生在 `admin pwp` 导入
（把 PlayerWorldsPro 旧存档改名搬入本插件真实存档目录），无独立的旧布局推导调用点被删除。

**改动清单**

| 位置 | 改动 |
| --- | --- |
| `com/Util/Util.java` | 新增 `getHomeWorldTargetFolder(name)`：统一推导"即将创建/加载"的家园世界目录 —— 新版（`world_prefix` 非空且非 1.20.1/Arclight 系）返回 `<主世界>/dimensions/minecraft/<前缀><家>`，与删除候选第 ② 项对称；无前缀经典旧端返回 `<单端生成目录>/world/<家>`；Arclight / 1.20.1 / 带前缀旧端回退 `<单端生成目录>/<前缀><家>` 平铺，旧端行为不回退。 |
| `com/SelfHome/CommandListener.java` | `admin load`、`admin tp` 两处 `newf` 磁盘预检（`WorldIsNotExist`）改走目标目录解析；`admin create` 模板分支与玩家 `create` 模板分支的 `copyDir` 落点改走目标目录解析；`admin pwp` 导入的 `renameTo` 目标容器改为 `getHomeWorldTargetFolder(name).getParentFile()`（源 PWP 目录读取逻辑保持不变）。 |
| `com/SelfHome/Main.java` | `waitToLoad` 收端接收迁移存档的落点（`new_f`，先删旧残留再 `copyDir`）改走目标目录解析。 |
| `com/Util/Channel.java` | `waitToLoad` 发端打包的源容器目录改走 `getHomeWorldTargetFolder(home_name).getParentFile()`，保证发端读到的就是真实存档目录（注：`Channel.java` 在 `pom.xml` 编译排除项中，不影响构建产物，仅为逻辑一致）。 |
| `com/SelfHome/init.java` | 自动备份两处"读家园世界目录作备份源"改走目标目录解析（世界已加载时会先 `save()` 再读取，路径一致）。 |

**行为对照**

| 场景 | 修复前（26.2） | 修复后 |
| --- | --- | --- |
| `/sh admin load / tp <玩家>` | 按老布局检查目录 → 永远 `WorldIsNotExist` | 按新布局检查真实目录 → 正常加载 |
| `/sh create <模板>`、`/sh admin create <玩家> <模板>` | 模板拷进老平铺目录，`createWorld` 读不到 → 新档空白 | 模板拷入 `dimensions/minecraft/` 真实落点 → 建筑/地形生效 |
| `admin pwp` 导入搬档、自动备份、Bungee `waitToLoad` 跨服搬运 | 源/目标按老布局推导，26.2 下搬错/拷空 | 源/目标均解析到真实存档目录 |
| 1.16.5 / 1.20.1 / Arclight 等旧端 | 老分支推导 | 目标目录方法内保留等价兜底，行为不回退 |

## 2026-09-08 · 已实施：家园重置 reset / per-player 等级上限 / 刷怪开关持久化

> **性质**：本条原为设计定稿（WarZRealms 缺失功能比对中 1/7/9 项），现已全部落地为实际代码；完整设计与实施说明见上文 [§2.6 ♻️](#26-家园重置-reset--per-player-等级上限--刷怪开关持久化)。

**背景与目的**：`reset` 的根本目的是在**保留原有成员、怪物生成设定、天气时间设定**的前提下重建玩家世界（清建筑/刷新地貌与容器）。

- reset 跨服语义与 `create` 一致：仅在世界所在服本地执行（执行者须站在家内；`admin reset` 对不在本服的家提示）；
- 独立 `ResetCooldown`（秒）；`ResetCostMoney`（0 免费 / >0 收费），并加**权限豁免 `SelfHome.Reset.Free`**；
- 天气瞬态快照已做（新增 `storm`/`thundering` 存储）；
- 第 7 项不实现 `MaxRealms`（多家园为独立架构级事项）与独立 `MaxRadius` 权限。

**数据 schema 变更（MySQL 新列 + 单服 yml 键 + `Home` API）**：`MobSpawn`、`storm`、`thundering`（均默认空=未自定义）。

**config / lang 新增**：`ResetCooldown`、`ResetCostMoney`、`EnableResetConfirm`、`Permission.Reset`、`SelfHome.Reset.Free`；语言键 `ResetSuccess/ResetConfirm/ResetCooldown/NotEnoughMoneyReset/AdminResetSuccess/ResetNotIsMyHome/ResetHomeNotOnThisServer`。

**建议实施顺序**：#9（改动最小）→ #7（工具函数+4 处替换）→ #1 reset（含 create 抽取重构，需 create/删档回归）。

## 2026-09-08 · 世界初始化中途同步生成区块触发 CraftEngine 适配异常修复（出生点逻辑迁至 WorldLoadEvent，两步改动）

> 联动代码注释：`WorldInitListener.onInit` 头注释与 `WorldLoadListener.onSetupHomeSpawn` 头注释（迁移理由与判定说明同步写入源码，防止后续被改回）。

**背景**：Leaf 26.2 + CraftEngine 26.8.2 组合下，玩家通过 GUI/命令创建家园时服务端持续刷错
`Could not pass event ChunkLoadEvent / EntitiesLoadEvent to CraftEngine`，堆栈最深处为
`WorldInitListener.onInit(WorldInitListener.java:43)` 的 `getHighestBlockAt`，世界标识为新建家园
（如 `SelfHomeWorld/<玩家>`）。根因：`WorldInitEvent` 在世界初始化早期（`MinecraftServer.initWorld`）触发，
此时世界尚未完全就绪、CraftEngine 也未完成该世界的注册/适配；此阶段同步调用 `getHighestBlockAt` 会强制
同步加载出生区块，使 `ChunkLoadEvent / EntitiesLoadEvent` 在 init 中途提前抛出 → CraftEngine 尝试
`adapt` 未就绪的世界而抛 `IllegalStateException: Failed to adapt world`。该步错误被 Paper 事件系统吞掉不致命，
但每次建房必然刷错、CraftEngine 侧世界状态被污染。

**改动清单（两步）**

| 位置 | 改动 |
| --- | --- |
| `com/Listeners/WorldInitListener.java`（第 1 步） | `onInit` 精简为 init 期轻量配置：命中 `create_list_home` 时仅 `setAutoSave(false)` / `setKeepSpawnInMemory(false)`；**移除**原第 42-48 行出生点计算（`getHighestBlockAt` / `setSpawnLocation`），**移除**原第 50-54 行"非 Paper/Purpur 核心则再 `createWorld` 一次"的兼容分支（其本为绕开 init 期 `setSpawnLocation` 不生效，迁移后无必要，且嵌套触发世界加载会放大上述时序问题）；`create_list_home` 不再于本阶段移除。 |
| `com/Listeners/WorldLoadListener.java`（第 2 步） | 新增 `onSetupHomeSpawn(WorldLoadEvent)`：世界完整加载后（`createWorld` 返回前、同步触发）再计算出生点并 `setSpawnLocation`，并按 `config.KeepSpawnInMemory` 还原出生区块驻留。判定沿用三重命中——`create_list_home`（新建/离线 reset 重建、playerdata 未写入无法用 `CheckIsHome` 命中）、`check_is_home`（在线玩家名与家园名一致）、`Util.CheckIsHome`（重启加载既有家园），命中后消费 `create_list_home`。 |

**行为对照**

| 场景 | 修复前（26.2 + CraftEngine） | 修复后 |
| --- | --- | --- |
| 新建家园（create 1/2/模板/random、GUI 创建） | init 中途同步加载出生区块 → CraftEngine 刷 `ChunkLoad/EntitiesLoad` 适配异常 | 世界完整加载后才算出生点，第三方适配无异常（已在服务器实测"新建世界无报错"） |
| 重启加载既有家园世界 | init 阶段同样执行出生点读取，风险同左 | 仅 WorldLoad 阶段按 `CheckIsHome` 命中处理 |
| 非 Paper 系新分支核心（Leaf 等） | 额外命中"再 createWorld 一次"分支，加载流程叠套、放大触发时序 | 分支移除，不再嵌套触发世界加载 |

**回归注意**：`WorldLoadEvent` 对主世界及所有非家园世界同样触发，新增判定已用 `CheckIsHome / check_is_home / create_list_home` 过滤，不会改无关世界出生点；若上线后仍偶发同类适配异常，可进一步给 `onSetupHomeSpawn` 加 `EventPriority.MONITOR` 或把出生点计算包进 `runTask` 延迟 1 tick 再观察（当前实测无需）。

---

# 📎 附注

- 构建：`mvn clean package`，离线依赖见 `pom.xml`（paper-api/adventure/guava 走 `~/.m2` systemPath，第三方钩子 jar 放 `lib/`）；
- 语言文件：`src/main/resources/Language/`（Chinese / Chinese_TW / English）；`GUI.yml`、`menus/*.yml` 可热改（`/sh reload`）；
- 资源补充说明：项目根目录另有 `UltimateShop/`（独立商店插件配置样例）与 `.bak` 备份文件（`plugin.yml.bak`、`pom.xml.1.21.11.bak`、`Language/Chinese_bak.yml`），与主插件本体解耦，不影响构建产物。
