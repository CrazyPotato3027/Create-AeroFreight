// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.GuardedSavedData;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.FreightDataVersions;

import cn.blockforge.generated.createareofreight.item.FreightCompassTarget;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 只保存仍然有效的货运指南针绑定。活动集合随订单对账，因此规模受进行中订单数限制，
 * 同时可以让箱子或导航台中暂时未加载的指南针在重新出现后识别订单已经失效。
 */
public final class FreightCompassBindingSavedData extends SavedData {
    private static final String DATA_ID = "create_aerofreight_compass_bindings";
    private final Map<UUID, Binding> bindings = new LinkedHashMap<>();

    public static FreightCompassBindingSavedData get(MinecraftServer server) {
        return GuardedSavedData.get(server.overworld().getDataStorage(), DATA_ID,
                FreightCompassBindingSavedData::new, FreightCompassBindingSavedData::load);
    }

    public static FreightCompassBindingSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        FreightDataVersions.requireSupportedSavedData(tag, DATA_ID);
        FreightCompassBindingSavedData data = new FreightCompassBindingSavedData();
        ListTag entries = tag.getList("Bindings", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (!entry.hasUUID("Binding") || !entry.hasUUID("Owner")) continue;
            String orderId = entry.getString("OrderId");
            if (orderId.isBlank()) continue;
            UUID id = entry.getUUID("Binding");
            data.bindings.put(id, new Binding(entry.getUUID("Owner"), orderId));
        }
        return data;
    }

    public UUID activate(FreightCompassTarget current, UUID owner, String orderId) {
        if (current != null && owner.equals(current.owner()) && orderId.equals(current.orderId())
                && isActive(current)) {
            return current.bindingId();
        }
        if (current != null) bindings.remove(current.bindingId());
        UUID id = UUID.randomUUID();
        bindings.put(id, new Binding(owner, orderId));
        setDirty();
        return id;
    }

    public boolean isActive(FreightCompassTarget target) {
        if (target == null) return false;
        Binding binding = bindings.get(target.bindingId());
        return binding != null && binding.owner().equals(target.owner())
                && binding.orderId().equals(target.orderId());
    }

    public void deactivate(UUID bindingId) {
        if (bindingId != null && bindings.remove(bindingId) != null) setDirty();
    }

    public void invalidateOrder(UUID owner, String orderId) {
        boolean changed = bindings.entrySet().removeIf(entry -> entry.getValue().owner().equals(owner)
                && entry.getValue().orderId().equals(orderId));
        if (changed) setDirty();
    }

    public void reconcile(UUID owner, Collection<String> activeOrderIds) {
        boolean changed = bindings.entrySet().removeIf(entry -> entry.getValue().owner().equals(owner)
                && !activeOrderIds.contains(entry.getValue().orderId()));
        if (changed) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        FreightDataVersions.writeSavedData(tag);
        ListTag entries = new ListTag();
        for (Map.Entry<UUID, Binding> entry : bindings.entrySet()) {
            CompoundTag value = new CompoundTag();
            value.putUUID("Binding", entry.getKey());
            value.putUUID("Owner", entry.getValue().owner());
            value.putString("OrderId", entry.getValue().orderId());
            entries.add(value);
        }
        tag.put("Bindings", entries);
        return tag;
    }

    private record Binding(UUID owner, String orderId) {}
}
