// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.persistence;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;

/** Version markers for SavedData and individual order records. */
public final class FreightDataVersions {
    public static final int CURRENT_SAVED_DATA = 2;
    public static final int CURRENT_ORDER = 2;

    private FreightDataVersions() {
    }

    public static void writeSavedData(CompoundTag tag) {
        requireSupportedSavedData(tag, "SavedData write");
        tag.putInt(FreightPersistenceSchema.SAVED_DATA_VERSION, CURRENT_SAVED_DATA);
    }

    public static int savedDataVersion(CompoundTag tag) {
        return tag.contains(FreightPersistenceSchema.SAVED_DATA_VERSION, Tag.TAG_INT)
                ? tag.getInt(FreightPersistenceSchema.SAVED_DATA_VERSION) : 0;
    }

    public static int requireSupportedSavedData(CompoundTag tag, String context) {
        int version = requireVersion(tag, FreightPersistenceSchema.SAVED_DATA_VERSION, CURRENT_SAVED_DATA, context);
        ListTag stations = tag.getList("Stations", Tag.TAG_COMPOUND);
        for (int i = 0; i < stations.size(); i++)
            requireSupportedOrders(stations.getCompound(i).getList("Orders", Tag.TAG_COMPOUND), context + "/Stations[" + i + "]/Orders");
        return version;
    }

    public static int requireSupportedOrder(CompoundTag tag, String context) {
        return requireVersion(tag, FreightPersistenceSchema.ORDER_DATA_VERSION, CURRENT_ORDER, context);
    }

    public static void requireSupportedOrders(ListTag orders, String context) {
        for (int i = 0; i < orders.size(); i++)
            requireSupportedOrder(orders.getCompound(i), context + "[" + i + "]");
    }

    private static int requireVersion(CompoundTag tag, String key, int current, String context) {
        if (!tag.contains(key)) return 0; // Unversioned legacy data uses the existing compatibility readers.
        if (!tag.contains(key, Tag.TAG_INT))
            throw new IllegalStateException(context + "/" + key + ": expected integer version, got " + tag.get(key));
        int version = tag.getInt(key);
        if (version < 0 || version > current)
            throw new IllegalStateException(context + "/" + key + ": unsupported version " + version
                    + " (supported 0.." + current + "); original data must not be overwritten");
        return version;
    }
}
