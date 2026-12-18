/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.client;

import com.github.tartaricacid.touhoulittlemaid.compat.slashblade.SlashBladeRender;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.processor.ILocationBone;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.GeoLayerRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.IGeoEntityRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.animated.ILocationModel;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.util.RenderUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ripple.bladespell.BladeSpellMod;
import com.ripple.bladespell.Config;
import com.ripple.bladespell.compat.dual.DualWieldCompat;
import com.ripple.bladespell.task.TaskBladeSpell;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.init.DefaultResources;
import mods.flammpfeil.slashblade.registry.ComboStateRegistry;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.TimeValueHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.IForgeRegistry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 女仆单持 / 双持拔刀剑的刀身渲染层。
 *
 * <p>解决什么问题：TLM 原生的 {@code SlashBladeRender} 里，主手刀只有「拔刀后 5 tick 一段固定旋转」，
 * 副手刀 {@code renderMaidOffhandSlashBlade} 更是完全不读 lastActionTime —— 永远静态挂在腰上。
 * 所以战斗时看不到真正的挥砍动作，只有伤害数字在跳。
 *
 * <p>做法（沿用「拔刀之招双持统一版」与「真正的力量」的思路）：
 * <ol>
 *   <li>手臂骨骼不动，只播 TLM 通用挥手；刀身的挥砍轨迹由 VMD 采样出的增量
 *       单独作用在刀身矩阵上；</li>
 *   <li>刀身在「腰位矩阵」和「手位矩阵」之间按出鞘进度插值，脱战自动收回；</li>
 *   <li><b>双刀 VMD 双臂共享</b>：native 双持由主手驱动的是 dual_* 状态，一次采样把
 *       right arm 给主手刀、left arm 给副手刀（同双刃重铸玩家侧）；dash 等交替步骤里
 *       副手状态仍独立更新时，才退回每只手各自解析各自 combo 的 right/left 通道；</li>
 *   <li><b>拔刀剑原生 motionLoc VMD</b>（2.2.2）：单持、SA、次元斩等没有双刀对应项的状态，
 *       用拔刀剑自己给玩家播的 bladeholder VMD 采 {@code hardpointA} 刀身骨骼相对矩阵，
 *       换算成旋转增量加到刀身矩阵上，单持主手刀也能按连段挥砍。</li>
 * </ol>
 */
public final class GeoLayerMaidBladeRenderer<T extends Mob, R extends IGeoEntityRenderer<T>> extends GeoLayerRenderer<T, R> {

    private static final Map<UUID, DrawState> STATES = new ConcurrentHashMap<>();
    private static final Set<UUID> LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> BONE_LOGGED = ConcurrentHashMap.newKeySet();

    /** 脱战后保持出鞘多少 tick */
    private static final long HOLD_TICKS = 20L;
    /** 出鞘过渡 tick */
    private static final long DRAW_TICKS = 3L;
    /** 收鞘过渡 tick */
    private static final long SHEATHE_TICKS = 6L;
    /** 判定「还在战斗」的宽限 tick */
    private static final long COMBAT_GRACE = 6L;

    private static final float WAIST_SCALE = 0.01F;
    private static final float HAND_SCALE = 1.0F / 128.0F;
    private static final float ROT_LIMIT = 85.0F;
    /** 低于这个出鞘进度就当作收鞘：不画刀身、不采样 VMD */
    private static final float DRAW_EPS = 0.02F;
    /** 超过这个距离的女仆整层跳过（64 格外看不清刀身细节，省掉每帧 VMD 采样） */
    private static final double MAX_RENDER_DISTANCE = 64.0D;

    public GeoLayerMaidBladeRenderer(R renderer) {
        super(renderer);
    }

    @Override
    public GeoLayerRenderer<T, R> copy(R renderer) {
        return new GeoLayerMaidBladeRenderer<>(renderer);
    }

    /**
     * 本层是否接管这只女仆的刀身渲染。
     * 客户端 mixin 也读这个方法来决定要不要跳过 TLM 原生持物层，两边必须同一个判据。
     */
    public static boolean shouldOwnRendering(EntityMaid maid) {
        if (maid == null || !Config.BLADE_ANIMATION.get()) {
            return false;
        }
        // 0.9.1：只管剑咒任务的女仆。同装拔刀之招 / True POWER of Maid 时它们有自己的任务和刀身动画，
        // 以前这里没有任务判定，会把别人任务的女仆也按我们的理解重画一遍（双倍刀影）。
        if (!isBladeSpellTask(maid)) {
            return false;
        }
        // 2.2.0：单持也接管；副手不是刀时只接管主手，副手物品交还 TLM 原生持物层
        return ownsMainhandBlade(maid) || ownsOffhandBlade(maid);
    }

    /** 这把刀是否由本层绘制（mixin 用它单独跳过 TLM 原生主手拔刀剑渲染）。 */
    public static boolean ownsMainhandBlade(EntityMaid maid) {
        return baseOwns(maid) && isBlade(maid.getItemBySlot(EquipmentSlot.MAINHAND));
    }

    /** 副手刀是否由本层绘制；副手是普通物品时返回 false，保留 TLM 原生的持物渲染。 */
    public static boolean ownsOffhandBlade(EntityMaid maid) {
        return baseOwns(maid) && isBlade(maid.getItemBySlot(EquipmentSlot.OFFHAND));
    }

    private static boolean baseOwns(EntityMaid maid) {
        // 超过 MAX_RENDER_DISTANCE 时本层整层跳过，必须同时把接管权交还 TLM 原生持物层，
        // 否则 mixin 仍跳过原生渲染、这里又不画，64 格外会出现整把刀消失。
        return maid != null && Config.BLADE_ANIMATION.get() && isBladeSpellTask(maid) && !isTooFar(maid);
    }

    private static boolean isBladeSpellTask(EntityMaid maid) {
        return TaskBladeSpell.isBladeSpellTask(maid);
    }

    private static boolean isBlade(ItemStack stack) {
        return !stack.isEmpty() && stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().isPresent();
    }

    /** 客户端实体离开世界时清掉这份渲染状态（由 ClientLifecycle 调用），避免 UUID 键的表随游戏时长无限堆积。 */
    public static void forget(EntityMaid maid) {
        UUID id = maid.getUUID();
        STATES.remove(id);
        LOGGED.remove(id);
        BONE_LOGGED.remove(id);
    }

    /** 退出存档时整表清空，避免切换世界后残留旧的挥刀状态/调试探针标记。 */
    public static void clear() {
        STATES.clear();
        LOGGED.clear();
        BONE_LOGGED.clear();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void render(PoseStack pose, MultiBufferSource buffer, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(entity instanceof EntityMaid maid)) {
            return;
        }
        if (!shouldOwnRendering(maid)) {
            STATES.remove(maid.getUUID());
            return;
        }
        if (isTooFar(maid)) {
            return;
        }
        // 这层只挂在女仆渲染器上，T 实际就是 EntityMaid；泛型上没法直接证明，强转一次
        ILocationModel model = this.getLocationModel((T) maid);
        if (model == null) {
            return;
        }
        ItemStack main = maid.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack off = maid.getItemBySlot(EquipmentSlot.OFFHAND);

        // 模型没有手骨骼（极少数自定义模型）时退回 TLM 原生渲染，至少刀还在
        if (model.leftHandBones().isEmpty() || model.rightHandBones().isEmpty()) {
            SlashBladeRender.renderMaidMainhandSlashBlade(maid, model, pose, buffer, light, main, partialTicks);
            SlashBladeRender.renderMaidOffhandSlashBlade(model, pose, buffer, light, off);
            return;
        }

        DrawState state = STATES.computeIfAbsent(maid.getUUID(), id -> new DrawState());
        boneCensus(maid, model);
        float draw = updateDraw(maid, state);
        boolean drawn = draw > DRAW_EPS;

        // 已经收刀且不在战斗：刀身不可见，直接跳过 VMD 采样（每帧两次双刀采样不便宜）
        if (drawn) {
            sampleArmPose(maid, state, partialTicks);
        }
        probe(maid, state, draw);

        if (!drawn) {
            // 收鞘（待机）：整把刀交回 TLM 原生渲染。
            // 0.7.2 之后这里只画了 "sheath" 组，但刀柄和刀身都在 "blade" 组里
            // （blade.obj 里 sheath 的 X 只到 -35，blade 还多出一截到 +41 的柄），
            // 光画 sheath 在画面上就是一根没有柄的光杆，看着就是「刀没了」。
            // 原生 renderSlashBlade 是 sheath + blade + luminous 一起画，0.6.x 一直如此。
            SlashBladeRender.renderMaidMainhandSlashBlade(maid, model, pose, buffer, light, main, partialTicks);
            SlashBladeRender.renderMaidOffhandSlashBlade(model, pose, buffer, light, off);
            return;
        }

        renderSheath(pose, buffer, light, main, model, false);
        renderSheath(pose, buffer, light, off, model, true);

        boolean wrist = Config.WRIST_MOTION.get();
        if (!renderBlade(pose, buffer, light, main, model, false, draw, wrist ? state.rightDelta : null, state)) {
            SlashBladeRender.renderMaidMainhandSlashBlade(maid, model, pose, buffer, light, main, partialTicks);
        }
        if (!renderBlade(pose, buffer, light, off, model, true, draw, wrist ? state.leftDelta : null, state)) {
            SlashBladeRender.renderMaidOffhandSlashBlade(model, pose, buffer, light, off);
        }

        if (draw > 0.5F && LOGGED.add(maid.getUUID()) && Config.DEBUG.get()) {
            BladeSpellMod.LOGGER.info("[剑咒] 刀身渲染已接管 maid={} 出鞘 双持={}",
                    maid.getUUID(), DualWieldCompat.isDualWielding(maid));
        }
    }

    // ------------------------------------------------------------------ 出鞘状态机

    private static boolean isTooFar(EntityMaid maid) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        return player != null && player.distanceToSqr(maid) > MAX_RENDER_DISTANCE * MAX_RENDER_DISTANCE;
    }

    /**
     * 每只女仆只打一次骨骼普查。
     *
     * <p>手骨 / 腰骨 locator 是这层渲染的锚点，模型包里缺哪个都会直接影响刀的位置：
     * 手骨缺失 → 刀拿不到手的矩阵；腰骨缺失 → 刀鞘会退到 TLM 的默认坐标（±0.25, 1.25）。
     * 与其等观感反馈，不如第一次渲染就把这四个数打进日志。
     */
    private static void boneCensus(EntityMaid maid, ILocationModel model) {
        if (!Config.DEBUG.get() || !BONE_LOGGED.add(maid.getUUID())) {
            return;
        }
        BladeSpellMod.LOGGER.info("[剑咒][骨骼] maid={} 手骨 左={} 右={} 腰骨 左={} 右={}",
                maid.getId(), model.leftHandBones().size(), model.rightHandBones().size(),
                model.leftWaistBones().size(), model.rightWaistBones().size());
    }

    /** 两只手里任意一把在最近 6 tick 内动过，就算还在战斗。客户端 mixin 也用它。 */
    public static boolean isCombatActive(EntityMaid maid) {
        if (maid.swinging) {
            return true;
        }
        long now = maid.level().getGameTime();
        return recentlyActed(maid, maid.getItemBySlot(EquipmentSlot.MAINHAND), now)
                || recentlyActed(maid, maid.getItemBySlot(EquipmentSlot.OFFHAND), now);
    }

    private static boolean recentlyActed(EntityMaid maid, ItemStack stack, long now) {
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null || state.getLastActionTime() <= 0L) {
            return false;
        }
        long delta = now - state.getLastActionTime();
        return delta >= 0L && delta <= COMBAT_GRACE;
    }

    private static float updateDraw(EntityMaid maid, DrawState state) {
        long now = maid.level().getGameTime();
        if (isCombatActive(maid)) {
            if (now - state.lastActiveTick > 4L) {
                state.activeStartTick = now;
            }
            state.lastActiveTick = now;
        }
        long idle = now - state.lastActiveTick;
        if (idle < HOLD_TICKS) {
            return clamp((now - state.activeStartTick + 1L) / (float) DRAW_TICKS, 0.0F, 1.0F);
        }
        return clamp(1.0F - (idle - HOLD_TICKS) / (float) SHEATHE_TICKS, 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------ VMD 采样

    private static void sampleArmPose(EntityMaid maid, DrawState state, float partialTicks) {
        boolean dualWielding = DualWieldCompat.isDualWielding(maid);
        Motion mainMotion = resolveMotion(maid, maid.getItemBySlot(EquipmentSlot.MAINHAND),
                partialTicks, dualWielding);
        Motion offMotion = resolveMotion(maid, maid.getItemBySlot(EquipmentSlot.OFFHAND),
                partialTicks, dualWielding);
        float factor = state.decayFactor();

        // 2.1.4：native 双持由主手统一驱动，副手刀的 comboSeq 不再更新（拿不到自己的动作）。
        // 双刃重铸的 dual_* VMD 本来就录了左右两臂，一次采样同时喂给两把刀——与双刃重铸玩家侧
        // DualBladeRenderHelper.renderDualBladesInHands 一致：主手取 rightArm、副手取 leftArm。
        // dash 等固定步骤交替预设中副手仍有自己的 combo 状态（offMotion != null），继续各手独立采样。
        if (mainMotion != null && offMotion == null
                && DualMotionSampler.hasDualMotion(mainMotion.combo())) {
            if (sampleDual(mainMotion, state)) {
                if (Config.DEBUG.get()) {
                    String desc = mainMotion.describe();
                    state.info[0] = desc + " rot=" + magnitude(state.rightDelta, 0)
                            + " pos=" + magnitude(state.rightDelta, 3);
                    state.info[1] = desc + "·左臂 rot=" + magnitude(state.leftDelta, 0)
                            + " pos=" + magnitude(state.leftDelta, 3);
                }
                return;
            }
        }

        boolean mainOk = sampleMotion(mainMotion, state.rightDelta, true, state, 0);
        boolean offOk = sampleMotion(offMotion, state.leftDelta, false, state, 1);
        // 没出刀的那只手平滑回零，避免上一刀的姿势僵在半空
        if (!mainOk) {
            decay(state.rightDelta, factor);
        }
        if (!offOk) {
            decay(state.leftDelta, factor);
        }
    }

    /** 一次采样双臂 VMD：right arm 给主手刀、left arm 给副手刀。 */
    private static boolean sampleDual(Motion motion, DrawState state) {
        if (!DualMotionSampler.sampleDeltas(motion.combo(), motion.elapsedMs(),
                state.scratchRight, state.scratchLeft)) {
            return false;
        }
        writeScaled(state.scratchRight, state.rightDelta);
        writeScaled(state.scratchLeft, state.leftDelta);
        return true;
    }

    private static boolean sampleMotion(Motion motion, float[] delta,
                                        boolean mainHand, DrawState state, int idx) {
        if (motion == null) {
            if (Config.DEBUG.get()) {
                state.info[idx] = "无动作";
            }
            return false;
        }
        // 复用 DrawState 里的两块 scratch，避免每帧每只手各 new 两个 float[6]
        float[] right = state.scratchRight;
        float[] left = state.scratchLeft;
        if (!sampleDeltas(motion, right, left)) {
            if (Config.DEBUG.get()) {
                state.info[idx] = "采样失败@" + motion.describe();
            }
            return false;
        }
        writeScaled(mainHand ? right : left, delta);
        // 探针字符串里带 String.format，是每帧每只手都会走的渲染热路径；只有 debug 打开才拼
        if (Config.DEBUG.get()) {
            state.info[idx] = motion.describe() + " rot=" + magnitude(delta, 0) + " pos=" + magnitude(delta, 3);
        }
        return true;
    }

    /** 双刀状态走双刃重铸的双臂 VMD；其余（单持 / SA / 次元斩等）走拔刀剑原生 motionLoc VMD。 */
    private static boolean sampleDeltas(Motion motion, float[] right, float[] left) {
        if (DualMotionSampler.hasDualMotion(motion.combo())) {
            return DualMotionSampler.sampleDeltas(motion.combo(), motion.elapsedMs(), right, left);
        }
        return SlashMotionSampler.sampleDeltas(motion.combo(), motion.elapsedMs(), right, left);
    }

    private static void writeScaled(float[] src, float[] dst) {
        // VMD 里录的是「整条手臂」的位移，而女仆的手臂只播通用挥手、并没有跟着 VMD 走。
        // 全量增量会让刀飞出手的轨迹，所以按比例收窄，只留手腕级的动作幅度。
        float scale = Config.WRIST_SCALE.get().floatValue();
        for (int i = 0; i < 6; i++) {
            dst[i] = src[i] * scale;
        }
    }

    /** 三个分量的绝对值之和，用来一眼看出「这只手到底动没动」。 */
    private static String magnitude(float[] a, int off) {
        float m = Math.abs(a[off]) + Math.abs(a[off + 1]) + Math.abs(a[off + 2]);
        return String.format("%.1f", m);
    }

    /**
     * 渲染探针：每 40 tick 打一行，用来从日志客观判断刀身动画有没有真的在跑。
     * 只在 debug 打开时输出，观感确认完就可以关掉。
     *
     * <p>重点看三个数：{@code 腕Y} 是手位矩阵的局部高度、{@code 腰Y} 是腰位的，
     * 两者应该明显不同（手比腰高）；如果刀看着不在手上而这个差值也接近 0，
     * 那就是手骨 locator 没取到，而不是数值标定问题。
     */
    private static void probe(EntityMaid maid, DrawState state, float draw) {
        if (!Config.DEBUG.get()) {
            return;
        }
        long now = maid.level().getGameTime();
        // 不能用 Long.MIN_VALUE 当哨兵：now - MIN_VALUE 会溢出成负数，判断恒成立，一行都打不出来
        if (state.probeTick != Long.MIN_VALUE && now - state.probeTick < 40L) {
            return;
        }
        state.probeTick = now;
        BladeSpellMod.LOGGER.info("[剑咒][渲染探针] maid={} 出鞘={} 战斗={} 腕Y={} 腰Y={} 主手[{}] 副手[{}] 刃向 主=({}) 副=({}) yaw={}",
                maid.getId(), String.format("%.2f", draw), isCombatActive(maid),
                String.format("%.3f", state.handY), String.format("%.3f", state.waistY),
                state.info[0], state.info[1],
                String.format("%.2f,%.2f,%.2f", state.dirMain[0], state.dirMain[1], state.dirMain[2]),
                String.format("%.2f,%.2f,%.2f", state.dirOff[0], state.dirOff[1], state.dirOff[2]),
                String.format("%.0f", maid.getYRot()));
    }

    private static void decay(float[] delta, float factor) {
        for (int i = 0; i < 6; i++) {
            delta[i] *= factor;
            if (Math.abs(delta[i]) < 0.01F) {
                delta[i] = 0.0F;
            }
        }
    }

    /**
     * 沿连段链走到「当前时刻真正处在的那一段」。
     * 服务端只同步 comboSeq + lastActionTime，中间经过的段要自己按 timeout 推。
     */
    private static Motion resolveMotion(EntityMaid maid, ItemStack stack, float partialTicks,
                                        boolean allowDualCounterpart) {
        ISlashBladeState bladeState = stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (bladeState == null) {
            return null;
        }
        IForgeRegistry<ComboState> registry = ComboStateRegistry.REGISTRY.get();
        ComboState none = ComboStateRegistry.NONE.get();
        ComboState current = registry.getValue(bladeState.getComboSeq());
        if (current == null) {
            current = none;
        }
        double elapsed = TimeValueHelper.getMSecFromTicks(
                Math.max(0L, maid.level().getGameTime() - bladeState.getLastActionTime()) + partialTicks);

        for (int i = 0; i < 32 && current != none && current.getTimeoutMS() < elapsed; i++) {
            elapsed -= current.getTimeoutMS();
            ResourceLocation next = current.getNextOfTimeout(maid);
            current = next == null ? none : registry.getValue(next);
            if (current == null) {
                current = none;
            }
        }
        if (current == none) {
            ResourceLocation root = bladeState.getComboRoot();
            current = root == null ? null : registry.getValue(root);
            if (current == null) {
                current = ComboStateRegistry.STANDBY.get();
            }
        }
        if (current == null) {
            return null;
        }
        elapsed = Math.max(0.0D, elapsed);

        ResourceLocation plainId = registry.getKey(current);
        if (DualMotionSampler.hasDualMotion(current)) {
            return new Motion(current, elapsed, plainId, null);
        }
        // 副手在 OFFHAND 上下文里出刀，双刃重铸不会重定向它的连段，
        // 状态还是裸刀 combo_aX。这里换成等价的双刀状态，并把时间按两段的帧跨度缩放。
        // 只有真的双持时才做这个映射；单持时直接走拔刀剑原生 motionLoc，避免借用双刀双臂动作。
        if (allowDualCounterpart) {
            ComboState counterpart = DualMotionSampler.dualCounterpart(plainId);
            if (counterpart != null && DualMotionSampler.hasDualMotion(counterpart)) {
                return new Motion(counterpart, elapsed * spanRatio(current, counterpart),
                        plainId, registry.getKey(counterpart));
            }
        }
        // 2.2.0：单持 / SA / 次元斩等没有双刀对应项的状态，用拔刀剑自带的 motionLoc VMD
        if (SlashMotionSampler.supports(current)) {
            return new Motion(current, elapsed, plainId, null);
        }
        return null;
    }

    private static double spanRatio(ComboState from, ComboState to) {
        double fromSpan = Math.abs(TimeValueHelper.getMSecFromFrames(from.getEndFrame())
                - TimeValueHelper.getMSecFromFrames(from.getStartFrame()));
        double toSpan = Math.abs(TimeValueHelper.getMSecFromFrames(to.getEndFrame())
                - TimeValueHelper.getMSecFromFrames(to.getStartFrame()));
        if (fromSpan <= 0.0D || toSpan <= 0.0D) {
            return 1.0D;
        }
        return toSpan / fromSpan;
    }

    // ------------------------------------------------------------------ 矩阵与绘制

    private void renderSheath(PoseStack pose, MultiBufferSource buffer, int light,
                              ItemStack stack, ILocationModel model, boolean offhand) {
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null) {
            return;
        }
        pose.pushPose();
        try {
            applyWaist(pose, model, offhand);
            ResourceLocation texture = state.getTexture().orElse(DefaultResources.resourceDefaultTexture);
            WavefrontObject obj = BladeModelManager.getInstance()
                    .getModel(state.getModel().orElse(DefaultResources.resourceDefaultModel));
            BladeRenderState.renderOverrided(stack, obj, "sheath", texture, pose, buffer, light);
            BladeRenderState.renderOverridedLuminous(stack, obj, "sheath_luminous", texture, pose, buffer, light);
        } finally {
            pose.popPose();
        }
    }

    private boolean renderBlade(PoseStack pose, MultiBufferSource buffer, int light, ItemStack stack,
                                ILocationModel model, boolean offhand, float draw, float[] delta, DrawState drawState) {
        ISlashBladeState state = stack.getCapability(CapabilitySlashBlade.BLADESTATE).resolve().orElse(null);
        if (state == null) {
            return false;
        }
        List<? extends ILocationBone> handBones = offhand ? model.leftHandBones() : model.rightHandBones();
        if (handBones.isEmpty()) {
            return false;
        }

        Matrix4f waist = drawState.waist;
        pose.pushPose();
        try {
            applyWaist(pose, model, offhand);
            waist.set(pose.last().pose());
        } finally {
            pose.popPose();
        }

        Matrix4f hand = drawState.hand;
        boolean degenerate;
        pose.pushPose();
        try {
            degenerate = applyHand(pose, offhand, handBones, delta, draw);
            hand.set(pose.last().pose());
        } finally {
            pose.popPose();
        }

        // 探针用：手位与腰位的局部高度。哪怕这一帧画不出来也先记下来，
        // 否则探针永远是 0，看不出到底是「没取到手骨」还是「取了但没画」
        drawState.handY = hand.m31();
        drawState.waistY = waist.m31();

        // 探针用：刀尖方向 = 手位矩阵作用在 blade 局部 (-1,0,0)（刀尖 = -X）上的单位向量（世界系）。
        // 0.8.1 修正：原先取的是矩阵的 -Z 轴，那其实是手骨系 +X（刃向朝侧面），不是刀尖方向。
        float dx = -hand.m00();
        float dy = -hand.m10();
        float dz = -hand.m20();
        float dirLen = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dirLen > 1.0E-4F) {
            dx /= dirLen;
            dy /= dirLen;
            dz /= dirLen;
        }
        float[] dir = offhand ? drawState.dirOff : drawState.dirMain;
        dir[0] = dx;
        dir[1] = dy;
        dir[2] = dz;

        if (degenerate) {
            // 模型里这条骨链带 0 缩放，矩阵是坏的，画出来只会是一团乱影，交给原生渲染
            return false;
        }

        Matrix4f blended = drawState.blended.set(waist).lerp(hand, smoothstep(draw));
        pose.pushPose();
        try {
            pose.last().pose().set(blended);
            Matrix3f normal = pose.last().normal();
            normal.set(blended);
            normal.invert();
            normal.transpose();

            ResourceLocation texture = state.getTexture().orElse(DefaultResources.resourceDefaultTexture);
            WavefrontObject obj = BladeModelManager.getInstance()
                    .getModel(state.getModel().orElse(DefaultResources.resourceDefaultModel));
            String part = state.isBroken() ? "blade_damaged" : "blade";
            BladeRenderState.renderOverrided(stack, obj, part, texture, pose, buffer, light);
            BladeRenderState.renderOverridedLuminous(stack, obj, part + "_luminous", texture, pose, buffer, light);
        } finally {
            pose.popPose();
        }
        return true;
    }

    private static void applyWaist(PoseStack pose, ILocationModel model, boolean offhand) {
        List<? extends ILocationBone> bones = offhand ? model.rightWaistBones() : model.leftWaistBones();
        if (!bones.isEmpty()) {
            RenderUtils.prepMatrixForLocator(pose, bones);
        } else {
            pose.translate(offhand ? 0.25D : -0.25D, 1.25D, 0.0D);
        }
        pose.translate(0.0D, 0.0D, -0.7D);
        pose.scale(WAIST_SCALE, WAIST_SCALE, WAIST_SCALE);
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
    }

    /**
     * 把手位矩阵摆到手上。
     *
     * <p><b>返回值是「矩阵坏了」而不是「成功」</b>：TLM 的
     * {@link RenderUtils#prepMatrixForLocator} 返回的是
     * {@code scaleMatrixForBone(...)} 的结果，也就是「这条骨链上有骨骼的三轴缩放全是 0」——
     * 那是模型坏了的标志，不是定位成功的标志。
     * TLM 自己的 {@code GeckoLayerMaidHeld} 也是按 {@code if (!scaleResult)} 才渲染物品的。
     * 0.7.2 我把它当成成功率判断，导致正常模型全被判定失败，刀整段不画了。
     */
    private static boolean applyHand(PoseStack pose, boolean offhand, List<? extends ILocationBone> bones,
                                     float[] delta, float draw) {
        boolean degenerate = RenderUtils.prepMatrixForLocator(pose, bones);
        if (delta != null && draw > 0.001F) {
            float s = smoothstep(clamp(draw, 0.0F, 1.0F));
            // 0.8.0：只吃 VMD 手臂的转动，不吃平移。手骨 locator 不会跟着 VMD 走，
            // 把手臂位移也叠上去刀柄就离开手心（实测 pos 到 8.2 → 平移 0.5 格）。
            pose.mulPose(Axis.XP.rotationDegrees(clamp(delta[0] * s, -ROT_LIMIT, ROT_LIMIT)));
            pose.mulPose(Axis.YP.rotationDegrees(clamp(delta[1] * s, -ROT_LIMIT, ROT_LIMIT)));
            pose.mulPose(Axis.ZP.rotationDegrees(clamp(delta[2] * s, -ROT_LIMIT, ROT_LIMIT)));
        }
        // 0.8.0：刀柄中心（blade 组 X=0，护手在 -35、柄尾在 +41）直接落在手骨 locator 原点上。
        // 原来这里是抄 dangdang 的 translate(±1/16, 0.125, -0.625) —— 那是 1.12 时代「手持物品」
        // 的摆法，套到 332 单位长的刀身模型上等于把刀抬到手心上方 0.625 格（10 像素），
        // 截图里刀飘在胸口、手却在身侧，就是这个偏移造成的。副手原先还多一个 (0.25, -0.15) 的补正，
        // 同样去掉，两只手都用同一个「握点在原点」的基准。
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(90.0F));
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        // 0.8.1：刀刃/刀背装反了 —— 绕刀身长轴（blade 组局部 X）翻 180°，只对调刀背与刀刃，
        // 刀尖方向（-Z）和握点不动。
        pose.mulPose(Axis.XP.rotationDegrees(180.0F));
        pose.scale(HAND_SCALE, HAND_SCALE, HAND_SCALE);
        return degenerate;
    }

    private static float smoothstep(float x) {
        float t = clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private record Motion(ComboState combo, double elapsedMs, ResourceLocation fromId, ResourceLocation toId) {
        /** 日志/探针里显示的名字：直接命中双刀状态时只有一段，映射出来的写成 {@code 裸刀→双刀}。 */
        String describe() {
            return toId == null ? String.valueOf(fromId) : fromId + "→" + toId;
        }
    }

    private static final class DrawState {
        private long lastActiveTick = Long.MIN_VALUE / 4;
        private long activeStartTick;
        private final float[] rightDelta = new float[6];
        private final float[] leftDelta = new float[6];
        /** VMD 采样的中转缓冲（每帧复用，别在渲染热路径里 new） */
        private final float[] scratchRight = new float[6];
        private final float[] scratchLeft = new float[6];
        private final String[] info = new String[]{"未采样", "未采样"};
        private long probeTick = Long.MIN_VALUE;
        private float handY;
        private float waistY;
        private final float[] dirMain = new float[]{0.0F, 0.0F, 0.0F};
        private final float[] dirOff = new float[]{0.0F, 0.0F, 0.0F};
        /** 渲染热路径复用的矩阵：waist/hand/blended 每帧每刀各用一次，不再 new */
        private final Matrix4f waist = new Matrix4f();
        private final Matrix4f hand = new Matrix4f();
        private final Matrix4f blended = new Matrix4f();

        /** 上一帧的时间戳，用来把衰减换算成与帧率无关的系数 */
        private long lastFrameNanos;
        /** 衰减时间常数（秒）：越小收得越快 */
        private static final double DECAY_TAU = 0.075D;

        /**
         * 按真实时间算衰减系数。
         *
         * 原来是每帧乘 0.72，帧率越高衰减越快 —— 60 帧和 200 帧下刀回中位的速度差三倍多，
         * 会出现「换台机器手感就不一样」的问题。
         */
        float decayFactor() {
            long now = System.nanoTime();
            double dt = lastFrameNanos == 0L ? 0.016D : (now - lastFrameNanos) / 1.0e9D;
            lastFrameNanos = now;
            dt = Math.max(0.0D, Math.min(0.2D, dt));
            return (float) Math.exp(-dt / DECAY_TAU);
        }
    }
}