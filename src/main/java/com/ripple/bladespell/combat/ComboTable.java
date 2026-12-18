/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.combat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.ripple.bladespell.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 女仆连招预设表（二期 2.1.2 起：原生状态树驱动）。
 *
 * <p>2.1.2 按「车万女仆：真正的力量（True POWER of Maid）」的连招实现改写：
 * 默认不再按写死的步骤列表出刀，而是跟随拔刀剑自己的 {@code ComboState} 状态图
 * （每次出刀取当前状态的 {@code getNext}，可推进时调 {@code ISlashBladeState#progressCombo}），
 * 因而自动支持 A1→A2→A3→A4/A4_EX→A5、A3_END→B1→…、双刃重铸重定向后的 dual 状态树等。
 *
 * <p>预设保留为「原生树 + 风格」：
 * <ul>
 *     <li>{@code native}（默认 / auto）：完整原生树，空中 / 快速斩 / 虚空斩分支受配置开关控制；</li>
 *     <li>{@code basic}：原生树但只走地面基础分支（不看特殊分支配置）；</li>
 *     <li>{@code arts}：同 native，但每一刀都尝试 SA（仍受 artsCooldown 与魂量约束）；</li>
 *     <li>{@code phantom}：同 native，进入 combo_a3 / dual_combo_a3 收尾状态时齐射幻影剑；</li>
 *     <li>{@code dash}：保留 2.1.0 的线性突进三连 a1 → a2 → piercing_just。</li>
 * </ul>
 *
 * <p>旧预设名 {@code dual} / {@code breaker} 兼容映射到 {@code native}。
 * SA 释放时机仍按刀数（artsEvery / artsEveryHit）+ 冷却（artsCooldown），不照搬 True POWER 的 CHARGE 表。
 */
public final class ComboTable {

    /** 女仆持久数据键：存预设完整 ID（如 {@code tlm_bladespell:phantom}）。 */
    public static final String NBT_KEY = "tlm_bladespell:combo";

    /** 命令与配置里的“自动”。 */
    public static final String AUTO = "auto";

    public static final ResourceLocation COMBO_A1 = new ResourceLocation("slashblade", "combo_a1");
    public static final ResourceLocation COMBO_A2 = new ResourceLocation("slashblade", "combo_a2");
    public static final ResourceLocation COMBO_A3 = new ResourceLocation("slashblade", "combo_a3");
    public static final ResourceLocation COMBO_C = new ResourceLocation("slashblade", "combo_c");
    public static final ResourceLocation DUAL_COMBO_A3 =
            new ResourceLocation("double_edged_reforged", "dual_combo_a3");
    public static final ResourceLocation DUAL_COMBO_C =
            new ResourceLocation("double_edged_reforged", "dual_combo_c");
    public static final ResourceLocation PIERCING_JUST = new ResourceLocation("slashblade", "piercing_just");

    public static final ResourceLocation NATIVE_ID = id("native");
    public static final ResourceLocation BASIC_ID = id("basic");
    public static final ResourceLocation ARTS_ID = id("arts");
    public static final ResourceLocation PHANTOM_ID = id("phantom");
    public static final ResourceLocation DASH_ID = id("dash");

    /** 推进方式：NATIVE = 跟拔刀剑状态树；STEPS = 固定步骤列表。 */
    public enum Mode {
        NATIVE,
        STEPS
    }

    /** 进入特定状态时额外触发的动作。 */
    public enum Finisher {
        NONE,
        /** 幻影剑齐射：向目标发射数把拔刀剑的召唤剑实体。 */
        PHANTOM_SWORDS
    }

    /**
     * 一个连招预设。NATIVE 模式 steps 为空；STEPS 模式 steps 至少 1 步。
     * {@code specialBranches} 为 false 时忽略空中 / 快速斩 / 虚空斩配置，只走地面基础树。
     */
    public record Entry(ResourceLocation id, Mode mode, List<ResourceLocation> steps,
                        boolean specialBranches, boolean artsEveryHit, Finisher finisher) {
        public String nameKey() {
            return "combo.tlm_bladespell." + id.getPath();
        }

        public boolean isNative() {
            return mode == Mode.NATIVE;
        }
    }

    private static final Map<ResourceLocation, Entry> ENTRIES;
    private static final Entry NATIVE_ENTRY;
    private static final Entry BASIC_ENTRY;

    private static final Set<String> JUDGEMENT_CUT_PATHS = Set.of(
            "judgement_cut", "judgement_cut_slash", "judgement_cut_sheath",
            "judgement_cut_slash_air", "judgement_cut_sheath_air",
            "judgement_cut_slash_just", "judgement_cut_slash_just2", "judgement_cut_slash_just_sheath",
            "judgement_cut_end");

    static {
        Map<ResourceLocation, Entry> map = new LinkedHashMap<>();
        NATIVE_ENTRY = new Entry(NATIVE_ID, Mode.NATIVE, List.of(), true, false, Finisher.NONE);
        map.put(NATIVE_ID, NATIVE_ENTRY);
        BASIC_ENTRY = new Entry(BASIC_ID, Mode.NATIVE, List.of(), false, false, Finisher.NONE);
        map.put(BASIC_ID, BASIC_ENTRY);
        map.put(ARTS_ID, new Entry(ARTS_ID, Mode.NATIVE, List.of(), true, true, Finisher.NONE));
        map.put(PHANTOM_ID, new Entry(PHANTOM_ID, Mode.NATIVE, List.of(), true, false, Finisher.PHANTOM_SWORDS));
        map.put(DASH_ID, new Entry(DASH_ID, Mode.STEPS, List.of(COMBO_A1, COMBO_A2, PIERCING_JUST),
                false, false, Finisher.NONE));
        ENTRIES = Collections.unmodifiableMap(map);
    }

    private ComboTable() {
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation("tlm_bladespell", path);
    }

    public static Collection<Entry> all() {
        return ENTRIES.values();
    }

    public static Entry basic() {
        return BASIC_ENTRY;
    }

    public static Entry nativePreset() {
        return NATIVE_ENTRY;
    }

    public static Entry entry(ResourceLocation id) {
        return id == null ? null : ENTRIES.get(id);
    }

    /** 按短名（{@code phantom}）或完整 ID 查预设；{@code auto} 与未知值返回 null；旧名 dual/breaker 映射到 native。 */
    public static Entry byName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty() || AUTO.equals(name)) {
            return null;
        }
        String path = name.contains(":") ? name.substring(name.indexOf(':') + 1) : name;
        if ("dual".equals(path) || "breaker".equals(path)) {
            return NATIVE_ENTRY;
        }
        if (!name.contains(":")) {
            name = "tlm_bladespell:" + name;
        }
        return ENTRIES.get(ResourceLocation.tryParse(name));
    }

    /** 命令补全用：auto + 所有预设短名。 */
    public static List<String> commandNames() {
        return List.of(AUTO, NATIVE_ID.getPath(), BASIC_ID.getPath(), ARTS_ID.getPath(),
                PHANTOM_ID.getPath(), DASH_ID.getPath());
    }

    /**
     * 解析该女仆当前生效的连招预设。永不返回 null。
     * 优先级：女仆持久数据 → 配置 combat.maidComboPreset → auto（= native）。
     */
    public static Entry resolve(EntityMaid maid) {
        CompoundTag data = maid.getPersistentData();
        String stored = data.getString(NBT_KEY);
        Entry picked = byName(stored);
        if (picked != null) {
            return picked;
        }
        Entry configured = byName(Config.COMBO_PRESET.get());
        if (configured != null) {
            return configured;
        }
        return NATIVE_ENTRY;
    }

    /** 手动补刀光 / 动画判定的 A3：裸刀 combo_a3 与双刃重铸 dual_combo_a3。 */
    public static boolean isComboA3(ResourceLocation combo) {
        return combo != null && (combo.equals(COMBO_A3) || combo.equals(DUAL_COMBO_A3));
    }

    /** 收尾较长、需要多给几 tick 动画时间的 C 连段（刀光由 tickAction 自己放；含双刃重铸重定向后的 dual_combo_c）。 */
    public static boolean isComboC(ResourceLocation combo) {
        return COMBO_C.equals(combo) || DUAL_COMBO_C.equals(combo);
    }

    /** 突进收尾：piercing_just 的 tickAction 在前几 tick 自带前冲与范围攻击。 */
    public static boolean isDashFinisher(ResourceLocation combo) {
        return PIERCING_JUST.equals(combo);
    }

    /** 次元斩系状态（受 combat.nativeJudgementCut 开关控制）。 */
    public static boolean isJudgementCut(ResourceLocation combo) {
        return combo != null && "slashblade".equals(combo.getNamespace())
                && JUDGEMENT_CUT_PATHS.contains(combo.getPath());
    }
}