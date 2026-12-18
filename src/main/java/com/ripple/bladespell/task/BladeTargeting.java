/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.task;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;

/**
 * 剑咒的索敌规则：先走 TLM 的 maid.canAttack；如果它因为攻击名单/数据原因拒绝了
 * 一个中立生物，再按 TLM 原版 DefaultMonsterType 的三条强制索敌兜底。
 *
 * 这样「玩家攻击了它」「它攻击了玩家」「它攻击了女仆」不会因为 maid.canAttack
 * 的额外过滤而整条失效；同时玩家、村民、已驯服宠物、MaidNoAttack 仍然不会打。
 */
public final class BladeTargeting {

    private BladeTargeting() {
    }

    /** 索敌半径：家园模式按工作范围收紧，跟随模式放宽。 */
    public static double searchRange(EntityMaid maid) {
        return maid.isHomeModeEnable()
                ? Config.HOME_SEARCH_RANGE.get()
                : Config.SEARCH_RANGE.get();
    }

    public static boolean isValid(EntityMaid maid, LivingEntity target) {
        if (target == null || target == maid || !target.isAlive()) {
            return false;
        }
        if (maid.canAttack(target)) {
            return true;
        }
        return isForcedNeutral(maid, target);
    }

    /**
     * 只对「中立生物」兜底。敌对生物如果被 maid.canAttack 拒绝（例如攻击忽略名单），
     * 仍然尊重 TLM 的配置，不强行打。
     */
    private static boolean isForcedNeutral(EntityMaid maid, LivingEntity target) {
        if (!(target instanceof Mob)) {
            return false;
        }
        if (target instanceof Player || target instanceof ArmorStand || target instanceof Npc) {
            return false;
        }
        if (target instanceof TamableAnimal || target instanceof Enemy) {
            return false;
        }
        if (target.getCustomName() != null
                && target.getCustomName().getString().startsWith("MaidNoAttack")) {
            return false;
        }

        LivingEntity owner = maid.getOwner();
        if (owner != null) {
            if (target == owner.getLastHurtByMob()) {
                return true;
            }
            if (target == owner.getLastHurtMob()) {
                return true;
            }
        }
        return target == maid.getLastHurtByMob();
    }

    /**
     * 主人正在打的、正在打主人的、正在打女仆的，优先于附近随便一只怪。
     * 这样「玩家一动手，女仆就接上」不会因为旁边有更近的史莱姆而失效。
     */
    public static LivingEntity findForcedTarget(EntityMaid maid, double range) {
        LivingEntity owner = maid.getOwner();
        if (owner != null) {
            LivingEntity ownerAttacker = owner.getLastHurtByMob();
            LivingEntity ownerTarget = owner.getLastHurtMob();
            boolean attackerValid = isValidWithin(maid, ownerAttacker, range);
            boolean targetValid = isValidWithin(maid, ownerTarget, range);
            if (attackerValid && targetValid) {
                // 取更近的一次事件：刚打出去的目标 vs 刚打过来的目标。
                return owner.getLastHurtByMobTimestamp() >= owner.getLastHurtMobTimestamp()
                        ? ownerAttacker
                        : ownerTarget;
            }
            if (attackerValid) {
                return ownerAttacker;
            }
            if (targetValid) {
                return ownerTarget;
            }
        }
        LivingEntity maidAttacker = maid.getLastHurtByMob();
        if (isValidWithin(maid, maidAttacker, range)) {
            return maidAttacker;
        }
        return null;
    }

    public static Mob findNearest(EntityMaid maid, double range) {
        AABB area = maid.getBoundingBox().inflate(range);
        return maid.level().getEntitiesOfClass(Mob.class, area,
                        e -> isValidWithin(maid, e, range))
                .stream()
                .min(Comparator.comparingDouble(maid::distanceToSqr))
                .orElse(null);
    }

    private static boolean isValidWithin(EntityMaid maid, LivingEntity target, double range) {
        return isValid(maid, target) && maid.distanceToSqr(target) <= range * range;
    }
}