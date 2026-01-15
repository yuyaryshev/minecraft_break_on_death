package com.yymod.breakondeath2.events;

import com.yymod.breakondeath2.BreakOnDeath2Mod;
import com.yymod.breakondeath2.data.BreakOnDeath2SavedData;
import com.yymod.breakondeath2.data.PlayerItems;
import com.yymod.breakondeath2.util.BreakOnDeath2ItemUtil;
import com.yymod.breakondeath2.util.BreakOnDeath2PlayerUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

@Mod.EventBusSubscriber(modid = BreakOnDeath2Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class BreakOnDeath2TickHandler {

    private static final int CHECK_INTERVAL_TICKS = 1200;
    private static int tickCounter = 0;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        tickCounter++;
        if (tickCounter < CHECK_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            BreakOnDeath2SavedData data = BreakOnDeath2SavedData.get(player.serverLevel());
            PlayerItems items = data.getPlayerItems(player.getUUID());
            if (items.unrepaired().isEmpty()) {
                continue;
            }

            Set<String> repairedIds = new HashSet<>();
            for (ItemStack stack : BreakOnDeath2PlayerUtil.getAllInventoryStacks(player)) {
                if (stack.isEmpty() || !stack.isDamageableItem()) {
                    continue;
                }
                String id = BreakOnDeath2ItemUtil.getTrackingId(stack);
                if (id == null || !items.unrepaired().containsKey(id)) {
                    continue;
                }

                int max = stack.getMaxDamage();
                if (max <= 0) {
                    repairedIds.add(id);
                    BreakOnDeath2ItemUtil.clearTrackingId(stack);
                    continue;
                }

                int damage = stack.getDamageValue();
                int durabilityLeft = max - damage;
                if (durabilityLeft >= Math.ceil(max * 0.9)) {
                    repairedIds.add(id);
                    BreakOnDeath2ItemUtil.clearTrackingId(stack);
                }
            }

            if (!repairedIds.isEmpty()) {
                for (String id : repairedIds) {
                    items.unrepaired().remove(id);
                    items.lastDeath().remove(id);
                }
                data.setDirtySafe();
            }
        }
    }
}
