// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One real-time cooldown per player across all stations and dimensions. Expired entries are discarded. */
public final class StationLikeCooldownData extends SavedData {
    private static final String DATA_ID = GeneratedMod.MOD_ID + "_station_likes";
    public static final long COOLDOWN_MILLIS = 60L * 60L * 1000L;
    private final Map<UUID, Long> expiresAt = new HashMap<>();
    private long nextCleanup;

    public static StationLikeCooldownData get(ServerLevel level) {
        return GuardedSavedData.get(level.getServer().overworld().getDataStorage(), DATA_ID,
                StationLikeCooldownData::new, StationLikeCooldownData::load);
    }

    public long remainingMillis(UUID player, long now) {
        if (now >= nextCleanup) {
            if (expiresAt.values().removeIf(expiry -> expiry <= now)) setDirty();
            nextCleanup = now + 60_000L;
        }
        Long expiry = expiresAt.get(player);
        if (expiry == null) return 0L;
        if (expiry <= now) {
            expiresAt.remove(player);
            setDirty();
            return 0L;
        }
        // Persist a corrected deadline after a backwards clock jump, rather than displaying one hour forever.
        if (expiry - now > COOLDOWN_MILLIS) {
            expiry = now + COOLDOWN_MILLIS;
            expiresAt.put(player, expiry);
            setDirty();
        }
        return Math.max(0L, expiry - now);
    }

    public void recordLike(UUID player, long now) {
        expiresAt.put(player, now + COOLDOWN_MILLIS);
        setDirty();
    }

    public static StationLikeCooldownData load(CompoundTag tag, HolderLookup.Provider registries) {
        FreightDataVersions.requireSupportedSavedData(tag, DATA_ID);
        StationLikeCooldownData data = new StationLikeCooldownData();
        long now = System.currentTimeMillis();
        ListTag entries = tag.getList("Cooldowns", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (entry.hasUUID("Player") && entry.getLong("ExpiresAt") > now) {
                long expiry = Math.min(now + COOLDOWN_MILLIS, entry.getLong("ExpiresAt"));
                data.expiresAt.put(entry.getUUID("Player"), expiry);
                if (expiry != entry.getLong("ExpiresAt")) data.setDirty();
            } else data.setDirty();
        }
        data.nextCleanup = now + 60_000L;
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        FreightDataVersions.writeSavedData(tag);
        long now = System.currentTimeMillis();
        expiresAt.values().removeIf(expiry -> expiry <= now);
        nextCleanup = now + 60_000L;
        ListTag entries = new ListTag();
        expiresAt.forEach((player, expiry) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", player);
            entry.putLong("ExpiresAt", expiry);
            entries.add(entry);
        });
        tag.put("Cooldowns", entries);
        return tag;
    }
}
