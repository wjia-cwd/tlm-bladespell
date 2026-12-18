/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidHurtTarget;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 兜底：如果女仆的「原生近战」路径仍然被触发（例如其它模组/任务调用了 doHurtTarget），
 * 在 TLM 的 Pre 事件里取消原生伤害，改走 BladeDriver 的拔刀剑结算。
 *
 * 这样即使大脑行为因为优先级/其它模组没跑到，也不会出现「平砍、掉耐久、无连段、无 SA」。
 * 注册在 BladeSpellMod 构造里手动完成，避免注解扫描顺序问题。
 */
public final class MaidAttackInterceptor {

    private MaidAttackInterceptor() {
    }

    @SubscribeEvent
    public static void onMaidHurtTargetPre(MaidHurtTarget.Pre event) {
        if (BladeDriver.isInsideDriver()) {
            return;
        }
        EntityMaid maid = event.getMaid();
        if (!TaskBladeSpell.isBladeSpellTask(maid)) {
            return;
        }
        if (!BladeDriver.isBlade(maid.getMainHandItem())) {
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity target)) {
            return;
        }

        // 取消 TLM 原生的 doHurtTarget 伤害/耐久，交给 BladeDriver 统一处理
        event.setCanceled(true);
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 拦截原生近战：女仆={} 目标={}", maid.getId(), target.getId());
        }
        if (maid.getTarget() != target) {
            maid.setTarget(target);
        }
        BladeDriver.performAttack(maid);
    }
}