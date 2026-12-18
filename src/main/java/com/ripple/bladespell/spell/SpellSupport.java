/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.spell;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.combat.BladeDriver;
import com.ripple.bladespell.compat.pod.PodCompat;
import com.ripple.bladespell.network.SwingPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 法术辅助层（M2）：剑是主输出，法术只做四个战术插槽。
 *
 * <h2>为什么不做成行为树里的一个 Behavior</h2>
 * 女仆的大脑活动会在脱战、坐下、骑乘时切换，任务自带的 work 活动不一定每 tick 都被 tick；
 * 而法术需要在"没有目标"时也能自救。这里改成挂在实体 tick 上的每 tick 钩子
 * （{@link MaidSpellTicker}），和连段推进 {@code MaidComboTicker} 同一套做法，
 * 完全不碰已经验证过的索敌/追击行为树。
 *
 * <h2>怎么保证"剑为主"</h2>
 * <ul>
 *   <li>咒力只能靠挥刀（命中 +{@code chargeOnHit}）和击杀（+{@code chargeOnKill}）积累；</li>
 *   <li>铁魔法走独立的法杖 Pod 进程（不占挥刀窗口、不 lockSwing）；内置四法术仍占用一个挥刀窗口；</li>
 *   <li>每个法术有独立冷却，冷却比剑技长一个量级。</li>
 * </ul>
 */
public final class SpellSupport {

    /** 按 UUID 存施法状态，卸载时由 MaidLifecycleHandler 清。 */
    private static final Map<UUID, SpellState> STATES = new ConcurrentHashMap<>();

    /** 咒力存在实体的 ForgeData 里：存档重进不会清零，也不需要额外同步。 */
    private static final String TAG_CHARGE = "tlm_bladespell:spell_charge";

    /** 换世界/重载后 tickCount 归零，旧的时间戳会变成"永远等不到"。 */
    private static final int STALE_TICK_WINDOW = 400;

    /** 自救阈值：自己或主人血量低于这个比例就抬血。 */
    private static final float AID_HEALTH_RATIO = 0.4F;
    /** 主人在这个距离内才会被法术照顾。 */
    private static final double AID_OWNER_RANGE = 12.0D;

    /** 剑气最远距离。 */
    private static final double SOUL_EDGE_RANGE = 14.0D;
    /** 剑气只对残血目标放，避免变成常规输出手段。 */
    private static final float SOUL_EDGE_HEALTH_RATIO = 0.5F;

    /** 缚锁：5 格内 3 个以上 / 8 格内 2 个以上且目标在刀外。 */
    private static final double BIND_TIGHT_RANGE = 5.0D;
    private static final int BIND_TIGHT_COUNT = 3;
    private static final double BIND_LOOSE_RANGE = 8.0D;
    private static final int BIND_LOOSE_COUNT = 2;

    private static final class SpellState {
        /** -1 表示还没从 NBT 读过。 */
        int charge = -1;
        long nextRegenTick = Long.MIN_VALUE;
        /** 按 SpellType.ordinal() 索引，0 表示从未施放。 */
        final long[] readyAt = new long[SpellType.values().length];
    }

    private SpellSupport() {
    }

    private static SpellState state(EntityMaid maid) {
        SpellState s = STATES.computeIfAbsent(maid.getUUID(), k -> new SpellState());
        if (s.nextRegenTick != Long.MIN_VALUE && s.nextRegenTick - maid.tickCount > STALE_TICK_WINDOW) {
            s.nextRegenTick = Long.MIN_VALUE;
            for (int i = 0; i < s.readyAt.length; i++) {
                s.readyAt[i] = 0L;
            }
        }
        for (int i = 0; i < s.readyAt.length; i++) {
            if (s.readyAt[i] - maid.tickCount > STALE_TICK_WINDOW) {
                s.readyAt[i] = 0L;
            }
        }
        return s;
    }

    public static void forget(EntityMaid maid) {
        STATES.remove(maid.getUUID());
    }

    // ---------------------------------------------------------------- 咒力（对外）

    public static int maxCharge() {
        return Config.SPELL_CHARGE_MAX.get();
    }

    public static int chargeOf(EntityMaid maid) {
        return charge(maid, state(maid));
    }

    /** 够就扣，不够返回 false。铁魔法层和内置四法术共用这一个池子。 */
    public static boolean trySpend(EntityMaid maid, int cost) {
        SpellState s = state(maid);
        int have = charge(maid, s);
        if (have < cost) {
            return false;
        }
        addCharge(maid, s, -cost);
        return true;
    }

    /** 施法起手失败时退款：扣了咒力却没放出法术，不能白扣。 */
    public static void refund(EntityMaid maid, int amount) {
        if (amount <= 0) {
            return;
        }
        addCharge(maid, state(maid), amount);
    }

    // ---------------------------------------------------------------- 咒力

    private static int charge(EntityMaid maid, SpellState s) {
        if (s.charge < 0) {
            CompoundTag data = maid.getPersistentData();
            if (data.contains(TAG_CHARGE)) {
                s.charge = clampCharge(data.getInt(TAG_CHARGE));
            } else {
                // 初始值也要落盘：否则女仆在第一次涨/掉咒力之前被卸载，
                // 下次加载又回到初始值，存档里的咒力对不上
                s.charge = clampCharge(Config.SPELL_CHARGE_START.get());
                data.putInt(TAG_CHARGE, s.charge);
            }
        }
        return s.charge;
    }

    private static int clampCharge(int value) {
        return Math.max(0, Math.min(Config.SPELL_CHARGE_MAX.get(), value));
    }

    private static void addCharge(EntityMaid maid, SpellState s, int delta) {
        int next = clampCharge(charge(maid, s) + delta);
        if (next == s.charge) {
            return;
        }
        s.charge = next;
        maid.getPersistentData().putInt(TAG_CHARGE, next);
    }

    /** 平A命中回咒：剑是唯一的"充电器"。 */
    public static void onBladeHit(EntityMaid maid) {
        if (!Config.ENABLE_SPELLS.get()) {
            return;
        }
        addCharge(maid, state(maid), Config.CHARGE_ON_HIT.get());
    }

    /** 击杀回咒：清怪越快，法术越跟得上。 */
    public static void onKill(EntityMaid maid) {
        if (!Config.ENABLE_SPELLS.get()) {
            return;
        }
        addCharge(maid, state(maid), Config.CHARGE_ON_KILL.get());
    }

    // ---------------------------------------------------------------- 主循环

    /**
     * 每 tick 调一次（服务端、剑咒任务、主手是拔刀剑）。
     */
    public static void tick(EntityMaid maid) {
        if (maid.level().isClientSide) {
            return;
        }
        if (!Config.ENABLE_SPELLS.get() || maid.isDeadOrDying()) {
            PodCompat.deactivate(maid);
            return;
        }
        if (maid.isMaidInSittingPose() || maid.isPassenger()) {
            PodCompat.deactivate(maid);
            return;
        }
        if (!BladeDriver.isBlade(maid.getMainHandItem())) {
            PodCompat.deactivate(maid);
            return;
        }

        SpellState s = state(maid);
        regen(maid, s);

        // Pod 独立战斗/施法层：
        // - 装了铁魔法且 useIronsSpellbooks=true：铁魔法法杖 Pod；
        // - 没装铁魔法：装了 TaCZ 走枪械 Pod，否则走弓/弩 Pod；
        // - Pod 被配置关闭，或装了铁魔法但关闭 useIronsSpellbooks：退回内置四法术。
        if (PodCompat.tryTickPod(maid)) {
            return;
        }

        // 正在挥刀/刚挥完的窗口里不插法术：法术只能替换下一刀，不能打断当前刀
        if (!BladeDriver.canAttackNow(maid)) {
            return;
        }
        // 决策每 4 tick 做一次就够：施法占用的是挥刀窗口，
        // 而每 tick 做一次范围查询（缚锁要数周围的怪）在女仆多的时候是纯浪费。
        if (maid.tickCount % 4 != 0) {
            return;
        }
        if (maid.hurtTime > 4) {
            return;
        }

        LivingEntity owner = maid.getOwner();
        for (SpellType type : SpellType.values()) {
            if (shouldCast(maid, owner, s, type)) {
                cast(maid, owner, s, type);
                return;
            }
        }
    }

    private static void regen(EntityMaid maid, SpellState s) {
        int max = Config.SPELL_CHARGE_MAX.get();
        if (charge(maid, s) >= max) {
            return;
        }
        int interval = Math.max(1, Config.CHARGE_REGEN_TICKS.get());
        if (s.nextRegenTick == Long.MIN_VALUE) {
            s.nextRegenTick = maid.tickCount + interval;
            return;
        }
        if (maid.tickCount >= s.nextRegenTick) {
            s.nextRegenTick = maid.tickCount + interval;
            addCharge(maid, s, 1);
        }
    }

    // ---------------------------------------------------------------- 决策

    private static boolean shouldCast(EntityMaid maid, LivingEntity owner, SpellState s, SpellType type) {
        if (!enabled(type)) {
            return false;
        }
        if (maid.tickCount < s.readyAt[type.ordinal()]) {
            return false;
        }
        if (charge(maid, s) < cost(type)) {
            return false;
        }

        LivingEntity target = maid.getTarget();
        return switch (type) {
            case FIRST_AID -> needsFirstAid(maid, owner);
            case WAR_CRY -> target != null
                    && target.isAlive()
                    && !maid.hasEffect(MobEffects.DAMAGE_BOOST);
            case BIND -> needsBind(maid, target);
            case SOUL_EDGE -> needsSoulEdge(maid, target);
        };
    }

    private static boolean needsFirstAid(EntityMaid maid, LivingEntity owner) {
        if (healthRatio(maid) <= AID_HEALTH_RATIO) {
            return true;
        }
        return owner != null
                && owner.isAlive()
                && healthRatio(owner) <= AID_HEALTH_RATIO
                && maid.distanceToSqr(owner) <= AID_OWNER_RANGE * AID_OWNER_RANGE;
    }

    private static boolean needsBind(EntityMaid maid, LivingEntity target) {
        if (countAttackable(maid, BIND_TIGHT_RANGE) >= BIND_TIGHT_COUNT) {
            return true;
        }
        if (target == null || !target.isAlive()) {
            return false;
        }
        // 目标在刀外、身边又不止一个敌人：先控住再贴上去
        double reach = BladeDriver.attackReach(maid);
        return maid.distanceToSqr(target) > reach * reach
                && maid.distanceToSqr(target) <= SOUL_EDGE_RANGE * SOUL_EDGE_RANGE
                && countAttackable(maid, BIND_LOOSE_RANGE) >= BIND_LOOSE_COUNT;
    }

    private static boolean needsSoulEdge(EntityMaid maid, LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        if (healthRatio(target) > SOUL_EDGE_HEALTH_RATIO) {
            return false;
        }
        double distSqr = maid.distanceToSqr(target);
        double reach = BladeDriver.attackReach(maid);
        return distSqr > reach * reach
                && distSqr <= SOUL_EDGE_RANGE * SOUL_EDGE_RANGE
                && maid.hasLineOfSight(target);
    }

    private static float healthRatio(LivingEntity entity) {
        float max = entity.getMaxHealth();
        return max <= 0.0F ? 0.0F : entity.getHealth() / max;
    }

    private static int countAttackable(EntityMaid maid, double range) {
        // Player 不是 Mob 的子类，getEntitiesOfClass(Mob.class) 本身就不会带出玩家
        List<Mob> list = maid.level().getEntitiesOfClass(Mob.class,
                maid.getBoundingBox().inflate(range),
                e -> e.isAlive() && maid.canAttack(e)
                        && maid.distanceToSqr(e) <= range * range);
        return list.size();
    }

    // ---------------------------------------------------------------- 施法

    private static void cast(EntityMaid maid, LivingEntity owner, SpellState s, SpellType type) {
        int price = cost(type);
        addCharge(maid, s, -price);
        s.readyAt[type.ordinal()] = maid.tickCount + cooldown(type);

        // 占住这个挥刀窗口：法术不能比平A更密
        BladeDriver.lockSwing(maid, type.castTicks);
        maid.getNavigation().stop();
        maid.swing(InteractionHand.MAIN_HAND);
        if (Config.SYNC_SWING.get()) {
            SwingPacket.send(maid, InteractionHand.MAIN_HAND);
        }
        LivingEntity target = maid.getTarget();
        if (target != null && target.isAlive()) {
            maid.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }

        switch (type) {
            case FIRST_AID -> castFirstAid(maid, owner);
            case WAR_CRY -> castWarCry(maid, owner);
            case BIND -> castBind(maid);
            case SOUL_EDGE -> castSoulEdge(maid, target);
        }

        notifyOwner(maid, owner, type);

        if (Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 施法={} 女仆={} 剩余咒力={} 目标={}",
                    type.id, maid.getId(), charge(maid, s), target == null ? "null" : target.getId());
        }
    }

    private static void castFirstAid(EntityMaid maid, LivingEntity owner) {
        // 自己缺血就先救自己；自己没事，说明是主人告急（距离已在 needsFirstAid 里判过）
        LivingEntity patient = maid;
        if (healthRatio(maid) > AID_HEALTH_RATIO
                && owner != null
                && owner.isAlive()
                && healthRatio(owner) <= AID_HEALTH_RATIO
                && maid.distanceToSqr(owner) <= AID_OWNER_RANGE * AID_OWNER_RANGE) {
            patient = owner;
        }
        patient.heal(8.0F);
        patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        patient.clearFire();

        if (maid.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() * 0.7D,
                    patient.getZ(), 10, 0.35D, 0.35D, 0.35D, 0.02D);
        }
        play(maid, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.2F);
    }

    private static void castWarCry(EntityMaid maid, LivingEntity owner) {
        applyWarCry(maid);
        if (owner != null
                && owner.isAlive()
                && maid.distanceToSqr(owner) <= AID_OWNER_RANGE * AID_OWNER_RANGE) {
            applyWarCry(owner);
        }
        if (maid.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.ENCHANT, maid.getX(), maid.getY() + 1.0D, maid.getZ(),
                    24, 0.6D, 0.8D, 0.6D, 0.4D);
        }
        play(maid, SoundEvents.EVOKER_PREPARE_ATTACK, 0.8F, 1.15F);
    }

    private static void applyWarCry(LivingEntity entity) {
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
        entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
    }

    private static void castBind(EntityMaid maid) {
        // 半径跟触发条件（8 格）保持一致，不做全屏控场
        List<Mob> victims = maid.level().getEntitiesOfClass(Mob.class,
                maid.getBoundingBox().inflate(BIND_LOOSE_RANGE),
                e -> e.isAlive() && maid.canAttack(e)
                        && maid.distanceToSqr(e) <= BIND_LOOSE_RANGE * BIND_LOOSE_RANGE);
        for (Mob victim : victims) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
            victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
            if (maid.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getY() + victim.getBbHeight() * 0.5D,
                        victim.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.01D);
            }
        }
        play(maid, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 0.9F);
    }

    private static void castSoulEdge(EntityMaid maid, LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return;
        }
        float damage = (float) Config.SOUL_EDGE_DAMAGE.get().doubleValue();

        // 剑气是独立一次伤害：不清无敌帧的话会被上一刀的 i-frame 吃掉
        target.invulnerableTime = 0;
        target.hurt(maid.damageSources().indirectMagic(maid, maid), damage);

        if (maid.level() instanceof ServerLevel server) {
            Vec3 from = maid.getEyePosition();
            Vec3 to = target.getEyePosition();
            Vec3 step = to.subtract(from);
            double length = step.length();
            if (length > 0.001D) {
                Vec3 unit = step.scale(1.0D / length);
                for (double d = 0.2D; d < length; d += 0.4D) {
                    Vec3 p = from.add(unit.scale(d));
                    server.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
            server.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(),
                    target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        play(maid, SoundEvents.TRIDENT_THROW, 0.8F, 1.3F);
    }

    private static void notifyOwner(EntityMaid maid, LivingEntity owner, SpellType type) {
        if (!Config.NOTIFY_OWNER.get() || !(owner instanceof ServerPlayer player)) {
            return;
        }
        player.displayClientMessage(
                Component.translatable("spell.tlm_bladespell." + type.id).withStyle(ChatFormatting.AQUA),
                true);
    }

    private static void play(EntityMaid maid, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        maid.level().playSound(null, maid.getX(), maid.getY(), maid.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }

    // ---------------------------------------------------------------- 配置读取

    private static boolean enabled(SpellType type) {
        return switch (type) {
            case FIRST_AID -> Config.FIRST_AID_ENABLE.get();
            case WAR_CRY -> Config.WAR_CRY_ENABLE.get();
            case BIND -> Config.BIND_ENABLE.get();
            case SOUL_EDGE -> Config.SOUL_EDGE_ENABLE.get();
        };
    }

    private static int cost(SpellType type) {
        return Math.max(0, switch (type) {
            case FIRST_AID -> Config.FIRST_AID_COST.get();
            case WAR_CRY -> Config.WAR_CRY_COST.get();
            case BIND -> Config.BIND_COST.get();
            case SOUL_EDGE -> Config.SOUL_EDGE_COST.get();
        });
    }

    private static int cooldown(SpellType type) {
        return Math.max(0, switch (type) {
            case FIRST_AID -> Config.FIRST_AID_COOLDOWN.get();
            case WAR_CRY -> Config.WAR_CRY_COOLDOWN.get();
            case BIND -> Config.BIND_COOLDOWN.get();
            case SOUL_EDGE -> Config.SOUL_EDGE_COOLDOWN.get();
        });
    }
}