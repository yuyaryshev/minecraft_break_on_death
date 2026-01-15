package com.yymod.breakondeath2.data;

import com.yymod.breakondeath2.BreakOnDeath2Mod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BreakOnDeath2SavedData extends SavedData {

    private static final String DATA_NAME = BreakOnDeath2Mod.MOD_ID;

    private final Map<UUID, PlayerItems> playerItems = new HashMap<>();

    public static BreakOnDeath2SavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BreakOnDeath2SavedData::load, BreakOnDeath2SavedData::new, DATA_NAME);
    }

    public PlayerItems getPlayerItems(UUID playerId) {
        return playerItems.computeIfAbsent(playerId, ignored -> new PlayerItems());
    }

    public void setDirtySafe() {
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag players = new ListTag();
        for (Map.Entry<UUID, PlayerItems> entry : playerItems.entrySet()) {
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID("PlayerId", entry.getKey());
            entry.getValue().save(playerTag);
            players.add(playerTag);
        }
        tag.put("Players", players);
        return tag;
    }

    public static BreakOnDeath2SavedData load(CompoundTag tag) {
        BreakOnDeath2SavedData data = new BreakOnDeath2SavedData();
        ListTag players = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag playerTag = players.getCompound(i);
            if (!playerTag.hasUUID("PlayerId")) {
                continue;
            }
            UUID playerId = playerTag.getUUID("PlayerId");
            PlayerItems items = new PlayerItems();
            items.load(playerTag);
            data.playerItems.put(playerId, items);
        }
        return data;
    }
}
