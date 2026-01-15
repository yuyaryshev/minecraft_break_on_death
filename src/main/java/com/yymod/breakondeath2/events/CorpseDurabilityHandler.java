package com.yymod.breakondeath2.events;

import com.yymod.breakondeath2.BreakOnDeath2Mod;
import com.yymod.breakondeath2.config.BreakOnDeath2Config;
import com.yymod.breakondeath2.data.BreakOnDeath2SavedData;
import com.yymod.breakondeath2.data.PlayerItems;
import com.yymod.breakondeath2.gamerule.BreakOnDeath2Gamerules;
import com.yymod.breakondeath2.util.BreakOnDeath2ItemUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = BreakOnDeath2Mod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CorpseDurabilityHandler {

    private static final int MAX_RETRIES = 10;
    private static final Deque<PendingCorpse> PENDING = new ArrayDeque<>();

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }

        Entity entity = event.getEntity();
        if (entity == null) {
            return;
        }

        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null || !"corpse".equals(key.getNamespace()) || !"corpse".equals(key.getPath())) {
            return;
        }

        ServerLevel level = (ServerLevel) event.getLevel();
        enqueue(level, entity.getUUID(), "join");
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        if (PENDING.isEmpty()) {
            return;
        }

        int count = PENDING.size();
        for (int i = 0; i < count; i++) {
            PendingCorpse pending = PENDING.pollFirst();
            if (pending == null) {
                break;
            }

            ServerLevel level = pending.level;
            Entity entity = level.getEntity(pending.entityId);
            if (entity == null) {
                continue;
            }

            boolean done = processCorpse(entity, pending.reason);
            if (!done && pending.retries < MAX_RETRIES) {
                pending.retries++;
                PENDING.addLast(pending);
            }
        }
    }

    private static void enqueue(ServerLevel level, UUID entityId, String reason) {
        PENDING.addLast(new PendingCorpse(level, entityId, reason, 0));
        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
            BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Queued corpse {} for processing ({})", entityId, reason);
        }
    }

    private static boolean processCorpse(Entity entity, String reason) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return true;
        }
        if (!level.getGameRules().getBoolean(BreakOnDeath2Gamerules.BREAK_ON_DEATH)) {
            if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Gamerule disabled, skipping corpse {}", entity.getUUID());
            }
            return true;
        }

        CompoundTag death = findDeathTag(entity);
        if (death == null) {
            if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] No Death tag yet for corpse {} ({})", entity.getUUID(), reason);
            }
            return false;
        }

        UUID playerId = getPlayerId(death);
        boolean changed = clampItemsInDeathTag(level, death, playerId);
        if (changed) {
            applyDeathTag(entity, death);
        }

        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
            BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Processed corpse {} ({}) changed={}", entity.getUUID(), reason, changed);
        }
        return true;
    }

    private static CompoundTag findDeathTag(Entity entity) {
        CompoundTag data = entity.getPersistentData();
        if (data.contains("Death", Tag.TAG_COMPOUND)) {
            if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Found Death tag in persistent data for {}", entity.getUUID());
            }
            return data.getCompound("Death");
        }

        CompoundTag full = new CompoundTag();
        entity.saveWithoutId(full);
        if (full.contains("Death", Tag.TAG_COMPOUND)) {
            if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Found Death tag in entity NBT for {}", entity.getUUID());
            }
            return full.getCompound("Death");
        }

        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
            BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Death tag missing for {}. Keys: {}", entity.getUUID(), full.getAllKeys());
        }
        return null;
    }

    private static UUID getPlayerId(CompoundTag death) {
        if (death.contains("PlayerUuid", Tag.TAG_INT_ARRAY)) {
            int[] data = death.getIntArray("PlayerUuid");
            if (data.length == 4) {
                return new UUID(
                        ((long) data[0] << 32) | (data[1] & 0xffffffffL),
                        ((long) data[2] << 32) | (data[3] & 0xffffffffL)
                );
            }
        }
        return null;
    }

    private static boolean clampItemsInDeathTag(ServerLevel level, CompoundTag death, UUID playerId) {
        boolean changed = false;
        int minDurability = BreakOnDeath2Config.MIN_DURABILITY.get();
        if (minDurability < 0) {
            minDurability = 0;
        }

        BreakOnDeath2SavedData savedData = null;
        PlayerItems playerItems = null;
        Map<String, CompoundTag> lastDeathItems = null;
        if (playerId != null) {
            savedData = BreakOnDeath2SavedData.get(level);
            playerItems = savedData.getPlayerItems(playerId);
            lastDeathItems = new LinkedHashMap<>();
        }

        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
            BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] Death tag keys: {}", death.getAllKeys());
        }

        for (String keyName : death.getAllKeys()) {
            boolean isMainInventory = "MainInventory".equals(keyName);
            if (!death.contains(keyName, Tag.TAG_LIST)) {
                continue;
            }

            ListTag list = death.getList(keyName, Tag.TAG_COMPOUND);
            if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} size={}", keyName, list.size());
            }
            for (int i = 0; i < list.size(); i++) {
                CompoundTag item = list.getCompound(i);
                if (isMainInventory) {
                    if (!item.contains("Slot", Tag.TAG_ANY_NUMERIC)) {
                        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                            BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] MainInventory index {} missing Slot", i);
                        }
                        continue;
                    }
                    int slot = item.getInt("Slot");
                    if (slot < 0 || slot > 8) {
                        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                            BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] MainInventory index {} slot {} skipped", i, slot);
                        }
                        continue;
                    }
                }
                if (!item.contains("id", Tag.TAG_STRING)) {
                    if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                        BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} index {} missing id", keyName, i);
                    }
                    continue;
                }
                String itemId = item.getString("id");
                if ("minecraft:air".equals(itemId)) {
                    if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                        BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} index {} is air", keyName, i);
                    }
                    continue;
                }
                if (!item.contains("tag", Tag.TAG_COMPOUND)) {
                    if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                        BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} index {} ({}) missing tag", keyName, i, itemId);
                    }
                    continue;
                }

                ResourceLocation itemKey = ResourceLocation.tryParse(itemId);
                if (itemKey == null) {
                    if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                        BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} index {} invalid id {}", keyName, i, itemId);
                    }
                    continue;
                }

                Item itemType = ForgeRegistries.ITEMS.getValue(itemKey);
                if (itemType == null) {
                    if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                        BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} index {} unknown item {}", keyName, i, itemId);
                    }
                    continue;
                }

                int maxDamage = itemType.getMaxDamage();
                if (maxDamage <= 0) {
                    if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                        BreakOnDeath2Mod.LOGGER.info("[BreakOnDeath2] List {} index {} ({}) not damageable", keyName, i, itemId);
                    }
                    continue;
                }

                CompoundTag tag = item.getCompound("tag");
                int damage = tag.contains("Damage", Tag.TAG_ANY_NUMERIC) ? tag.getInt("Damage") : 0;
                int durabilityLeft = maxDamage - damage;
                if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                    BreakOnDeath2Mod.LOGGER.info(
                            "[BreakOnDeath2] List {} index {} ({}) Damage={} MaxDamage={} DurabilityLeft={}",
                            keyName, i, itemId, damage, maxDamage, durabilityLeft
                    );
                }

                if (durabilityLeft > minDurability) {
                    int newDamage = Math.max(0, maxDamage - minDurability);
                    if (newDamage != damage) {
                        tag.putInt("Damage", newDamage);
                        changed = true;
                        if (lastDeathItems != null && playerItems != null) {
                            String trackingId = BreakOnDeath2ItemUtil.getOrCreateTrackingId(item);
                            CompoundTag stackTag = ItemStack.of(item).save(new CompoundTag());
                            playerItems.unrepaired().put(trackingId, stackTag);
                            lastDeathItems.put(trackingId, stackTag);
                            savedData.setDirtySafe();
                        }
                        if (BreakOnDeath2Config.DEBUG_LOGGING.get()) {
                            BreakOnDeath2Mod.LOGGER.info(
                                    "[BreakOnDeath2] Clamp {} in {} from {} to {} (max={}, minDurability={})",
                                    itemId, keyName, damage, newDamage, maxDamage, minDurability
                            );
                        }
                    }
                }
            }
        }

        if (playerItems != null && lastDeathItems != null) {
            playerItems.setLastDeath(lastDeathItems.entrySet());
            savedData.setDirtySafe();
        }

        return changed;
    }

    private static void applyDeathTag(Entity entity, CompoundTag death) {
        CompoundTag persistent = entity.getPersistentData();
        if (persistent.contains("Death", Tag.TAG_COMPOUND)) {
            persistent.put("Death", death.copy());
            return;
        }

        CompoundTag full = new CompoundTag();
        entity.saveWithoutId(full);
        if (full.contains("Death", Tag.TAG_COMPOUND)) {
            full.put("Death", death.copy());
            entity.load(full);
        }
    }

    private static class PendingCorpse {
        private final ServerLevel level;
        private final UUID entityId;
        private final String reason;
        private int retries;

        private PendingCorpse(ServerLevel level, UUID entityId, String reason, int retries) {
            this.level = level;
            this.entityId = entityId;
            this.reason = reason;
            this.retries = retries;
        }
    }
}
