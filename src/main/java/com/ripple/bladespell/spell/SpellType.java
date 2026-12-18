/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.spell;

/**
 * 四个战术插槽。枚举顺序即优先级：越靠前越"救命"，越靠后越"锦上添花"。
 *
 * 全部是即时法术（没有吟唱条），代价是占用一个挥刀窗口：
 * 施法会把下一刀推迟 castTicks，所以法术永远不可能比平A更频繁。
 */
public enum SpellType {

    /** 自救/救主：血量低于阈值时抬血并解火。 */
    FIRST_AID("first_aid", 12),

    /** 开战强化：进战后的第一次输出窗口前挂力量与速度。 */
    WAR_CRY("war_cry", 10),

    /** 控场：被围或目标拉得太远时减速周围敌人。 */
    BIND("bind", 10),

    /** 补刀：目标残血且不在刀范围内时，放一道剑气。 */
    SOUL_EDGE("soul_edge", 8);

    /** 语言文件与日志用的短 id。 */
    public final String id;
    /** 施法占用的挥刀窗口长度（tick）。 */
    public final int castTicks;

    SpellType(String id, int castTicks) {
        this.id = id;
        this.castTicks = castTicks;
    }
}