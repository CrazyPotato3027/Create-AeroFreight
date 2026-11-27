// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Server-authoritative reward item snapshots used by every order screen. */
public final class OrderRewardSnapshot {
    public static final String NBT_KEY = "RewardPreview";
    public static final String TOTAL_KEY = "RewardPreviewTotal";
    private static final int MAX_STACKS = 64;
    public static final int INLINE_STACKS = 8;
    public static final int PAGE_STACKS = 24;
    public static final int PAGE_BYTES = 128 * 1024;

    private OrderRewardSnapshot() {
    }

    public static List<ItemStack> calculate(String rewardPool, int weight, int width, int height, int length,
                                            int rewardScalePercent, long rewardSeed, String modifierData,
                                            RegistryAccess registries) {
        return calculate(rewardPool, weight, width, height, length, rewardScalePercent, rewardSeed, modifierData,
                OrderRewardOptions.ALL, registries);
    }

    public static List<ItemStack> calculate(String rewardPool, int weight, int width, int height, int length,
                                            int rewardScalePercent, long rewardSeed, String modifierData,
                                            OrderRewardOptions options, RegistryAccess registries) {
        if (!options.hasItemRewards()) return List.of();
        List<ItemStack> stacks = modifierData == null || modifierData.isBlank()
                ? FreightRewards.previewStacks(rewardPool, weight, width, height, length,
                rewardScalePercent, rewardSeed, options, registries)
                : FreightRewards.previewModifierStacks(ModifierOrderSnapshot.decode(modifierData), weight,
                width, height, length, rewardScalePercent, rewardSeed, options, registries);
        return copy(stacks);
    }

    public static List<ItemStack> calculate(String rewardPool, int weight, int width, int height, int length,
                                            int rewardScalePercent, long rewardSeed, String modifierData,
                                            OrderRewardOptions options, RegistryAccess registries,
                                            cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement animal) {
        if (animal == null) return calculate(rewardPool, weight, width, height, length, rewardScalePercent,
                rewardSeed, modifierData, options, registries);
        return copy(FreightRewards.calculateAnimal(rewardPool, animal, rewardScalePercent, rewardSeed, 1, false, options)
                .stream().map(reward -> cn.blockforge.generated.createareofreight.bootstrap.RewardServices.stacks().preview(
                        reward.itemId(), reward.presetId(), reward.count(), rewardSeed, registries)).toList());
    }

    public static void write(RegistryFriendlyByteBuf buffer, List<ItemStack> stacks) {
        List<ItemStack> snapshot = inline(stacks, buffer.registryAccess());
        buffer.writeVarInt(stacks.size());
        buffer.writeVarInt(snapshot.size());
        for (ItemStack stack : snapshot) ItemStack.STREAM_CODEC.encode(buffer, stack);
    }

    public static List<ItemStack> read(RegistryFriendlyByteBuf buffer) {
        return readSummary(buffer).stacks();
    }

    public record Summary(int total, List<ItemStack> stacks) {}

    public static Summary readSummary(RegistryFriendlyByteBuf buffer) {
        int total = buffer.readVarInt();
        int count = buffer.readVarInt();
        if (count < 0 || count > INLINE_STACKS || total < count) {
            throw new IllegalStateException("Invalid freight reward snapshot size: " + count);
        }
        List<ItemStack> stacks = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            ItemStack stack = ItemStack.STREAM_CODEC.decode(buffer);
            if (!stack.isEmpty()) stacks.add(stack.copy());
        }
        return new Summary(total, List.copyOf(stacks));
    }

    public static void save(CompoundTag target, List<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag encoded = new ListTag();
        for (ItemStack stack : inline(stacks, registries)) encoded.add(encodeStack(stack, registries));
        target.put(NBT_KEY, encoded);
        target.putInt(TOTAL_KEY, stacks.size());
    }

    public static List<ItemStack> load(CompoundTag source, HolderLookup.Provider registries) {
        ListTag encoded = source.getList(NBT_KEY, Tag.TAG_COMPOUND);
        List<ItemStack> stacks = new ArrayList<>(Math.min(encoded.size(), MAX_STACKS));
        for (int index = 0; index < encoded.size() && index < MAX_STACKS; index++) {
            ItemStack stack = decodeStack(encoded.getCompound(index), registries);
            if (!stack.isEmpty()) stacks.add(stack.copy());
        }
        return List.copyOf(stacks);
    }

    public static List<ItemStack> copy(List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) return List.of();
        List<ItemStack> result = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) result.add(stack.copy());
        }
        return List.copyOf(result);
    }

    /** Inline cards have a small byte budget; the total and detail endpoint preserve omitted entries. */
    private static List<ItemStack> inline(List<ItemStack> stacks, HolderLookup.Provider registries) {
        List<ItemStack> result = new ArrayList<>();
        int bytes = 0;
        for (ItemStack stack : stacks) {
            if (result.size() >= INLINE_STACKS) break;
            try {
                int size = encodedSize(encodeStack(stack, registries));
                if (size > 4 * 1024 || bytes + size > 4 * 1024) break;
                result.add(stack);
                bytes += size;
            } catch (RuntimeException exception) {
                break; // Details report serialization errors explicitly instead of breaking menu opening.
            }
        }
        return result;
    }

    public static int encodedSize(Tag tag) {
        try {
            var bytes = new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.writeAnyTag(tag, new java.io.DataOutputStream(bytes));
            return bytes.size();
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Unable to encode reward preview", exception);
        }
    }

    /** Vanilla's saved stack count is limited to 99; reward quantities are not physical stack sizes. */
    public static CompoundTag encodeStack(ItemStack stack, HolderLookup.Provider registries) {
        CompoundTag encoded = (CompoundTag) stack.copyWithCount(1).save(registries);
        encoded.putInt("RewardCount", stack.getCount());
        return encoded;
    }

    public static ItemStack decodeStack(CompoundTag tag, HolderLookup.Provider registries) {
        ItemStack stack = ItemStack.parseOptional(registries, tag);
        int count = tag.contains("RewardCount", Tag.TAG_INT) ? tag.getInt("RewardCount") : stack.getCount();
        if (count < 1) return ItemStack.EMPTY;
        stack.setCount(count);
        return stack;
    }

    /** Complete previews are paged by row count and encoded bytes; no global 64-entry truncation. */
    public static CompoundTag page(List<ItemStack> stacks, int offset, HolderLookup.Provider registries) {
        CompoundTag result = new CompoundTag();
        if (offset < 0 || offset > stacks.size()) { result.putString("Error", "unavailable"); return result; }
        ListTag entries = new ListTag();
        int bytes = 0;
        try {
            for (int i = offset; i < stacks.size() && entries.size() < PAGE_STACKS; i++) {
                Tag encoded = encodeStack(stacks.get(i), registries);
                int size = encodedSize(encoded);
                if (size > PAGE_BYTES) { result.putString("Error", "oversized"); return result; }
                if (bytes + size > PAGE_BYTES) break;
                entries.add(encoded); bytes += size;
            }
        } catch (RuntimeException exception) { result.putString("Error", "encoding"); return result; }
        result.putInt("Total", stacks.size()); result.putInt("Offset", offset); result.put("Entries", entries);
        return result;
    }
}
