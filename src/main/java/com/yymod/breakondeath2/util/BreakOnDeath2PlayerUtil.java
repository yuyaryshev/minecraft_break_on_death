package com.yymod.breakondeath2.util;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

public class BreakOnDeath2PlayerUtil {

    private BreakOnDeath2PlayerUtil() {
    }

    public static List<ItemStack> getAllInventoryStacks(Player player) {
        List<ItemStack> stacks = new ArrayList<>();
        Inventory inventory = player.getInventory();
        stacks.addAll(inventory.items);
        stacks.addAll(inventory.armor);
        stacks.addAll(inventory.offhand);
        return stacks;
    }

    public static int countEmptyMainSlots(Player player) {
        int count = 0;
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (stack.isEmpty()) {
                count++;
            }
        }
        return count;
    }
}
