package com.yymod.breakondeath2.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class PlayerItems {

    private final Map<String, CompoundTag> lastDeath = new LinkedHashMap<>();
    private final Map<String, CompoundTag> unrepaired = new LinkedHashMap<>();

    public Map<String, CompoundTag> lastDeath() {
        return lastDeath;
    }

    public Map<String, CompoundTag> unrepaired() {
        return unrepaired;
    }

    public void setLastDeath(Collection<Map.Entry<String, CompoundTag>> items) {
        lastDeath.clear();
        for (Map.Entry<String, CompoundTag> entry : items) {
            lastDeath.put(entry.getKey(), entry.getValue());
        }
    }

    public void save(CompoundTag tag) {
        tag.put("LastDeath", saveMap(lastDeath));
        tag.put("Unrepaired", saveMap(unrepaired));
    }

    public void load(CompoundTag tag) {
        lastDeath.clear();
        unrepaired.clear();
        loadMap(tag.getList("LastDeath", Tag.TAG_COMPOUND), lastDeath);
        loadMap(tag.getList("Unrepaired", Tag.TAG_COMPOUND), unrepaired);
    }

    private static ListTag saveMap(Map<String, CompoundTag> map) {
        ListTag list = new ListTag();
        for (Map.Entry<String, CompoundTag> entry : map.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putString("Id", entry.getKey());
            item.put("Stack", entry.getValue());
            list.add(item);
        }
        return list;
    }

    private static void loadMap(ListTag list, Map<String, CompoundTag> map) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag item = list.getCompound(i);
            if (!item.contains("Id", Tag.TAG_STRING) || !item.contains("Stack", Tag.TAG_COMPOUND)) {
                continue;
            }
            map.put(item.getString("Id"), item.getCompound("Stack"));
        }
    }
}
