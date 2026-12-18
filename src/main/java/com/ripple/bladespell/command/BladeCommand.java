/*
 * Maid: Blade & Spell (tlm_bladespell)
 * Copyright (C) 2026 Ripple
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.ripple.bladespell.command;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.ripple.bladespell.combat.ComboTable;
import com.ripple.bladespell.task.TaskBladeSpell;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Locale;

/**
 * /tlm_bladespell combo list|set &lt;preset&gt;
 *
 * <p>作用于命令执行位置 16 格内最近的、处于「剑咒战斗」任务的存活女仆。
 * 预设写入女仆持久数据（{@link ComboTable#NBT_KEY}），优先级高于公共配置。
 */
public final class BladeCommand {

    private static final double SEARCH_RADIUS = 16.0D;

    private BladeCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("tlm_bladespell")
                .then(Commands.literal("combo")
                        .then(Commands.literal("list").executes(BladeCommand::listCombos))
                        .then(Commands.literal("set")
                                .then(Commands.argument("preset", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(ComboTable.commandNames(), builder))
                                        .executes(BladeCommand::setCombo)))));
    }

    private static int listCombos(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.translatable("command.tlm_bladespell.combo.list.header"), false);
        for (ComboTable.Entry entry : ComboTable.all()) {
            Component steps = entry.mode() == ComboTable.Mode.NATIVE
                    ? Component.translatable("command.tlm_bladespell.combo.native_steps")
                    : Component.literal(joinSteps(entry));
            Component suffix = suffixOf(entry);
            source.sendSuccess(() -> Component.translatable("command.tlm_bladespell.combo.entry",
                    Component.translatable(entry.nameKey()), steps, suffix), false);
        }
        EntityMaid nearest = findNearest(source);
        if (nearest != null) {
            ComboTable.Entry current = ComboTable.resolve(nearest);
            source.sendSuccess(() -> Component.translatable("command.tlm_bladespell.combo.current",
                    nearest.getName(), Component.translatable(current.nameKey())), false);
        }
        return 1;
    }

    private static int setCombo(CommandContext<CommandSourceStack> ctx) {
        String input = StringArgumentType.getString(ctx, "preset").toLowerCase(Locale.ROOT);
        CommandSourceStack source = ctx.getSource();
        boolean auto = ComboTable.AUTO.equals(input);
        final ComboTable.Entry chosen = auto ? null : ComboTable.byName(input);
        if (!auto && chosen == null) {
            source.sendFailure(Component.translatable("command.tlm_bladespell.combo.unknown", input));
            return 0;
        }
        EntityMaid maid = findNearest(source);
        if (maid == null) {
            source.sendFailure(Component.translatable("command.tlm_bladespell.combo.no_maid", (int) SEARCH_RADIUS));
            return 0;
        }
        CompoundTag data = maid.getPersistentData();
        if (auto) {
            data.remove(ComboTable.NBT_KEY);
            source.sendSuccess(() -> Component.translatable("command.tlm_bladespell.combo.reset",
                    maid.getName()), true);
        } else {
            data.putString(ComboTable.NBT_KEY, chosen.id().toString());
            source.sendSuccess(() -> Component.translatable("command.tlm_bladespell.combo.set",
                    maid.getName(), Component.translatable(chosen.nameKey())), true);
        }
        return 1;
    }

    private static Component suffixOf(ComboTable.Entry entry) {
        if (entry.finisher() == ComboTable.Finisher.PHANTOM_SWORDS) {
            return Component.translatable("command.tlm_bladespell.combo.suffix.phantom");
        }
        if (entry.artsEveryHit()) {
            return Component.translatable("command.tlm_bladespell.combo.suffix.arts");
        }
        if (entry.mode() == ComboTable.Mode.NATIVE && !entry.specialBranches()) {
            return Component.translatable("command.tlm_bladespell.combo.suffix.ground");
        }
        return Component.empty();
    }

    private static String joinSteps(ComboTable.Entry entry) {
        StringBuilder sb = new StringBuilder();
        for (ResourceLocation step : entry.steps()) {
            if (sb.length() > 0) {
                sb.append(" → ");
            }
            sb.append(step);
        }
        return sb.toString();
    }

    private static EntityMaid findNearest(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Vec3 pos = source.getPosition();
        AABB area = new AABB(pos, pos).inflate(SEARCH_RADIUS);
        EntityMaid best = null;
        double bestDist = Double.MAX_VALUE;
        for (EntityMaid maid : level.getEntitiesOfClass(EntityMaid.class, area, BladeCommand::isBladeSpellMaid)) {
            double dist = maid.distanceToSqr(pos);
            if (dist < bestDist) {
                bestDist = dist;
                best = maid;
            }
        }
        return best;
    }

    private static boolean isBladeSpellMaid(EntityMaid maid) {
        if (!maid.isAlive()) {
            return false;
        }
        return TaskBladeSpell.isBladeSpellTask(maid);
    }
}