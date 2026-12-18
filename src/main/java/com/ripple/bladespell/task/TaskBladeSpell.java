/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskAttack;
import com.mojang.datafixers.util.Pair;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.combat.BladeDriver;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 「剑咒」战斗任务：复用 TLM 的攻击任务外壳，替换行为树与武器判定。
 */
public class TaskBladeSpell extends TaskAttack {

    public static final ResourceLocation UID = new ResourceLocation(BladeSpellMod.MOD_ID, "blade_spell");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    /** 统一判断女仆当前是否在执行「剑咒」任务（含实例类型与 UID 兜底）。 */
    public static boolean isBladeSpellTask(EntityMaid maid) {
        if (maid == null) {
            return false;
        }
        var task = maid.getTask();
        return task instanceof TaskBladeSpell
                || (task != null && UID.equals(task.getUid()));
    }

    @Override
    public MutableComponent getName() {
        return Component.translatable("task.tlm_bladespell.blade_spell");
    }

    @Override
    public ItemStack getIcon() {
        return BladeDriver.icon();
    }

    @Override
    public boolean isWeapon(EntityMaid maid, ItemStack stack) {
        return BladeDriver.isBlade(stack);
    }

    /**
     * 双持期间禁掉 TLM 的「工作餐」。
     *
     * <p>TLM 的 {@code MaidWorkMealTask} 默认把食物塞进副手：它先把副手原物存进 hideInv，
     * 再 {@code setItemInHand(OFF_HAND, 食物)}。也就是说不关掉它，女仆每次工作餐都会把
     * 第二把刀顶掉，双持判定随之掉线（实测日志里副手变成 cooked_beef 就是这个）。
     *
     * <p>代价：双持时不吃工作餐，工作餐好感度暂停；单持不受影响，野餐垫的家餐也不走这条钩子。
     */
    @Override
    public boolean enableEating(EntityMaid maid) {
        return !BladeDriver.isDualWielding(maid);
    }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createBrainTasks(EntityMaid maid) {
        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 构建战斗大脑：女仆={} 主手={}",
                    maid.getId(), maid.getMainHandItem().getItem());
        }
        List<Pair<Integer, BehaviorControl<? super EntityMaid>>> tasks = new ArrayList<>(5);

        // 4：索敌（含 TLM 强制索敌）→ 追击 → 脱战 → 出刀，全部用同一套目标判定。
        tasks.add(Pair.of(4, new MaidTargetBehavior()));
        tasks.add(Pair.of(4, new MaidChaseBehavior()));
        tasks.add(Pair.of(5, new MaidStopAttackBehavior()));
        tasks.add(Pair.of(5, new BladeAttackBehavior()));
        return tasks;
    }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createRideBrainTasks(EntityMaid maid) {
        List<Pair<Integer, BehaviorControl<? super EntityMaid>>> tasks = new ArrayList<>(3);
        tasks.add(Pair.of(4, new MaidTargetBehavior()));
        tasks.add(Pair.of(5, new MaidStopAttackBehavior()));
        tasks.add(Pair.of(5, new BladeAttackBehavior()));
        return tasks;
    }

    @Override
    public List<Pair<String, Predicate<EntityMaid>>> getConditionDescription(EntityMaid maid) {
        List<Pair<String, Predicate<EntityMaid>>> list = new ArrayList<>(1);
        list.add(Pair.of("mainhand_blade", (Predicate<EntityMaid>) m -> BladeDriver.isBlade(m.getMainHandItem())));
        return list;
    }

    @Override
    public String getMaidActionSummary() {
        return "SlashBlade combat";
    }
}