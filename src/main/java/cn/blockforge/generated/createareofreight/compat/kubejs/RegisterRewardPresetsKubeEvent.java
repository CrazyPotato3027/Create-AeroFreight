// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 在启动脚本中建立可由奖励配置引用的数据组件预设。 */
public final class RegisterRewardPresetsKubeEvent implements KubeEvent {
    private final Map<ResourceLocation, PresetBuilder> presets = new LinkedHashMap<>();

    public PresetBuilder preset(String presetId, String itemId) {
        ResourceLocation id = ResourceLocation.parse(presetId);
        ResourceLocation item = ResourceLocation.parse(itemId);
        PresetBuilder existing = presets.get(id);
        if (existing != null && !existing.itemId.equals(item)) {
            throw new IllegalArgumentException("数据组件预设 " + id + " 已绑定到 " + existing.itemId);
        }
        return presets.computeIfAbsent(id, ignored -> new PresetBuilder(id, item));
    }

    void registerAll() {
        presets.values().forEach(PresetBuilder::register);
    }

    public static final class PresetBuilder {
        private final ResourceLocation id;
        private final ResourceLocation itemId;
        private String name;
        private final List<String> lore = new ArrayList<>();
        private final Map<ResourceLocation, Integer> enchantments = new LinkedHashMap<>();
        private String customDataSnbt;
        private String componentPatchSnbt;
        private boolean registered;

        private PresetBuilder(ResourceLocation id, ResourceLocation itemId) {
            this.id = id;
            this.itemId = itemId;
        }

        public PresetBuilder name(String text) {
            name = text;
            return this;
        }

        public PresetBuilder lore(String line) {
            lore.add(line);
            return this;
        }

        public PresetBuilder enchant(String enchantmentId, int level) {
            if (level < 1 || level > 255) throw new IllegalArgumentException("附魔等级必须在 1 到 255 之间");
            enchantments.put(ResourceLocation.parse(enchantmentId), level);
            return this;
        }

        public PresetBuilder customData(String snbt) {
            customDataSnbt = requireCompound(snbt, "customData");
            return this;
        }

        /** 完整数据组件 compound，例如 {\"minecraft:custom_name\":'...'}。 */
        public PresetBuilder components(String snbt) {
            componentPatchSnbt = requireCompound(snbt, "components");
            return this;
        }

        public PresetBuilder componentPatch(String snbt) {
            return components(snbt);
        }

        public void register() {
            if (registered) return;
            CreateAeroFreightApi.registerRewardStackPreset(build());
            registered = true;
        }

        private RewardStackPreset build() {
            String selectedName = name;
            List<String> selectedLore = List.copyOf(lore);
            Map<ResourceLocation, Integer> selectedEnchantments = Map.copyOf(enchantments);
            String selectedCustomData = customDataSnbt;
            String selectedPatch = componentPatchSnbt;
            return new RewardStackPreset() {
                @Override public ResourceLocation id() { return id; }
                @Override public ResourceLocation itemId() { return itemId; }

                @Override
                public ItemStack apply(ItemStack stack, RewardStackContext context) {
                    ItemStack result = stack.copy();
                    if (selectedPatch != null) applyComponentPatch(result, context, selectedPatch);
                    if (selectedCustomData != null) {
                        try {
                            result.set(DataComponents.CUSTOM_DATA,
                                    CustomData.of(TagParser.parseTag(selectedCustomData)));
                        } catch (Exception exception) {
                            throw new IllegalArgumentException("无法应用预设 " + id + " 的 customData", exception);
                        }
                    }
                    if (selectedName != null) result.set(DataComponents.CUSTOM_NAME, Component.literal(selectedName));
                    if (!selectedLore.isEmpty()) result.set(DataComponents.LORE,
                            new ItemLore(selectedLore.stream().<Component>map(Component::literal).toList()));
                    var registry = context.registries().registryOrThrow(Registries.ENCHANTMENT);
                    selectedEnchantments.forEach((enchantmentId, level) -> registry.getHolder(enchantmentId)
                            .ifPresentOrElse(holder -> result.enchant(holder, level),
                                    () -> { throw new IllegalArgumentException(
                                            "数据组件预设 " + id + " 引用了不存在的附魔 " + enchantmentId); }));
                    return result;
                }
            };
        }

        private void applyComponentPatch(ItemStack target, RewardStackContext context, String snbt) {
            try {
                CompoundTag serialized = new CompoundTag();
                serialized.putString("id", itemId.toString());
                serialized.putInt("count", 1);
                serialized.put("components", TagParser.parseTag(snbt));
                ItemStack parsed = ItemStack.parseOptional(context.registries(), serialized);
                if (parsed.isEmpty() || !parsed.is(target.getItem())) {
                    throw new IllegalArgumentException("组件数据未能解析为 " + itemId);
                }
                target.applyComponents(parsed.getComponentsPatch());
            } catch (Exception exception) {
                throw new IllegalArgumentException("无法应用预设 " + id + " 的 components", exception);
            }
        }

        private static String requireCompound(String snbt, String field) {
            if (snbt == null || snbt.isBlank()) throw new IllegalArgumentException(field + " 不能为空");
            try {
                TagParser.parseTag(snbt);
                return snbt;
            } catch (Exception exception) {
                throw new IllegalArgumentException(field + " 不是有效的 SNBT compound", exception);
            }
        }
    }
}
