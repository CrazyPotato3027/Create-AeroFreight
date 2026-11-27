// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.station.structure;

import cn.blockforge.generated.createareofreight.api.station.StationStructureVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** 默认线程安全目录；布局选择只依赖世界种子和站点坐标。 */
public final class DefaultStationStructureCatalog implements StationStructureCatalog {
    private static final long SELECTION_SALT = 0x517CC1B727220A95L;

    private final Map<ResourceLocation, StationStructureVariant> variantsById = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<StationStructureVariant> orderedVariants = new CopyOnWriteArrayList<>();

    @Override
    public synchronized void register(StationStructureVariant variant) {
        Objects.requireNonNull(variant, "variant");
        Objects.requireNonNull(variant.id(), "variant.id");
        if (variant.selectionWeight() <= 0) {
            throw new IllegalArgumentException("配送站布局权重必须大于零: " + variant.id());
        }
        if (variantsById.putIfAbsent(variant.id(), variant) != null) {
            throw new IllegalArgumentException("配送站布局 ID 重复: " + variant.id());
        }
        orderedVariants.add(variant);
    }

    @Override
    public StationStructureVariant defaultVariant() {
        if (orderedVariants.isEmpty()) throw new IllegalStateException("尚未注册配送站布局");
        return orderedVariants.getFirst();
    }

    @Override
    public StationStructureVariant resolveOrDefault(ResourceLocation id) {
        if (id == null) return defaultVariant();
        return variantsById.getOrDefault(id, defaultVariant());
    }

    @Override
    public StationStructureVariant select(long worldSeed, BlockPos anchor) {
        List<StationStructureVariant> snapshot = variants();
        long totalWeight = 0L;
        for (StationStructureVariant variant : snapshot) totalWeight += variant.selectionWeight();
        long ticket = Math.floorMod(mix(worldSeed ^ anchor.asLong() ^ SELECTION_SALT), totalWeight);
        for (StationStructureVariant variant : snapshot) {
            ticket -= variant.selectionWeight();
            if (ticket < 0L) return variant;
        }
        return snapshot.getLast();
    }

    @Override
    public List<StationStructureVariant> variants() {
        if (orderedVariants.isEmpty()) throw new IllegalStateException("尚未注册配送站布局");
        return List.copyOf(orderedVariants);
    }

    private static long mix(long value) {
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdl;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53l;
        return value ^ value >>> 33;
    }
}
