# 发布清单：从「能编译」到「别人能玩」

这份文档按「先决条件 → 工程改动 → 游戏性硬伤 → 测试 → 上架」排序。
打勾的条目是当前工程已经完成的，其余是需要继续做的。

## 当前状态（2.6.1）

| 项 | 状态 |
| --- | --- |
| 许可证 | 已定 **GPL-3.0-or-later**，`LICENSE` + `mods.toml` + 每个 `.java` 的 SPDX 头都已就位 |
| 女仆击杀涨魂 | 已实现并实测（0.2.13 起） |
| 刀耐久 | 已实现并实测（`maidBladeDurability=false` 默认还原） |
| 挥刀同步 | 已实现并实测（`SwingPacket` + `ClientSwing`） |
| 图标 | 定稿 `icon/icon_64.png` 已复制为 `src/main/resources/logo.png` 并接入 `logoFile="logo.png"` |
| 商店页 / 源码地址 | 未做（需要仓库 URL 后再补 `displayURL` / `issueTrackerURL`） |
| M2 法术插槽 | 已实现并实测（0.4.3 铁魔法 / 0.3.0 内置四法术） |
| M3 双持 / M3+ 渲染 | 已实现并实测（0.6.4 战斗 / 0.8.1 手掌握刀 + 刀刃方向） |
| 二期 A 连招表 | 2.1.4 已实测（原生状态树 / 双刀 VMD 双臂共享） |
| 二期 B 渲染动作 | 2.2.2 已实测通过：单持接管 + 拔刀剑原生 motionLoc VMD（BladeHolder hardpointA）+ 副手刀耐久修复 |
| 二期 C 法杖 Pod | 2.3.3 已完成：专属 Curios 法杖槽 + 独立施法进程 + 法杖悬停渲染/属性加成 + 投射物起点绑定法杖尖端；同版合入 2.2.2 全量体检修复；依赖改对齐铁魔法 3.15.4；2.3.2 补发双持副手刀 SA/SE；2.3.3 双持 SA 主副手轮转 |
| 二期 D 女仆专属饰品 | 2.4.2 已实测通过：4 件 TLM 原生 `IMaidBauble` 饰品（魂灯护符/常世御守/剑魂勾玉/咒咏勾玉）+ 贴图/模型/配方/中英文语言/创造标签页；咒咏勾玉接入 Pod 施法间隔与冷却缩减属性；2.4.1 修客户端重复清理；2.4.2 常世御守重击减伤改为常驻减伤 25% |
| 二期 E 多类型 Pod | 2.5.3 待实测：无铁魔法时按环境切换枪械 Pod（TaCZ）/弓弩 Pod；共用 `bladespell_staff` 专属槽与悬停渲染；弓弩识别原版附魔；新增 `podRangedDurability` 配置；2.5.2 按 TaCZ 实际版本 `1.1.8-hotfix` 修正版本范围；2.5.3 全量体检修复 Pod 生命周期清理/换武器失效/丢箭边界/登出缓存/配置日志时机/热路径缓存 |
| 二期 F 互通勾玉 | 2.6.1 待实测：新增刃咏勾玉 / 咒刃勾玉；玩家通过 Curios `bladespell_bauble`（2 格）佩戴，女仆同时可在 TLM 原生饰品栏佩戴；刃咏勾玉按拔刀剑攻击力/精炼/杀敌/耀魂转化法强/吟唱速度/冷却缩减，咒刃勾玉按三项法术属性合计 50% 提升拔刀剑伤害倍率（上限 +60%）；补挂女仆 `slashblade_damage` 属性；含贴图/模型/配方/中英文语言；2.6.1 修主手同物品 NBT 变化误清 Pod 状态与勾玉日志/修饰符重复判定 |

---

## 0. 先判断现在能不能发

一期（M1 + M2 + M3 + 双持渲染）已在 1.20.1-Forge 47.4.29 实例实测通过，
最小可发布版本（0.9.x，标注「实验」）还差这些收尾项：

- [x] 客户端能看到挥刀动作（0.2.13 实测）
- [x] 女仆击杀能涨 ProudSoul（0.2.13 实测）
- [x] 刀不会在女仆手里默默爆掉（`maidBladeDurability=false`）
- [x] 与拔刀之招 / True POWER 同装避让 + 启动日志提示（0.9.1，见 4.6）
- [x] 许可证、图标、依赖说明（`LICENSE` / `logo.png` / `DEPENDENCIES.md`）
- [ ] 测试矩阵（第 6 节：多女仆压力、专用服务器、无本模组客户端）

---

## 1. 许可证：先定，影响架构

已核对各依赖 jar 里声明的许可证：

| 模组 | 代码许可 | 资产许可 | 对本模组意味着什么 |
| --- | --- | --- | --- |
| 车万女仆 1.5.3 | MIT | CC BY-NC-SA 4.0 | 可以调用 API、可以参考实现；不能拿它的模型/贴图/logo 商用 |
| 拔刀剑：重锋 1.9.65 | MIT | 美术资源 All Rights Reserved | 代码可用；不能把刀贴图塞进自己的图标 |
| GeckoLib 4.8.6 | MIT | MIT | 无额外限制 |
| 双刃重铸 2.3.1 | **GPL-3.0-or-later** | GPL-3.0 | **直接 import 它的类，你的模组就要按 GPL 发布** |
| 拔刀之招 2.2.1 | MIT | — | 参考实现没问题；抄代码要保留版权声明 |
| 墨染琴弦核心 1.4.1 | GPL-3.0 | — | 不要抄它的代码，除非整个模组 GPL |

三个可选方案：

| 方案 | 做法 | 优点 | 缺点 |
| --- | --- | --- | --- |
| **A（推荐）** | 整个模组 GPL-3.0-or-later | 和双刃重铸直连没有法律风险；和 MIT 依赖兼容；GitHub 开源即满足 | 别人可以拿你的代码做衍生版 |
| B | 主模组 MIT，双刃重铸适配拆成独立 GPL 子模块（两个 jar） | 主模组更自由 | 工程、发布、文档都要拆；玩家要装两个 jar |
| C | 主模组 MIT，只用反射调双刃重铸 | 不直接链接 | 反射是否构成衍生仍有争议，不建议作为唯一依据 |

**不要做**：主模组 MIT，却在代码里 `import com.cloudy.doubleedgedreforged.*`。这是最容易被举报的组合。

确定后要做：

- [x] 仓库根目录放 `LICENSE`（GPL-3.0 全文）
- [x] `mods.toml` 的 `license` 字段改成 `GPL-3.0-or-later`
- [ ] README 写清「本模组以 GPL-3.0 发布，源码在 …」——等仓库地址确定后补链接
- [x] 源文件头不用逐个加，但 README 已声明许可证

---

## 2. 绝对不能随包分发的东西

- [ ] 不要把 TLM / 重锋 / GeckoLib / 双刃重铸的 jar 打进自己的 jar
- [ ] 不要把它们的 jar 放进 GitHub Release、网盘整合包、一键包
- [ ] 不要提交到公开仓库的 `libs/`（当前 `.gitignore` 已忽略 `libs/`）
- [ ] 不要用 TLM 的 logo、女仆模型截图、重锋的刀贴图做自己的模组图标

当前构建产物已经验证过：`jar tf` 只有 `com/ripple/bladespell/**`、`assets/tlm_bladespell/**`、`META-INF/**`，没有第三方类。

公开仓库的依赖方案（三选一）：

1. CurseMaven：`curse.maven:xxx-<projectId>:<fileId>`，需要查每个文件 ID。
2. Modrinth Maven：`maven.modrinth:<slug>:<version>`，只对 Modrinth 上有的文件有效。
3. 仓库不提交 jar，README 写清「把四个 jar 放进 `libs/`」，CI 用私有存储下载。

---

## 3. `mods.toml` 与构建元数据

已完成：

- [x] 依赖版本区间收紧：TLM `[1.5.3,1.6)`、重锋 `[1.9.65,2.0)`、GeckoLib `[4.8.6,5.0)`
- [x] 双刃重铸声明为**可选依赖**（`mandatory=false`），没装也能启动
- [x] 产物名带 MC 版本：`tlm_bladespell-1.20.1-0.1.0.jar`

还需要：

- [x] `logoFile="logo.png"` + `src/main/resources/logo.png`（自绘定稿图标 `icon/icon_64.png`）
- [ ] `displayURL`（Modrinth/CurseForge 页面）
- [ ] `issueTrackerURL`（GitHub Issues）
- [ ] `credits`：写明「基于车万女仆 API 与拔刀剑：重锋开发」
- [x] `displayTest`：保持默认 `MATCH_VERSION`，即客户端与服务端必须同版本；README 写明
- [x] `pack.mcmeta` 的 description 已是正式描述（`Maid: Blade & Spell resources`）

---

## 4. 游戏性硬伤（公开前必须处理）

### 4.1 女仆击杀不涨 ProudSoul（最致命）

证据：重锋的 `KillCounter#onXPDropping` 只认 `LivingExperienceDropEvent#getAttackingPlayer()`。
女仆击杀时 `attackingPlayer == null`，所以刀上的魂不会增加；玩家给刀存的魂用完后，SA 永远放不出来。

做法：监听 `LivingDeathEvent`，击杀者是 `EntityMaid` 时给主手刀加魂。

- 数值建议：`1 + 目标最大生命 / 20`，上限按 config
- 加 `Config.MAID_SOUL_GAIN`（0 表示关闭）
- 注意别和「刀本身杀敌计数」混淆：`AddKillCountEvent` 是另一套
- [x] 0.2.0 已实现：`MaidSoulHandler`，公式 `min(maxSoulPerKill, max(1, 目标最大生命 / 20))`，
  并且只对剑咒任务的女生效

### 4.2 刀在女仆手里会掉耐久

证据：`AttackHelper.handleEnchantmentsAndDurability` 调 `Item#hurtEnemy`，
`ItemSlashBlade#hurtEnemy` 内部 `hurtAndBreak(1, attacker, ...)`；女仆不会修刀，长期必爆。

做法（二选一）：

- 轻量：攻击前记录 `blade.getDamageValue()`，攻击后还原；如果刀已经消失，把备份的刀重新装备回去
- 干净：mixin `ItemSlashBlade#hurtEnemy`，`attacker instanceof EntityMaid` 且 config 关闭时直接 cancel；
  但会跳过 `HitEvent` 与 `ComboState.hitEffect`，需要自己补

建议加 `Config.MAID_BLADE_DURABILITY`（默认 `false`）。

- [x] 0.2.0 已实现：`maidBladeDurability` 默认 `false`，攻击后还原这一刀的 damage；
  刀被打碎时按攻击前 NBT 重新装回

### 4.3 客户端看不到挥刀

TLM 的女仆是 GeckoLib 模型，服务端 `maid.swing()` 不会自动让客户端播动作；
拔刀之招为此自建了 `SwingPacket`。

做法：

- 先试 `ClientboundAnimatePacket(maid, 0)` 广播给追踪玩家，看 Gecko 层是否响应
- 不响应就照拔刀之招的做法：自定义 channel + 客户端动画层
- 验证方式：开两个客户端，一个操作、一个旁观
- [x] 0.2.0 已实现：`SwingPacket` + `ClientSwing`，客户端重置
  `swinging / swingTime / swingingArm`；待双客户端实测

### 4.4 平衡

- 当前默认 4 tick 一刀 = 5 刀/秒，连段倍率叠起来非常夸张
- 公开版建议默认 6–8 tick，SA 每 5 刀，并加 `damageMultiplier`（默认 0.8–1.0）
- 女仆攻击力属性来自 TLM，不同女仆模型/等级差异很大，要按「普通女仆」调，不要按毕业刀调

### 4.5 状态存 UID Map 的清理

`NEXT_ATTACK_TICK` / `LAST_ARTS_TICK` / `ATTACK_COUNTER` 是静态 Map，女仆卸载或服务器重启后会残留。
公开版建议改成 `maid.getPersistentData()`，或监听 `EntityLeaveLevelEvent` / `ServerStoppedEvent` 清理。

- [x] 0.9.0：`MaidLifecycleHandler` 在 `EntityLeaveLevelEvent` 清 BladeDriver / SpellSupport / IronsCaster；
  渲染层 3 张 UUID 表由 `client.ClientLifecycle` 清；另有 tickCount 归零的 `STALE_TICK_WINDOW` 兜底

### 4.6 与拔刀之招 / True POWER 的冲突

三个模组都会注册「女仆用拔刀剑」的任务，同时装会出现在任务列表里让玩家困惑。
做法：启动时 `ModList.get().isLoaded("tlmdangdang")` 检测，日志警告 + config `disableWhenConflict`（默认只警告，不自动禁用）。

### 4.7 多女仆性能

5–10 个女仆同场，每个 4 tick 一次 `doSlash` + 连段刀光，粒子和实体判定是主要开销。
公开前至少跑一次 10 女仆混战，看 TPS 与客户端帧数。

---

## 5. 内容差异化（决定有没有人装）

只做 M1 的话，玩家会问「为什么不直接装拔刀之招」。你的卖点是**反向万法皆通**，至少要有 M2：

- M2 法术插槽：急救（优先级 100）/ 开战 buff（80）/ 控场（60）/ 补刀（40）
- M3 双持：装双刃重铸时副手刀；没装时走内置上下文

建议节奏：

- `0.1.x` 实验版：M1 + 4.1–4.4 修完，标题写「实验性」
- `0.5.0`：M2 上线，主打「拔刀剑为主、法术为辅」
- `1.0.0`：M3 + 完整测试 + 整合包兼容声明

---

## 6. 发布前测试矩阵

| 环境 | 装什么 | 验证点 |
| --- | --- | --- |
| 干净客户端 | Forge 47.4.16 + TLM + 重锋 + GeckoLib + 本模组 | 任务出现、能选中、能打、刀光、SA |
| 干净客户端 | 上面 + 双刃重铸 | 不崩、任务正常（M3 前不期待双持） |
| 干净客户端 | 上面 + 万法皆通 | 两个任务并存、切换不崩 |
| 干净客户端 | 上面 + 拔刀之招 | 冲突提示、任务列表不重复得离谱 |
| 专用服务器 | 服务端装全量，客户端装全量 | 加入、战斗、重连 |
| 专用服务器 | 客户端不装本模组 | 明确报错/踢出，而不是神秘不同步 |
| 存档 | 存读档、拆模组再进 | 女仆任务不丢、不崩 |
| 压力 | 5 / 10 女仆混战 | TPS、客户端帧数、刀光是否刷屏 |

---

## 7. 上架平台与材料

| 平台 | 要准备 | 备注 |
| --- | --- | --- |
| Modrinth | 512×512 图标、英文简介、许可证、源码链接、Issue 链接、依赖标注 | 审核最快，建议首发 |
| CurseForge | 同上 + 项目审核 | 用户量最大，审核慢一些 |
| MCmod | 中文条目、教程、兼容说明 | 国内玩家主要入口，需要申请词条 |
| GitHub Releases | jar + sha256 + changelog | 直链下载与源码 |
| B 站 | 30–60 秒演示：选任务 → 连段 → SA → 双持 | 比截图有效得多 |

商店页简介模板（中文）：

> 给车万女仆加一个「拔刀剑为主、法术为辅」的战斗任务。
> 女仆会贴脸连段、按节奏释放剑技；法术只在关键时刻插入。
> 需要车万女仆 1.5.x、拔刀剑：重锋 1.9.x、GeckoLib 4.x；
> 安装双刃重铸后支持副手刀（M3）。

整合包授权声明建议：

> 允许整合包作者直接收录本模组，无需单独申请；请保留模组名与作者信息，不要修改 jar。

---

## 8. 版本与兼容策略

- 只支持 **1.20.1 Forge 47.x**，不承诺 NeoForge / 1.21
- TLM 锁 `1.5.x`：1.6 若改 `IMaidTask` 签名，需要重新编译与回归
- 重锋锁 `1.9.x`：2.0 若改 `ISlashBladeState`，同样要重做
- 版本规则：`大版本.小版本.修订号`——大版本号随一期/二期这类需求期变更（如二期 = `2.x.x`）；小版本号随需求期内的阶段变更（如二期 A = `2.1.x`、二期 B = `2.2.x`）；修订号用于阶段内部改动（如 `2.1.1`）
- 每次发版更新 `CHANGELOG.md`，并在 jar 名里带 MC 版本

---

## 9. 一页执行顺序

1. [x] 定许可证 → 加 `LICENSE`、改 `mods.toml`（0.2.0 已完成）
2. 画图标、截 3–6 张图/录一段 GIF
3. 修 4.1 魂、4.2 耐久、4.3 挥刀同步、4.4 平衡
4. 跑完第 6 节测试矩阵
5. GitHub 公开（不要提交 `libs/` 与反编译源码）→ 打 tag → Release
6. Modrinth 首发 → CurseForge → MCmod
7. B 站/贴吧/整合包群发演示与下载

