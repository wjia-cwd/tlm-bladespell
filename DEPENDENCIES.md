# 运行依赖

本模组不打包任何第三方 jar。玩家需要自行安装以下模组：

| 模组 | 版本 | 必需 | 说明 |
| --- | --- | --- | --- |
| 车万女仆（Touhou Little Maid） | 1.5.3（1.5.x） | 是 | 提供女仆实体、任务系统、饰品事件 |
| 拔刀剑：重锋（SlashBlade Resharped） | 1.9.65（1.9.x） | 是 | 提供刀、连段、剑技、刀光 |
| 拔刀剑：双刃重铸（Double Edged Reforged） | 2.3.1+ | 否 | 装了且女仆主副手都是拔刀剑时自动切双持（交替出刀 + 双刀 VMD 渲染）；没装则单持 |

## 可选：铁魔法链路（0.4.0 起）

想把 M2 换成铁魔法法术，需要额外装铁魔法及其前置（3.15.x 为 4 个 jar：铁魔法 + Curios + Player Animator + GeckoLib，缺一个铁魔法就起不来）。这些**不是本模组的硬依赖**，是本模组的可选搭档。

| 模组 | 版本（1.20.1 / Forge） | 说明 |
| --- | --- | --- |
| 铁魔法（Iron's Spells 'n Spellbooks） | 3.15.4（3.15.x；3.16.x API 兼容） | 提供法术、法术书、施法生命周期；当前按《涟漪之篇》实际环境 3.15.4 编译 |
| Iron's Lib | 2.4.0（仅 3.16.x 需要） | 铁魔法 3.16.x 的前置库；3.15.4 不需要 |
| Curios API | 5.14.1+1.20.1 | 铁魔法饰品槽与本模组法杖专属槽 |
| Player Animator | 1.0.2-rc1+1.20 | 铁魔法施法动作 |
| GeckoLib | 4.8.6（4.8.2+） | 铁魔法模型/动画 |

下载源（Modrinth）：`irons-spells-n-spellbooks`、`irons-lib`、`curios`、`playeranimator`、`geckolib`。

装了铁魔法后 `[spell] useIronsSpellbooks=true` 才生效；不改配置时，只要铁魔法在场就走铁魔法，不在场走 0.3.0 的内置四法术。

**法术书放哪都行（0.4.2 起）**：双手、背包、Curios 饰品槽三处都会被扫到。

- **背包**：格数由女仆的背包等级决定，没背包就只剩双手。
- **Curios 饰品槽**：女仆 GUI 里的饰品界面。槽位是 TLM 自己的数据包给的（`data/touhou_little_maid/curios/entities/curios.json` 把 `spellbook`/`scroll` 等槽授给了 maid），铁魔法提供 `spellbook` 槽定义和物品标签。远古法典（`netherite_spell_book`）就放这里。
- **TLM 自己那个饰品栏**（只收 `IMaidBauble`）放不进铁魔法书，别往那儿塞。

**卷轴直接扔背包即可**：卷轴本身就是一个单格法术容器，会被当成「只有一条法术的书」。女仆施法不消耗卷轴（铁魔法的消耗逻辑只对玩家生效），频率由咒力限制。

书要先在铭刻台写入法术，空书不会有任何效果。

**不需要给本模组单独装 GeckoLib。** 车万女仆 1.5.3 已把 GeckoLib 内置在
`com.github.tartaricacid.touhoulittlemaid.geckolib3` 包下（240 个类），
本模组也不引用外部 GeckoLib。已在无 GeckoLib 的实例里验证服务端可正常启动。
上面表里的 GeckoLib 4.8.6 是**铁魔法**要的，不是本模组要的。

## 可选：无铁魔法时的 Pod 替代链路（2.5.0 起）

Pod 专属槽 `bladespell_staff` 始终授予女仆（需要 Curios API），但 Pod 类型由环境自动决定：

| 环境 | Pod 类型 | 说明 |
| --- | --- | --- |
| 装了铁魔法且 `useIronsSpellbooks=true` | 法杖 Pod | 原有铁魔法施法；槽里只认 `#irons_spellbooks:staff` |
| 没装铁魔法、装了永恒枪械工坊（TaCZ）1.20.1-1.1.8+ | 枪械 Pod | 槽里放开枪，复用 TaCZ `IGunOperator` 按枪械原始数据射击，消耗女仆背包弹药 |
| 没装铁魔法、也没装 TaCZ | 弓/弩 Pod | 槽里放原版弓/弩，识别力量/冲击/火矢/无限/多重射击/穿透/快速装填附魔，从背包消耗箭矢 |

- 专属槽的显示名为「法杖 / Pod 武器」；铁魔法环境下把弓/枪放进槽不会触发 Pod（仍只认法杖）。
- `podRangedDurability` 默认 `false`（弓/弩 Pod 不扣耐久）；`podRequireStaffSlot=false` 可兼容回退主手。
- TaCZ 只是编译期 `compileOnly` 软依赖，本模组不会打包 TaCZ 的任何类/资源；TaCZ 缺席时不会加载其 API 类。

## 开发/构建

必需 jar（两个）和编译期可选 jar 都放在工程根目录的 `libs/`（`flatDir`）：

```
libs/touhoulittlemaid-1.5.3.jar         必需
libs/slashblade-1.9.65.jar              必需
libs/double-edged-reforged-2.3.1.jar    compileOnly 可选
libs/irons_spellbooks-1.20.1-3.15.4.jar compileOnly 可选
libs/curios-forge-5.14.1+1.20.1.jar     compileOnly 可选
libs/tacz-1.20.1-1.1.8-hotfix.jar       compileOnly 可选（枪械 Pod）
```

`build.gradle` 通过 `flatDir` + `fg.deobf('group:name:version')` 引用。
换版本时同时改文件名与 `build.gradle` 里的版本号。`libs/` 已被 `.gitignore` 忽略，不要提交进公开仓库。

## 许可证提醒

- TLM：代码 MIT，资产 CC BY-NC-SA 4.0
- 重锋：代码 MIT，美术资源 All Rights Reserved
- 双刃重铸：GPL-3.0-or-later
- 本模组：GPL-3.0-or-later

不要把上述 jar 提交到公开仓库或放进 Release；详细说明见 `PUBLISHING.md`。