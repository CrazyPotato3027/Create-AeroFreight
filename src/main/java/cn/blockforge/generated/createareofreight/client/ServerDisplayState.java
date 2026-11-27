// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.DisplayConfigSyncPayload;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** 会话内展示数据；接收完整快照后一次替换，退出服务器时清理。 */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class ServerDisplayState {
    public record TicketTemplate(String cargoType, int width, int height, int length,
                                 boolean randomSize, BlockPos fixedDestination) {}
    public record Snapshot(Map<String, TicketTemplate> templates, List<ModifierDefinition> modifiers,
                           Map<ModifierCategory, String> defaults, Map<ResourceLocation, Integer> packing,
                           int packingTarget, Map<String, ItemStack> rewards) {
        public ModifierDefinition modifier(String id) {
            return modifiers.stream().filter(definition -> definition.id().equals(id)).findFirst().orElse(null);
        }
        public ItemStack reward(String item, String preset) {
            ItemStack stack = rewards.get(item + "|" + preset);
            return stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }
    private static Snapshot current;
    private static final Set<Runnable> listeners = new LinkedHashSet<>();
    private ServerDisplayState() {}
    public static Snapshot current() { return current; }
    public static void addListener(Runnable listener) { listeners.add(listener); }
    public static void removeListener(Runnable listener) { listeners.remove(listener); }

    public static void accept(DisplayConfigSyncPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        CompoundTag root = payload.snapshot();
        Map<String, TicketTemplate> templates = new LinkedHashMap<>();
        var entries = root.getList("templates", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag tag = entries.getCompound(i);
            templates.put(tag.getString("id"), new TicketTemplate(tag.getString("cargo"),
                    tag.getInt("width"), tag.getInt("height"), tag.getInt("length"), tag.getBoolean("random"),
                    tag.contains("destination") ? BlockPos.of(tag.getLong("destination")) : null));
        }
        List<ModifierDefinition> modifiers = new ArrayList<>();
        var definitions = root.getList("modifiers", Tag.TAG_COMPOUND);
        for (int i = 0; i < definitions.size(); i++) {
            CompoundTag tag = definitions.getCompound(i);
            modifiers.add(new ModifierDefinition(tag.getString("id"),
                    ModifierCategory.valueOf(tag.getString("category")), tag.getString("name"),
                    tag.getString("effect"), tag.getInt("score"), tag.getString("value"),
                    tag.contains("exclusiveGroup", Tag.TAG_STRING)
                            ? ResourceLocation.parse(tag.getString("exclusiveGroup")) : null));
        }
        Map<ModifierCategory, String> defaults = new EnumMap<>(ModifierCategory.class);
        CompoundTag defaultTag = root.getCompound("defaults");
        for (ModifierCategory category : ModifierCategory.values()) {
            if (defaultTag.contains(category.name())) defaults.put(category, defaultTag.getString(category.name()));
        }
        Map<ResourceLocation, Integer> packing = new LinkedHashMap<>();
        CompoundTag packingTag = root.getCompound("packing");
        for (String key : packingTag.getAllKeys()) packing.put(ResourceLocation.parse(key), packingTag.getInt(key));
        Map<String, ItemStack> rewards = new LinkedHashMap<>();
        var rewardTags = root.getList("rewards", Tag.TAG_COMPOUND);
        for (int i = 0; i < rewardTags.size(); i++) {
            CompoundTag tag = rewardTags.getCompound(i);
            rewards.put(tag.getString("item") + "|" + tag.getString("preset"),
                    ItemStack.parseOptional(level.registryAccess(), tag.getCompound("stack")));
        }
        current = new Snapshot(Map.copyOf(templates), List.copyOf(modifiers), Map.copyOf(defaults),
                Map.copyOf(packing), Math.max(1, root.getInt("packingTarget")), Map.copyOf(rewards));
        notifyListeners();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        current = null;
        notifyListeners();
    }

    private static void notifyListeners() {
        for (Runnable listener : List.copyOf(listeners)) listener.run();
    }
}
