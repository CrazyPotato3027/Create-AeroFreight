// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/** Server-owned station identity, counters and announcement presentation. */
public record StationStatistics(BlockPos position, UUID stationId, UUID owner, String ownerName,
                                long deliveries, long likes, boolean showLikes, boolean showDeliveries,
                                String announcement) {
    public boolean hasAnnouncement() {
        return !announcement.isBlank() || showLikes || showDeliveries;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Position", position.asLong());
        tag.putUUID("StationId", stationId);
        tag.putUUID("Owner", owner);
        tag.putString("OwnerName", ownerName);
        tag.putLong("Deliveries", deliveries);
        tag.putLong("Likes", likes);
        tag.putBoolean("ShowLikes", showLikes);
        tag.putBoolean("ShowDeliveries", showDeliveries);
        tag.putString("Announcement", announcement);
        return tag;
    }

    public static StationStatistics load(CompoundTag tag) {
        return new StationStatistics(BlockPos.of(tag.getLong("Position")), tag.getUUID("StationId"),
                tag.getUUID("Owner"), tag.getString("OwnerName"), Math.max(0, tag.getLong("Deliveries")),
                Math.max(0, tag.getLong("Likes")), tag.getBoolean("ShowLikes"),
                tag.getBoolean("ShowDeliveries"), tag.getString("Announcement"));
    }
}
