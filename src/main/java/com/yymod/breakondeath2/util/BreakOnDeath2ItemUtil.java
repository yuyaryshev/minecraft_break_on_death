package com.yymod.breakondeath2.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public class BreakOnDeath2ItemUtil {

    public static final String TRACK_ID_KEY = "BreakOnDeath2Id";

    private BreakOnDeath2ItemUtil() {
    }

    public static String getOrCreateTrackingId(CompoundTag itemTag) {
        if (!itemTag.contains("tag", Tag.TAG_COMPOUND)) {
            itemTag.put("tag", new CompoundTag());
        }
        CompoundTag tag = itemTag.getCompound("tag");
        if (tag.contains(TRACK_ID_KEY, Tag.TAG_STRING)) {
            return tag.getString(TRACK_ID_KEY);
        }
        String id = UUID.randomUUID().toString();
        tag.putString(TRACK_ID_KEY, id);
        return id;
    }

    public static String getTrackingId(ItemStack stack) {
        if (!stack.hasTag()) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TRACK_ID_KEY, Tag.TAG_STRING)) {
            return null;
        }
        return tag.getString(TRACK_ID_KEY);
    }

    public static void clearTrackingId(ItemStack stack) {
        if (!stack.hasTag()) {
            return;
        }
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            tag.remove(TRACK_ID_KEY);
            if (tag.isEmpty()) {
                stack.setTag(null);
            }
        }
    }
}
