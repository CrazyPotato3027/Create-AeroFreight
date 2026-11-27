// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.LinkedHashSet;
import java.util.Set;

/** A dimension whitelist and a biome whitelist shared by station and cargo NBT rules. */
record StationLocationFilter(Set<ResourceLocation> dimensions, Set<ResourceLocation> biomes,
                             Set<TagKey<Biome>> biomeTags) {
    static StationLocationFilter parse(String dimensions, String biomes) {
        Set<ResourceLocation> dimensionIds = new LinkedHashSet<>();
        Set<ResourceLocation> biomeIds = new LinkedHashSet<>();
        Set<TagKey<Biome>> tags = new LinkedHashSet<>();
        parseIds(dimensions, dimensionIds, null);
        parseIds(biomes, biomeIds, tags);
        return new StationLocationFilter(Set.copyOf(dimensionIds), Set.copyOf(biomeIds), Set.copyOf(tags));
    }

    static void parseIds(String value, Set<ResourceLocation> ids, Set<TagKey<Biome>> tags) {
        if (value.isBlank()) return;
        for (String part : value.split(",", -1)) {
            String token = part.trim();
            boolean tag = token.startsWith("#");
            String name = tag ? token.substring(1) : token;
            ResourceLocation id = ResourceLocation.parse(name);
            if (name.indexOf(':') <= 0 || id.getPath().isEmpty() || tag && tags == null)
                throw new IllegalArgumentException("Invalid generation filter: " + token);
            if (tag) tags.add(TagKey.create(Registries.BIOME, id));
            else ids.add(id);
        }
    }

    boolean hasBiomeFilter() { return !biomes.isEmpty() || !biomeTags.isEmpty(); }

    boolean allowsDimension(ResourceLocation id) { return dimensions.isEmpty() || dimensions.contains(id); }

    boolean allowsBiome(Holder<Biome> biome) {
        return !hasBiomeFilter() || biome != null && (biome.unwrapKey().map(key -> biomes.contains(key.location())).orElse(false)
                || biomeTags.stream().anyMatch(biome::is));
    }
}
