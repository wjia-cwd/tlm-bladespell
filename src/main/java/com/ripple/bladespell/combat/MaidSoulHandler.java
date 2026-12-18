/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.task.TaskBladeSpell;
import com.ripple.bladespell.spell.SpellSupport;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.entity.IShootable;
import mods.flammpfeil.slashblade.event.SlashBladeEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 女仆击杀给刀加 ProudSoul。
 *
 * 重锋原版的 {@code KillCounter#onXPDropping} 只认 {@code getAttackingPlayer()}，
 * 女仆击杀时该值为 null，所以刀上的魂不会涨；SA 用完就永久哑火。
 * 这里补一条「击杀者是女仆」的路径，并且只对剑咒任务的女生效，避免影响别的女仆拔刀剑模组。
 *
 * 注意：这个类不再用 @Mod.EventBusSubscriber，而是在 BladeSpellMod 构造里手动注册，
 * 避免某些加载顺序下注解扫描没挂上导致整条补魂逻辑静默失效。
 */
public final class MaidSoulHandler {

    private MaidSoulHandler() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!Config.MAID_SOUL_GAIN.get() && !Config.MAID_KILL_COUNT.get() && !Config.ENABLE_SPELLS.get()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        EntityMaid maid = resolveMaid(event.getSource());
        if (maid == null) {
            // 世界里绝大多数死亡都和女仆无关，这里不打日志，否则玩家每次击杀都会刷一行
            return;
        }
        if (!TaskBladeSpell.isBladeSpellTask(maid)) {
            var task = maid.getTask();
            if (Config.DEBUG.get()) {
                BladeSpellMod.LOGGER.info("[剑咒] 死亡事件跳过：女仆任务={}", task == null ? "null" : task.getUid());
            }
            return;
        }

        // 双持时击杀要记在「真正挥刀的那把」头上：
        // 刀光/SA 延迟结算时仍处在双持上下文里，优先取上下文；否则按上一次出刀的手兜底。
        ItemStack blade = BladeDriver.bladeForKill(maid);
        if (!BladeDriver.isBlade(blade)) {
            return;
        }

        // 击杀回咒：属于法术层，和魂/杀敌数的配置开关无关
        SpellSupport.onKill(maid);

        ISlashBladeState state = blade.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null) {
            return;
        }

        int souls = 0;
        if (Config.MAID_SOUL_GAIN.get()) {
            // 基础产量 + 生命加成，再封顶。
            // 原来只有 max(1, maxHealth/20)：僵尸 / 史莱姆这类 20 血以下的怪一律只给 1 魂，
            // 而 SA 一次要 20 魂，等于 20 杀才够一发 —— 实测 113 刀里 SA 被「魂不足」跳过 26 次。
            // 现在基础量可配（默认 10），生命加成保留成「血厚的怪更值钱」。
            int base = Config.SOUL_PER_KILL.get();
            if (Config.SOUL_HEALTH_BONUS.get()) {
                base += (int) (victim.getMaxHealth() / 20.0F);
            }
            base = Math.min(Config.MAX_SOUL_PER_KILL.get(), base);
            SlashBladeEvent.AddProudSoulEvent soulEvent = new SlashBladeEvent.AddProudSoulEvent(blade, state, base);
            MinecraftForge.EVENT_BUS.post(soulEvent);
            souls = Math.max(0, soulEvent.getNewCount());
        }
        if (souls > 0) {
            state.setProudSoulCount(state.getProudSoulCount() + souls);
        }

        // 杀敌数：重锋的 KillCounter#onLivingDeathEvent 判的是
        //   source.getEntity() instanceof LivingEntity && 主手带 BLADESTATE
        // 女仆也正是「LivingEntity + 主手刀」，所以它本来就会 +1；
        // 这里只补它统计不到的路径（刀光/SA 的 source 不是持刀生物本体），否则每次击杀 +2。
        boolean killCounted = false;
        if (Config.MAID_KILL_COUNT.get() && !slashBladeCountsKill(event.getSource(), blade)) {
            state.setKillCount(state.getKillCount() + 1);
            killCounted = true;
        }
        if (souls <= 0 && !killCounted) {
            return;
        }

        BladeDriver.writeStateToTag(blade, state);
        BladeDriver.syncMainHand(maid);

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 击杀={} 加魂={} 魂={} 杀敌数={}（{}） 刀耐久上限={} 击杀者={}",
                    victim.getName().getString(), souls, state.getProudSoulCount(),
                    state.getKillCount(), killCounted ? "本模组+1" : "SlashBlade 稍后记",
                    state.getMaxDamage(), maid.getName().getString());
        }
    }

    /**
     * 复刻 SlashBlade {@code KillCounter#onLivingDeathEvent} 的判定：
     * source.getEntity() 是 LivingEntity、且主手那格带 BLADESTATE capability 时，它已经记过一次。
     *
     * <p>必须把「我们打算记的那把刀」一起比：双持时主手读到的可能是上下文里的副手刀，
     * 不比对的话会出现「魂记在副手刀、杀敌数被主手刀拿走」的错位。
     * KillCounter 在 LOWEST 优先级、比我们晚跑，所以这里只能预测它会不会记、不可能回读结果。
     */
    private static boolean slashBladeCountsKill(DamageSource source, ItemStack credited) {
        Entity trueSource = source.getEntity();
        if (!(trueSource instanceof LivingEntity living)) {
            return false;
        }
        ItemStack held = living.getMainHandItem();
        if (held.isEmpty() || !held.getCapability(CapabilitySlashBlade.BLADESTATE).isPresent()) {
            return false;
        }
        return ItemStack.isSameItemSameTags(held, credited);
    }

    /**
     * 普通近战击杀的 source entity 是女仆本人；
     * 连段刀光/SA 击杀的 source 可能是 EntitySlashEffect 或弹射物，需要顺着 owner/shooter 找女仆。
     */
    private static EntityMaid resolveMaid(DamageSource source) {
        Entity entity = source.getEntity();
        if (entity instanceof EntityMaid maid) {
            return maid;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof EntityMaid maid) {
            return maid;
        }
        EntityMaid fromProjectile = resolveProjectile(entity);
        return fromProjectile != null ? fromProjectile : resolveProjectile(direct);
    }

    private static EntityMaid resolveProjectile(Entity entity) {
        if (entity instanceof Projectile projectile) {
            if (projectile.getOwner() instanceof EntityMaid maid) {
                return maid;
            }
        }
        if (entity instanceof IShootable shootable && shootable.getShooter() instanceof EntityMaid maid) {
            return maid;
        }
        return null;
    }
}