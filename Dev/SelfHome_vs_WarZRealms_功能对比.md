# SelfHomeMain vs WarZRealms 功能对比（只读分析，未修改项目）

- 对比对象：`WarZRealms.mhtml`（语雀文档，WarZRealms v1.6.5「个人实例家园世界」，2026-09-05）
- 当前项目：SelfHomeMain v2.1.0.0（Paper 26.2，`/sh` 命令组）
- 判定方式：按 WarZRealms 文档逐功能在项目源码 / 配置 / 语言文件中查找证据（只读）。

## 1. 对照结论速览

| 域 | WarZRealms v1.6.5 | SelfHomeMain v2.1.0.0 | 结论 |
| --- | --- | --- | --- |
| 世界模板 + 自定义出生点 | `templates/` 目录 + 每模板 `template.yml` spawn | `config.yml Random[]` + `TemplateSpawn.<模板>` | ✅ SelfHome 有（模板出生点配置在 config） |
| 家园创建入口（指令 / GUI） | `/realm`、`/realm home`、模板菜单 | `/sh open main/create`、`/sh home` | ✅ 有 |
| 首登自动创建（可配置） | `creation.auto-create-on-join` 开关 | 无对应配置（玩家入服只处理 NormalJoinWorld 传送，不建家） | ❌ 缺 |
| 家园删除 + 二次确认 | `confirm-required / confirm-only-last / timeout` | `EnableConfirmDelete` + 删除次数上限 MaxDelete=3 | ✅ 有（次数模型不同，见 §3） |
| 家园“重置”（只重建地形，保留等级/成员/简介/设置，模板沿用出生点） | `/realm reset [编号]` | 无。删除即 `WholeDelete` 整档删除并扣删除次数；界面提示“创建后地形无法更改” | ❌ 缺 |
| 多家园 + 编号 | `max-realms` + `/realm switch/myrealms/home <编号>` | 单玩家单存档（无编号切换体系） | ❌ 缺 |
| 成员 / 权限体系 | invite/accept/kick/ban + 四类 build/container/interact/pvp | invite/信任/kick/拉黑(Deny) + public/pvp/Drop/Pickup 开关 + 管理员(MaxOP)/信任者 角色 | ✅ 有（相近，细节不同） |
| 访客拜访 / 公开 | `/realm visit <玩家> [编号]`、`lock` | `/sh visit/tp <玩家>`、`public` 开关、Visit GUI（Load/Public/ALL 过滤） | ✅ 有 |
| 家园世界设置（时间/天气锁定、生物生成） | GUI 设置 + lock 白天/黑夜/雨天/晴天 | `/sh locktime/lockweather/Day/Night/Rain/Sun`（GUI 管理2） | ✅ 有（生物生成无玩家侧开关，见 §3） |
| 经济升级（Vault） | 金币升级边界半径 + `cost.formula` 公式 | `/sh update`：金币(MoneyNeed) + 点券(PlayerPoints) + 物品(ItemsNeed) 三种费用 | ✅ 有且更丰富；❌ 无自定义费用公式 |
| 世界边界 + 防蹭地开关 | `spawn-center-border`（锁初始中心）+ `spawn-inside-border-only` | 边界方/圆形状、高度限制、出界惩罚/命令；`sh SetSpawn` 会把“边界中心移到当前位置（边界移动）” | ⚠️ 部分（边界随 setspawn 平移，且无锁中心/界内出生点限制开关） |
| 家园 NPC（Citizens） | npc 模板 default.yml + 每家园配置、进出生成销毁、右键命令、数据不写 saves.yml | 无（软依赖列表无 Citizens，全源码无 NPC 代码） | ❌ 缺 |
| 实体/Tile/掉落物资源监管 | 实体上限、tile 上限、区块方块限额、高度 min/max | 更全面：MaxTiles/UnLoadTiles、DeleteEntities、自定义 Tile/Entity 列表、盔甲架限制、高度限制、掉落物数、Tile 统计 Top | ✅ 有（覆盖更多） |
| 排行榜 | `/realm rank`（资源占用） | `/sh rank` + 人气/鲜花 Top | ✅ 有（更丰富） |
| 自动清理过期家园 | 按最后登录 30 天自动删或归档 backups | `admin clearout` 手动命令，未发现自动调度；仅自动备份含 NoBackup 闲置跳过 | ⚠️ 部分 |
| 自动保存 / 自动备份 | （未见明确项） | SaveTime 自动保存 + AutoBackup 自动备份 + CustomBackupLocation | ✅ 有 |
| 跨服 | MySQL + Redis 智能路由、跨服邀请 | BungeeCord + Redis/MySQL、均衡负载创建、自动搬档、跨服回家/邀请、waitToLoad 搬运 | ✅ 有（机制更多） |
| PlaceholderAPI | 17 个 `%warzrealms_*%` | `com/PlaceHolder` 包 + 菜单内 `%SelfHome_*%` | ✅ 有 |
| MySQL 存储 | 5 张关系表（世界/成员/权限/黑名单/设置） | MySQL（HikariCP）单表行 + 每玩家 YAML（单服模式）；Bungee 模式补列 flowers/popularity/gifts/advertisement/icon 等 | ⚠️ 架构不同（各有所长） |
| GUI 高级自定义 | 布局/图标 config，CustomModelData | menus/*.yml 布局+按钮动作可改、IA/CE 材质、CustomName/Lore 支持 PAPI | ✅ 有 |
| 权限细节 | 每玩家限额数字权限 `limit.members/radius/realms` | `SelfHome.MaxJoin.<n>` / `SelfHome.MaxOP.<n>` 数字权限；**无**等级/半径/家数量级的单玩家权限 | ⚠️ 部分 |

## 2. 重点：当前项目没有的功能（按价值排序）

1. **家园“重置”而非“删除”**（`/sh` 无等价物）
   - WarZ：`/realm reset` 只重建地形，保留边界等级、成员、黑名单、简介、设置；模板家园沿用创建模板与模板出生点。
   - SelfHome：仅 `WholeDelete`（整档删除 + 扣 MaxDelete 次数），无“保留数据重建世界”。删除后重建相当于新档。
   - 代码证据：全源码未发现 reset 语义命令/GUI 按钮；`menus/Manage2.yml` 删除按钮注明“创建家园后地形无法更改”“重置家园的次数 WholeDelete/MaxDelete”。

2. **家园内 NPC（Citizens 联动）**
   - WarZ：可选依赖 Citizens 2.x，`default.yml` 模板 + 每家园专属 `npcs/<realm_world>.yml`，玩家进入生成/离开销毁，支持右键/左键执行 `[player]/[console]/[op]` 命令，NPC 数据与 Citizens saves.yml 隔离，`admin reload` 重新生成。
   - SelfHome：`plugin.yml` softdepend 无 Citizens，全源码无 NPC 相关代码。

3. **单玩家多家园（按编号切换）**
   - WarZ：`max-realms` + 权限 `limit.realms.<n>`，`/realm switch/myrealms/home <编号>` 多家园。
   - SelfHome：一名玩家对应一个家园存档，无“编号/第 N 个家”概念。

4. **边界防蹭地安全开关**
   - WarZ：`spawn-center-border` 把边界中心锁死在“创建/重置时的初始中心”，防止用 setspawn 反复平移边界蹭地；`spawn-inside-border-only` 拒绝界外出生点。
   - SelfHome：`sh SetSpawn` 的说明即为“将家园中心设置为当前坐标[边界移动]”，等同 WarZ 描述的蹭地漏洞形态，且 config 无锁中心/界内限制开关。（WarZ v1.6.4 专门为修复此洞把该开关设为可用，见其 changelog。）

5. **首次进服自动建家开关**（`creation.auto-create-on-join`）
   - SelfHome `PlayerJoinListener` 仅做 NormalJoinWorld 传送，无自动创建与对应开关。

6. **升级费用公式化**（低价值差异）
   - WarZ `cost.formula` 支持 `base * growth ^ (level - initial_radius)` 等表达式并带校验回退。
   - SelfHome 用固定 9 档数组（金币/点券/物品三种费用），改需求需改配置数组。

7. **自动清理不活跃家园**
   - WarZ：按最后登录自动判定过期（默认 30 天），可选删除或归档 backups。
   - SelfHome：`/sh admin clearout` 为手动命令（`CommandListener.java:693`），未发现 init 定时调度；仅“AutoBackup 对 N 天未访问家园跳过备份”。

8. **per-player 半径/家数限额权限**
   - SelfHome 有 `SelfHome.MaxJoin.<n>`、`SelfHome.MaxOP.<n>`，但玩家“边界半径上限”“家园数量上限”只有 config 全局值（`WorldBoard/UpdateRadius/MaxLevel`、单家模式），无 WarZ `limit.radius.<n>`/`limit.realms.<n>` 式数字权限。

9. **玩家侧“家园生物生成开/关”入口**（次要）
   - SelfHome 生物生成仅由 config 全局默认（`doMobSpawning`）与创建默认决定；`menus/Manage*.yml` 未发现玩家切换生物生成的按钮（有 Day/Night/Rain/Sun/locktime/lockweather）。如属实则玩家只能在管理菜单时间/天气/访问类间操作，不能单独控制刷怪。

## 3. 语义差异提示（非缺失，但形态不同）

- **“删除次数”模型**：SelfHome 每玩家限 `MaxDelete` 次删除（可用 `/sh admin resetdelete` 重置），WarZ 无此概念；WarZ 的“重置家园”次数不受限。→ SelfHome 的删除约束更紧。
- **权限角色粒度**：WarZ 是 build/container/interact/pvp 四类矩阵 + admin.bypass；SelfHome 是“主人 / 管理员(MaxOP≤2) / 信任者(MaxJoin≤6) / 黑名单”四角色 + Public/PVP/Drop/Pickup 全家园开关 + `EnableEntityInteract` 实体交互保护。均非细粒度逐成员权限。
- **数据模型**：WarZ MySQL 分 5 表；SelfHome Bungee 模式单表行补列（flowers/popularity/gifts/advertisement/icon/visit/limitBlock），非 Bungee 模式每玩家一个 YAML。功能上没有谁显著缺失。

## 4. SelfHome 独有（WarZ 文档未列）能力，作为反向参考

- 升级费用支持 **金币 + 点券(PlayerPoints) + 自定义物品** 三种混合支付。
- 创建类型选择（`create 1 / 2 / random`）、随机世界种子、FAWE 异步形状、方形/球体边界与材质、出界惩罚链（冒险模式/击退/缓慢/命令/全息边界）。
- 家园规则自定义：难度、刷怪/动物上限、griefing/fireTick、防爆、keepInventory。
- **公共下界与末地**（`/sh Nether`、`/sh End` 传送与规则组）及 `dimension` 维度入口。
- 人气/鲜花/礼物/广告/图标 社交体系（每家园 advertisement、每日自动刷新鲜花人气，`SelfHome.Flowers.<n>` 权限）。
- 家园 Tile/实体/掉落物 **每 Tick 耗时统计 TopN 播报**、TileList 区块级限额、实体/生物黑名单、禁止无权限使用黑名单物品、清多余方块。
- 自动保存、自动备份（可跳过 N 天未访问、自定义路径）、世界/区块卸载优化。
- 聊天前缀（兼容无 PAPI 聊天）、死亡后家园复活、禁用传送门、多世界兼容、RealisticSeasons 季节同步、`BeKickedCommand` 等事件命令、PWP(PlayerWorldsPro) 旧档导入、均衡负载创建与自动搬档。
