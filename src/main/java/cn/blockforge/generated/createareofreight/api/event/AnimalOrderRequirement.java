// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.event;

import cn.blockforge.generated.createareofreight.infrastructure.persistence.ResourceIdReader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** The immutable requirements and pricing chosen when a live-animal order is issued. */
public record AnimalOrderRequirement(ResourceLocation species, int quantity, boolean adultOnly,
                                     int cageWidth, int cageHeight, double dangerMultiplier) {
    public static final int MAX_QUANTITY = 64;
    public static final double MAX_DANGER_MULTIPLIER = 100;

    public AnimalOrderRequirement {
        Objects.requireNonNull(species);
        if (species.getPath().isEmpty() || quantity < 1 || quantity > MAX_QUANTITY || !validCage(cageWidth, cageHeight)
                || !Double.isFinite(dangerMultiplier) || dangerMultiplier < 1 || dangerMultiplier > MAX_DANGER_MULTIPLIER) {
            throw new IllegalArgumentException("Invalid live-animal order requirement");
        }
    }

    public static boolean validCage(int width, int height) {
        int maximum = switch (width) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 5;
            case 5 -> 8;
            default -> 0;
        };
        return height >= 1 && height <= maximum;
    }

    public void save(CompoundTag parent) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Species", species.toString());
        tag.putInt("Quantity", quantity);
        tag.putBoolean("AdultOnly", adultOnly);
        tag.putInt("CageWidth", cageWidth);
        tag.putInt("CageHeight", cageHeight);
        tag.putDouble("DangerMultiplier", dangerMultiplier);
        parent.put("AnimalRequirement", tag);
    }

    public static AnimalOrderRequirement load(CompoundTag parent) {
        if (!parent.contains("AnimalRequirement", Tag.TAG_COMPOUND)) return null;
        CompoundTag tag = parent.getCompound("AnimalRequirement");
        ResourceLocation id = ResourceIdReader.parse(tag.getString("Species"));
        try {
            return id == null ? null : new AnimalOrderRequirement(id, tag.getInt("Quantity"), tag.getBoolean("AdultOnly"),
                    tag.getInt("CageWidth"), tag.getInt("CageHeight"), tag.getDouble("DangerMultiplier"));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public static void writeOptional(FriendlyByteBuf buffer, AnimalOrderRequirement requirement) {
        buffer.writeBoolean(requirement != null);
        if (requirement == null) return;
        buffer.writeResourceLocation(requirement.species());
        buffer.writeVarInt(requirement.quantity());
        buffer.writeBoolean(requirement.adultOnly());
        buffer.writeVarInt(requirement.cageWidth());
        buffer.writeVarInt(requirement.cageHeight());
        buffer.writeDouble(requirement.dangerMultiplier());
    }

    public static AnimalOrderRequirement readOptional(FriendlyByteBuf buffer) {
        return buffer.readBoolean() ? new AnimalOrderRequirement(buffer.readResourceLocation(), buffer.readVarInt(),
                buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble()) : null;
    }
}
