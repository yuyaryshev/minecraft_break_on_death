package com.yymod.breakondeath2.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.yymod.breakondeath2.BreakOnDeath2Mod;
import com.yymod.breakondeath2.data.BreakOnDeath2SavedData;
import com.yymod.breakondeath2.data.PlayerItems;
import com.yymod.breakondeath2.gamerule.BreakOnDeath2Gamerules;
import com.yymod.breakondeath2.util.BreakOnDeath2ItemUtil;
import com.yymod.breakondeath2.util.BreakOnDeath2PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = BreakOnDeath2Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class BreakOnDeath2Commands {

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("breakOnDeath")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("enable")
                                .then(Commands.argument("value", BoolArgumentType.bool())
                                        .executes(BreakOnDeath2Commands::toggleGamerule)))
                        .then(Commands.literal("repair")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> repair(ctx, false))
                                        .then(Commands.literal("all")
                                                .executes(ctx -> repair(ctx, true)))))
                        .then(Commands.literal("list")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> listRecoverable(ctx, false))
                                        .then(Commands.literal("all")
                                                .executes(ctx -> listRecoverable(ctx, true)))))
                        .then(Commands.literal("recover")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> recover(ctx, false))
                                        .then(Commands.literal("all")
                                                .executes(ctx -> recover(ctx, true)))))
        );
    }

    private static int toggleGamerule(CommandContext<CommandSourceStack> ctx) {
        boolean value = BoolArgumentType.getBool(ctx, "value");
        CommandSourceStack source = ctx.getSource();
        source.getLevel().getGameRules().getRule(BreakOnDeath2Gamerules.BREAK_ON_DEATH).set(value, source.getServer());
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal("breakOnDeath set to " + value), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int repair(CommandContext<CommandSourceStack> ctx, boolean all) {
        ServerPlayer player = getPlayer(ctx);
        ServerLevel level = player.serverLevel();
        BreakOnDeath2SavedData data = BreakOnDeath2SavedData.get(level);
        PlayerItems items = data.getPlayerItems(player.getUUID());

        int repaired = 0;
        if (all) {
            for (ItemStack stack : BreakOnDeath2PlayerUtil.getAllInventoryStacks(player)) {
                if (stack.isEmpty() || !stack.isDamageableItem()) {
                    continue;
                }
                String id = BreakOnDeath2ItemUtil.getTrackingId(stack);
                if (id != null) {
                    items.unrepaired().remove(id);
                    items.lastDeath().remove(id);
                    BreakOnDeath2ItemUtil.clearTrackingId(stack);
                }
                if (stack.getDamageValue() > 0) {
                    stack.setDamageValue(0);
                    repaired++;
                }
            }
            data.setDirtySafe();
        } else {
            for (ItemStack stack : BreakOnDeath2PlayerUtil.getAllInventoryStacks(player)) {
                if (stack.isEmpty() || !stack.isDamageableItem()) {
                    continue;
                }
                String id = BreakOnDeath2ItemUtil.getTrackingId(stack);
                if (id == null || !items.unrepaired().containsKey(id)) {
                    continue;
                }
                stack.setDamageValue(0);
                repaired++;
                items.unrepaired().remove(id);
                items.lastDeath().remove(id);
                BreakOnDeath2ItemUtil.clearTrackingId(stack);
                data.setDirtySafe();
            }
        }

        int repairedFinal = repaired;
        ctx.getSource().sendSuccess(
                () -> net.minecraft.network.chat.Component.literal("Repaired " + repairedFinal + " item(s)."),
                true
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int recover(CommandContext<CommandSourceStack> ctx, boolean all) {
        ServerPlayer player = getPlayer(ctx);
        ServerLevel level = player.serverLevel();
        BreakOnDeath2SavedData data = BreakOnDeath2SavedData.get(level);
        PlayerItems items = data.getPlayerItems(player.getUUID());

        Map<String, CompoundTag> source = all ? items.unrepaired() : items.lastDeath();
        List<CompoundTag> missingStacks = new ArrayList<>();

        for (Map.Entry<String, CompoundTag> entry : source.entrySet()) {
            String id = entry.getKey();
            boolean present = BreakOnDeath2PlayerUtil.getAllInventoryStacks(player).stream()
                    .anyMatch(stack -> id.equals(BreakOnDeath2ItemUtil.getTrackingId(stack)));
            if (!present) {
                missingStacks.add(entry.getValue());
            }
        }

        if (missingStacks.isEmpty()) {
            ctx.getSource().sendSuccess(
                    () -> net.minecraft.network.chat.Component.literal("No missing items to recover."),
                    true
            );
            return Command.SINGLE_SUCCESS;
        }

        int freeSlots = BreakOnDeath2PlayerUtil.countEmptyMainSlots(player);
        if (freeSlots < missingStacks.size()) {
            missingStacks = List.of(missingStacks.get(missingStacks.size() - 1));
        }

        int recovered = 0;
        for (CompoundTag stackTag : missingStacks) {
            ItemStack stack = ItemStack.of(stackTag);
            if (stack.isDamageableItem()) {
                int max = stack.getMaxDamage();
                if (max > 0) {
                    stack.setDamageValue(Math.max(0, max - 1));
                }
            }
            boolean added = player.getInventory().add(stack);
            if (added) {
                recovered++;
            } else {
                break;
            }
        }

        int recoveredFinal = recovered;
        ctx.getSource().sendSuccess(
                () -> net.minecraft.network.chat.Component.literal("Recovered " + recoveredFinal + " item(s)."),
                true
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int listRecoverable(CommandContext<CommandSourceStack> ctx, boolean all) {
        ServerPlayer player = getPlayer(ctx);
        ServerLevel level = player.serverLevel();
        BreakOnDeath2SavedData data = BreakOnDeath2SavedData.get(level);
        PlayerItems items = data.getPlayerItems(player.getUUID());

        Map<String, CompoundTag> source = all ? items.unrepaired() : items.lastDeath();
        List<String> display = new ArrayList<>();
        int total = 0;

        for (CompoundTag stackTag : source.values()) {
            ItemStack stack = ItemStack.of(stackTag);
            if (stack.isEmpty()) {
                continue;
            }
            total += stack.getCount();
            display.add(stack.getHoverName().getString() + " x" + stack.getCount());
        }

        if (display.isEmpty()) {
            ctx.getSource().sendSuccess(
                    () -> net.minecraft.network.chat.Component.literal("No recoverable items."),
                    true
            );
            return Command.SINGLE_SUCCESS;
        }

        String message = String.join(", ", display);
        ctx.getSource().sendSuccess(
                () -> net.minecraft.network.chat.Component.literal("Recoverable (" + total + "): " + message),
                true
        );
        return Command.SINGLE_SUCCESS;
    }

    private static ServerPlayer getPlayer(CommandContext<CommandSourceStack> ctx) {
        try {
            return EntityArgument.getPlayer(ctx, "player");
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
