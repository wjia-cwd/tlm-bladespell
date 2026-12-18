/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell;

import com.github.tartaricacid.touhoulittlemaid.init.InitEntities;
import com.mojang.logging.LogUtils;
import com.ripple.bladespell.combat.MaidAttackInterceptor;
import com.ripple.bladespell.combat.MaidComboTicker;
import com.ripple.bladespell.combat.MaidDebugHandler;
import com.ripple.bladespell.combat.MaidLifecycleHandler;
import com.ripple.bladespell.combat.MaidSoulHandler;
import com.ripple.bladespell.command.BladeCommand;
import com.ripple.bladespell.compat.SiblingMods;
import com.ripple.bladespell.compat.curios.CuriosCompat;
import com.ripple.bladespell.compat.irons.IronsCompat;
import com.ripple.bladespell.compat.irons.IronsPodEvents;
import com.ripple.bladespell.compat.pod.PodCompat;
import com.ripple.bladespell.compat.pod.PodEvents;
import com.ripple.bladespell.compat.tacz.TaczCompat;
import com.ripple.bladespell.item.ModItems;
import com.ripple.bladespell.network.NetworkHandler;
import com.ripple.bladespell.spell.MaidSpellBookWatcher;
import com.ripple.bladespell.spell.MaidSpellTicker;
import mods.flammpfeil.slashblade.registry.ModAttributes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.eventbus.api.IEventBus;
import org.slf4j.Logger;

/**
 * 女仆：剑咒 / Maid: Blade & Spell
 *
 * 设计目标：以拔刀剑战斗为主循环，法术作为战术插槽；
 * 安装「双刃重铸」时，女仆获得同源的双持语义。
 */
@Mod(BladeSpellMod.MOD_ID)
public final class BladeSpellMod {

    public static final String MOD_ID = "tlm_bladespell";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BladeSpellMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.register(modBus);
        NetworkHandler.register();
        MinecraftForge.EVENT_BUS.register(MaidSoulHandler.class);
        MinecraftForge.EVENT_BUS.register(MaidAttackInterceptor.class);
        MinecraftForge.EVENT_BUS.register(MaidComboTicker.class);
        MinecraftForge.EVENT_BUS.register(MaidSpellTicker.class);
        MinecraftForge.EVENT_BUS.register(MaidDebugHandler.class);
        MinecraftForge.EVENT_BUS.register(MaidLifecycleHandler.class);
        MinecraftForge.EVENT_BUS.register(BladeCommand.class);
        // 书源变化即时生效：换书 / 换背包 / 换饰品 / 捡到书
        MinecraftForge.EVENT_BUS.register(new MaidSpellBookWatcher());
        CuriosCompat.registerEvents();
        PodEvents.register();
        if (IronsCompat.isLoaded()) {
            // 软化依赖：真正引用 io.redspace.* 的类只在这里被触达
            IronsPodEvents.register();
            LOGGER.info("[剑咒] 铁魔法 Pod 事件已注册（法杖属性/投射物改道/客户端同步）");
        } else if (TaczCompat.isLoaded()) {
            LOGGER.info("[剑咒] 未检测到铁魔法：Pod 使用枪械分支（TaCZ）");
        } else {
            LOGGER.info("[剑咒] 未检测到铁魔法与 TaCZ：Pod 使用弓/弩分支");
        }
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        // 配置此时还没加载，activeKind() 依赖 useIronsSpellbooks，必须等配置加载事件再打印
        modBus.addListener(this::onModConfigEvent);
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onEntityAttributeModification);
        LOGGER.info("[剑咒] 女仆拔刀剑体系已装载（补魂/近战接管/法术插槽已注册）");
        if (SiblingMods.any()) {
            LOGGER.info("[剑咒] 同装检测：{} —— 已避让：主手连段 tickAction 交给对方（防刀光/音效双放）、"
                            + "渲染层只接管剑咒任务女仆且对拔刀之招的渲染层条件让出"
                            + "{}；两个模组会各自注册一条「女仆拔刀剑」任务，按你选的任务走",
                    SiblingMods.describe(),
                    SiblingMods.truePowerOfMaid()
                            ? "；True POWER of Maid 对本任务女仆的全局 tick/击杀增魂/受击强制索敌已屏蔽（防魂翻倍与打断战斗行为）"
                            : "");
        }
    }

    private void onModConfigEvent(ModConfigEvent event) {
        if (event.getConfig().getSpec() == Config.SPEC) {
            LOGGER.info("[剑咒] Pod 当前模式：{}", PodCompat.activeKind());
        }
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(CuriosCompat::registerPlayerBaubles);
    }

    /**
     * 拔刀剑模组默认只给玩家挂 {@code slashblade:slashblade_damage} 倍率属性，
     * 女仆实体没有这条属性；这里补挂上，咒刃勾玉与 SlashBlade 原生倍率才能对女仆生效。
     */
    private void onEntityAttributeModification(EntityAttributeModificationEvent event) {
        Attribute slashDamage = ModAttributes.getSlashBladeDamage();
        if (!event.has(InitEntities.MAID.get(), slashDamage)) {
            event.add(InitEntities.MAID.get(), slashDamage);
            LOGGER.info("[剑咒] 已为女仆实体注册拔刀剑伤害倍率属性 slashblade_damage");
        }
    }
}