/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.spell;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidBackpackChangeEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidBaubleChangeEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidPickupEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.compat.pod.PodCompat;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 法术书来源变化监听：让「换书/换背包/捡书」立刻生效，而不是等下一轮定时重扫。
 *
 * <p>对齐「万法皆通」的事件驱动增量维护（{@code MaidSpellEventHandler} + {@code CuriosEventHandler}）。
 * 差别在于我们不做增删账本，只把缓存标脏 —— 女仆数量级不大，重扫一次比维护一份可能失真的账本更稳。
 *
 * <p>注意 TLM 没有「背包内容变化」事件，玩家直接用 GUI 往背包塞书不会触发任何事件，
 * 所以 {@code StaffPodCaster} 那边的定时重扫必须保留，作为兜底。
 */
public final class MaidSpellBookWatcher {

    @SubscribeEvent
    public void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof EntityMaid maid
                && !maid.level().isClientSide
                && event.getSlot() == EquipmentSlot.MAINHAND
                && event.getFrom().getItem() != event.getTo().getItem()) {
            // 只在主手「换物品」时收起旧 Pod。拔刀剑的连段/杀敌/耀魂等 NBT 每 tick 都会变，
            // Forge 会因此反复触发 LivingEquipmentChangeEvent；把它当成换武器会每 tick
            // 清空 Pod 状态（打断吟唱、重复扣咒力、重挂法杖属性）。
            // 主手是 Pod 的回退武器位（podRequireStaffSlot=false 时）；
            // 护甲/副手变化与法杖槽、法术书缓存无关，不再无谓清缓存。
            PodCompat.invalidateWeapon(maid);
        }
    }

    @SubscribeEvent
    public void onBackpackPutOn(MaidBackpackChangeEvent.PutOn event) {
        invalidate(event.getMaid());
    }

    @SubscribeEvent
    public void onBackpackTakeOff(MaidBackpackChangeEvent.TakeOff event) {
        invalidate(event.getMaid());
    }

    @SubscribeEvent
    public void onBaublePutOn(MaidBaubleChangeEvent.PutOn event) {
        invalidate(event.getMaid());
    }

    @SubscribeEvent
    public void onBaubleTakeOff(MaidBaubleChangeEvent.TakeOff event) {
        invalidate(event.getMaid());
    }

    @SubscribeEvent
    public void onPickup(MaidPickupEvent.ItemResultPost event) {
        invalidate(event.getMaid());
    }

    private static void invalidate(EntityMaid maid) {
        if (maid != null && !maid.level().isClientSide) {
            PodCompat.invalidateBooks(maid);
        }
    }
}