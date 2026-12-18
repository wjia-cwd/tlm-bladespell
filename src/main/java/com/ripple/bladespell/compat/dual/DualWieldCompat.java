/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.compat.dual;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/**
 * 「双刃重铸」（double_edged_reforged）软依赖门面。
 *
 * 为什么要有这层：{@code DualWieldContext} / {@code DualWieldSlashBladeActions}
 * 都来自第三方模组，玩家没装时任何直接引用都会在类加载阶段扔 NoClassDefFoundError。
 * 这里把真实现塞进私有嵌套类 {@link Impl}，只有 {@link #LOADED} 为真时才会被首次加载。
 *
 * 关键事实（对 2.3.1 源码核对过）：
 * 1. {@code LivingEntityMixin} 把 {@code getMainHandItem()} 重定向到「激活刀上下文」，
 *    对任意 LivingEntity 生效，女仆同样吃这套；
 * 2. {@code DualWieldContext.withBlade} 里只有 {@code instanceof Player} 才换攻击属性，
 *    生物走「只切上下文」，正好适合我们；
 * 3. {@code AttackManagerMixin} 的副手伤害倍率与刀光 tag 也是按 LivingEntity 写的。
 *
 * 所以：把一次挥刀包进 {@code withOffhand(...)}，
 * {@code AttackManager.doMeleeAttack} 内部读到的 {@code getMainHandItem()} 就是副手刀，
 * 魂、耐久、连段、SA 全部自动算到副手刀头上，不需要复制任何战斗逻辑。
 */
public final class DualWieldCompat {

    private static final boolean LOADED = ModList.get().isLoaded("double_edged_reforged");

    private DualWieldCompat() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    /** 双持判定：主副手都是拔刀剑（且副手通过对方模组的标签门槛）。 */
    public static boolean isDualWielding(EntityMaid maid) {
        return LOADED && Impl.isDualWielding(maid);
    }

    /** 副手刀的伤害倍率（读对方配置，默认 0.75）。没装时退回 0.75。 */
    public static float offhandRatio() {
        return LOADED ? Impl.offhandRatio() : 0.75F;
    }

    /**
     * 在「副手刀是主手」的上下文里执行一段逻辑。
     * 作用域内 {@code maid.getMainHandItem()} 会返回副手刀，我们自己的记账必须用显式传入的 stack。
     */
    public static void withOffhand(EntityMaid maid, ItemStack stack, ISlashBladeState state, Runnable action) {
        if (LOADED) {
            Impl.withOffhand(maid, stack, state, action);
        } else {
            action.run();
        }
    }

    /** 当前正在结算的刀（刀光/SA 延迟结算时靠它认领击杀归属）。没有上下文时返回空。 */
    public static ItemStack activeBlade(EntityMaid maid) {
        return LOADED ? Impl.activeBlade(maid) : ItemStack.EMPTY;
    }

    private static final class Impl {

        private static boolean isDualWielding(EntityMaid maid) {
            return com.cloudy.doubleedgedreforged.DualWieldSlashBladeActions.isDualWielding(maid);
        }

        private static float offhandRatio() {
            return com.cloudy.doubleedgedreforged.Config.offhandDamageMultiplier.get().floatValue();
        }

        private static void withOffhand(EntityMaid maid, ItemStack stack, ISlashBladeState state, Runnable action) {
            com.cloudy.doubleedgedreforged.DualWieldContext.withBlade(
                    maid, stack, state, net.minecraft.world.entity.EquipmentSlot.OFFHAND, action);
        }

        private static ItemStack activeBlade(EntityMaid maid) {
            com.cloudy.doubleedgedreforged.DualWieldContext.BladeContext ctx =
                    com.cloudy.doubleedgedreforged.DualWieldContext.activeBladeContext();
            return ctx != null && ctx.matches(maid) ? ctx.stack() : ItemStack.EMPTY;
        }
    }
}