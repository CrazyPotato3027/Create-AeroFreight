// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.persistence;

import net.minecraft.resources.ResourceLocation;

/** Minecraft's parser accepts an empty path, including the result of parsing an absent NBT string. */
public final class ResourceIdReader {
    private ResourceIdReader() {}

    public static ResourceLocation parse(String value) {
        if (value == null || value.isEmpty()) return null;
        ResourceLocation id = ResourceLocation.tryParse(value);
        return id == null || id.getPath().isEmpty() ? null : id;
    }
}
