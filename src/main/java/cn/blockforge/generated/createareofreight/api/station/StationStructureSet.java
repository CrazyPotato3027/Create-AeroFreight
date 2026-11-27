// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.station;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.Set;

/** Opt-in binding for structures already registered by the world's generator. */
public record StationStructureSet(ResourceLocation id, ResourceLocation structureSet,
                                  Set<ResourceLocation> structures, Set<ResourceLocation> dimensions) {
    public StationStructureSet {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(structureSet, "structureSet");
        structures = Set.copyOf(structures);
        dimensions = Set.copyOf(dimensions);
        if (structures.isEmpty() || dimensions.isEmpty()) {
            throw new IllegalArgumentException("A station binding requires structures and dimensions");
        }
    }
}
