/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat;

import com.github.tartaricacid.touhoulittlemaid.api.ILittleMaid;
import com.github.tartaricacid.touhoulittlemaid.api.LittleMaidExtension;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import com.github.tartaricacid.touhoulittlemaid.item.bauble.BaubleManager;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.item.ModItems;
import com.ripple.bladespell.item.bauble.BladeChantMagatamaBauble;
import com.ripple.bladespell.item.bauble.BladeSoulMagatamaBauble;
import com.ripple.bladespell.item.bauble.SoulLanternCharmBauble;
import com.ripple.bladespell.item.bauble.SpellBladeMagatamaBauble;
import com.ripple.bladespell.item.bauble.SpellSongMagatamaBauble;
import com.ripple.bladespell.item.bauble.TokoyoOmamoriBauble;
import com.ripple.bladespell.task.TaskBladeSpell;

/**
 * 向车万女仆注册「剑咒」任务与六件饰品（四件女仆专属 + 两件玩家/女仆通用）。
 */
@LittleMaidExtension
public class MaidBladeExtension implements ILittleMaid {

    @Override
    public void addMaidTask(TaskManager manager) {
        manager.add(new TaskBladeSpell());
        BladeSpellMod.LOGGER.info("[tlm_bladespell] maid task registered: {}", TaskBladeSpell.UID);
    }

    @Override
    public void bindMaidBauble(BaubleManager manager) {
        manager.bind(ModItems.SOUL_LANTERN_CHARM.get(), new SoulLanternCharmBauble());
        manager.bind(ModItems.TOKOYO_OMAMORI.get(), new TokoyoOmamoriBauble());
        manager.bind(ModItems.BLADESOUL_MAGATAMA.get(), new BladeSoulMagatamaBauble());
        manager.bind(ModItems.SPELLSONG_MAGATAMA.get(), new SpellSongMagatamaBauble());
        manager.bind(ModItems.BLADECHANT_MAGATAMA.get(), new BladeChantMagatamaBauble());
        manager.bind(ModItems.SPELLBLADE_MAGATAMA.get(), new SpellBladeMagatamaBauble());
        BladeSpellMod.LOGGER.info("[tlm_bladespell] maid baubles registered: 6");
    }
}